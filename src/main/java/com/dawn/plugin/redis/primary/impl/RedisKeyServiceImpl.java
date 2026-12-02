package com.dawn.plugin.redis.primary.impl;

import com.dawn.plugin.config.PluginConfig;
import com.dawn.plugin.enmu.AlgEnmu;
import com.dawn.plugin.enmu.LogEnmu;
import com.dawn.plugin.enmu.VarEnmu;
import com.dawn.plugin.mapper.ccore.TabParamsMapper;
import com.dawn.plugin.redis.primary.AbstractRedisKeyService;
import com.dawn.plugin.redis.primary.KeyService;
import com.dawn.plugin.util.RandomUtil;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 依赖于redis的键值获取
 * 创建时间：2025/7/3 15:21
 *
 * @author hforest-480s
 */
@Slf4j
@Service
@ConditionalOnProperty(name = {"plugin-status.redis-status"}, havingValue = "enable", matchIfMissing = true)
public class RedisKeyServiceImpl extends AbstractRedisKeyService implements KeyService {

    public RedisKeyServiceImpl(final PluginConfig config,
                               final TabParamsMapper tabParamsMapper,
                               final RedisTemplate<String, Object> redisTemplate) {
        this.config = config;
        this.redisTemplate = redisTemplate;
        this.tabParamsMapper = tabParamsMapper;
    }

    @Override
    public String roundNo(final String lastKey, final int digLen) {
        String keyIncrement = redisRoundHeader.concat(lastKey);
        Long roundNo = redisTemplate.opsForValue().increment(keyIncrement, 1L);
        /* redis 集群模式禁用 delete 方法，高并发会导致 increment 获取重复值 范围在 [1~3之间] */
        redisTemplate.expire(keyIncrement, Duration.ofSeconds(redisShot30sExpires));
        log.debug(LogEnmu.LOG1.pair("获取序列", 1), keyIncrement, roundNo);
        return String.format("%0".concat(String.valueOf(digLen)).concat("d"), roundNo);
    }

    @Override
    public String getAlgorithmKey(final String authToken) {
        String redisAlgorithmKey = redisAuthtokenKey.concat(authToken);
        AtomicReference<Object> atomAlgorithmKey = new AtomicReference<>();
        redisTemplate.opsForHash()
            .entries(redisAlgorithmKey)
            .entrySet()
            .stream()
            .filter(entry -> AlgEnmu.ALGORITHM_KEY.algorithm().equals(entry.getKey()))
            .map(Map.Entry::getValue)
            .findFirst()
            .ifPresentOrElse(
                atomAlgorithmKey::set,
                () -> {
                    var algorithmKey = RandomUtil.getRandomChar(VarEnmu.SIXTEEN.ivalue());
                    redisTemplate.opsForHash().put(redisAlgorithmKey, AlgEnmu.ALGORITHM_KEY.algorithm(), algorithmKey);
                    redisTemplate.expire(redisAlgorithmKey, Duration.ofSeconds(this.redisShot10mExpires));
                    atomAlgorithmKey.set(algorithmKey);
                });
        return String.valueOf(atomAlgorithmKey.get());
    }

}
