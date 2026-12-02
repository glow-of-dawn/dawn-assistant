package com.dawn.plugin.controller;

import com.dawn.plugin.config.PluginConfig;
import com.dawn.plugin.controller.service.AssistantRestService;
import com.dawn.plugin.controller.service.AuthTokenAccountsRestService;
import com.dawn.plugin.controller.service.DatabaseRestService;
import com.dawn.plugin.controller.service.QueueRedisRestService;
import com.dawn.plugin.controller.service.RedisDatabaseRestService;
import com.dawn.plugin.controller.service.SvrRestService;
import com.dawn.plugin.enmu.AlgEnmu;
import com.dawn.plugin.enmu.LogEnmu;
import com.dawn.plugin.enmu.VarEnmu;
import com.dawn.plugin.httpclient.PluginRestClient;
import com.dawn.plugin.util.CryptUtil;
import com.dawn.plugin.util.RandomUtil;
import com.dawn.plugin.util.Response;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.InvocationTargetException;
import java.net.URI;
import java.net.URISyntaxException;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * 联合测试
 * 创建时间 2026/10/6 09:23
 *
 * @author bhyt2
 */
@Slf4j
@RestController
@RequestMapping(value = "/rest/mul")
@ConditionalOnProperty(name = {"plugin-rest-controller.mul-status"}, havingValue = "enable", matchIfMissing = true)
public class MulRestController {

    private final String reg = """
        {
            "name": "aaa",
            "id": "6",
            "": "%s"
        }
        """.formatted(VarEnmu.DEF_USERID.value());
    private final URI uri;
    private String authToken = VarEnmu.NONE.value();
    private String algorithm = AlgEnmu.AES.algorithm();
    private String algorithmKey = VarEnmu.NONE.value();
    private AssistantRestService assistantRestService;
    private AuthTokenAccountsRestService authTokenAccountsRestService;
    private SvrRestService svrService;
    private final DatabaseRestService databaseRestService;
    private final RedisDatabaseRestService redisDatabaseRestService;
    private final QueueRedisRestService queueRedisRestService;
    private final PluginConfig config;
    private final PluginRestClient pluginRestClient;
    private final RedisTemplate<String, String> redisTemplate;

    public MulRestController(@Value("${plugin-params.rest-client-url:}") String restClientUrl,
                             PluginConfig config,
                             PluginRestClient pluginRestClient,
                             DatabaseRestService databaseRestService,
                             RedisDatabaseRestService redisDatabaseRestService,
                             QueueRedisRestService queueRedisRestService,
                             RedisTemplate<String, String> redisTemplate) throws URISyntaxException {
        this.config = config;
        this.pluginRestClient = pluginRestClient;
        this.redisTemplate = redisTemplate;
        this.databaseRestService = databaseRestService;
        this.redisDatabaseRestService = redisDatabaseRestService;
        this.queueRedisRestService = queueRedisRestService;
        this.uri = new URI(restClientUrl);
    }

    @Autowired
    public void init(AssistantRestService assistantRestService,
                     AuthTokenAccountsRestService authTokenAccountsRestService,
                     SvrRestService svrService) {
        this.assistantRestService = assistantRestService;
        this.authTokenAccountsRestService = authTokenAccountsRestService;
        this.svrService = svrService;
    }

    /**
     * [base]
     * assistantRestService
     *
     * @return {@code Response<Object>}
     */
    @GetMapping("/base")
    public Response<Object> base() {
        var code = "mul-base";
        var responseServiceInfo = assistantRestService.getServiceInfo();
        log.info(LogEnmu.LOG4.value(), code, "getServiceInfo", responseServiceInfo.getCode(), responseServiceInfo.getMessage());

        responseServiceInfo = assistantRestService.postServiceInfo(RandomUtil.getRandomChar(VarEnmu.TEN.ivalue()));
        log.info(LogEnmu.LOG4.value(), code, "postServiceInfo", responseServiceInfo.getCode(), responseServiceInfo.getMessage());

        var msg = assistantRestService.healthLive();
        log.info(LogEnmu.LOG3.value(), code, "healthLive", msg);

        responseServiceInfo = assistantRestService.healthRead(VarEnmu.NONE.value());
        log.info(LogEnmu.LOG4.value(), code, "healthRead", responseServiceInfo.getCode(), responseServiceInfo.getMessage());

        return new Response<>().success().message("base is success");
    }

    /**
     * [svr]
     * SvrRestController
     * authTokenUserRestService
     * authTokenOrgRestService / 待增加
     *
     * @return {@code Response<Object>}
     */
    @GetMapping("/svr")
    public Response<Object> svr() throws URISyntaxException {
        var code = "mul-svr";

        var body = """
            {
                "path": [
                    "/dawn-assistant/rest/svr/rest-client",
                    "/dawn-assistant/rest/authtoken/user/assert/exception",
                    "/dawn-assistant/rest/svr/shutdown",
                    "/dawn-assistant/rest/svr/logs/assistant",
                    "/dawn-assistant/rest/svr/log-sensitive/enable",
                    "/dawn-assistant/rest/svr/log-sensitive/disable",
                    "/dawn-assistant/rest/database/service/edit/params",
                    "/dawn-assistant/rest/svr/rest-client",
                    "/dawn-assistant/rest/assistant/service/health-read",
                    "/dawn-assistant/rest/authtoken/account/aes/user/none",
                    "/dawn-assistant/rest/authtoken/user/session/async",
                    "/dawn-assistant/rest/authtoken/user/self"
                ]
            }
            """;
        String ssrf = "svr/http/clinet/ssrf/white/list";
        pluginRestClient.exchangeJson(uri.resolve(ssrf), regUser(), body);
        var responseWhiteList = pluginRestClient.exchangeJson(uri.resolve(ssrf));
        log.info(LogEnmu.LOG4.value(), code, "ssrf/white/list", responseWhiteList.getCode(), responseWhiteList.getData());

        /* SvrRestController */
        pluginRestClient.exchangeGet(uri.resolve("svr/rest-client"), MediaType.APPLICATION_JSON);
        pluginRestClient.exchangeGet(uri.resolve("svr/logs/assistant"), MediaType.APPLICATION_JSON);
        pluginRestClient.exchangeGet(uri.resolve("svr/log-sensitive/disable"), MediaType.APPLICATION_JSON);
        log.info(LogEnmu.LOG2.value(), code, "svr-logs-assistant-disable", MediaType.APPLICATION_JSON);
        pluginRestClient.exchangeGet(uri.resolve("svr/logs/assistant"), MediaType.APPLICATION_JSON);
        log.info(LogEnmu.LOG2.value(), code, "svr-logs-assistant-enable");

        svrService.testTask(true, VarEnmu.THREE.ivalue());
        svrService.testTask(false, VarEnmu.THREE.ivalue());

        /* AuthTokenUserRestController */
        pluginRestClient.exchangeJson(uri.resolve("authtoken/user/assert/exception"), regUser(), body);
        var responseUser = pluginRestClient.exchangeGet(uri.resolve("authtoken/user/self"), regUser(), MediaType.APPLICATION_JSON);
        log.info(LogEnmu.LOG4.value(), code, "authtoken/user/self", responseUser.getCode(), responseUser.getData());
        body = """
            {
                "userid"   : "9988",
                "groupid"  : "8877",
                "orgtypeid": "7766"
            }
            """;
        Map<String, String> headers = regUser();
        var result = CryptUtil.crypt(algorithm.toLowerCase().concat(VarEnmu.SLIGHTLY.value()).concat(AlgEnmu.ENCRYPT.algorithm()),
            body, algorithmKey, algorithmKey, VarEnmu.NONE.value(), VarEnmu.NONE.value());
        var enVal = result[VarEnmu.ZERO.ivalue()];
        String content = algorithmKey.concat(enVal).concat(headers.get(VarEnmu.TIMESTAMP.value()));
        var sign = DigestUtils.sha256Hex(content);
        headers.put(AlgEnmu.SIGNATURE.algorithm(), sign);
        responseUser = pluginRestClient.exchangeJson(uri.resolve("authtoken/user/session/async"), headers, enVal);
        result = CryptUtil.crypt(algorithm.toLowerCase().concat(VarEnmu.SLIGHTLY.value()).concat(AlgEnmu.DECRYPT.algorithm()),
            responseUser.getData(), algorithmKey, algorithmKey, VarEnmu.NONE.value(), VarEnmu.NONE.value());
        log.info(LogEnmu.LOG4.value(), code, "session-async", result[VarEnmu.ZERO.ivalue()], result[VarEnmu.ONE.ivalue()]);

        /* shutdown */
        pluginRestClient.exchangeGet(uri.resolve("svr/shutdown2"), regUser(), MediaType.APPLICATION_JSON);

        return new Response<>().success().message("svr is success");
    }

    /**
     * [authtoken]
     * authTokenRestService
     *
     * @return {@code Response<Object>}
     */
    @GetMapping("/authtoken")
    public Response<Object> authtoken() throws URISyntaxException {
        var code = "mul-authtoken";
        config.getSsrfPathWhiteList().add("/dawn-assistant/rest/authtoken/service/algorithm-key");
        var responseAuthtoken = pluginRestClient.exchangeGet(uri.resolve("authtoken/service/algorithm-key"), regUser(), MediaType.APPLICATION_JSON);
        log.info(LogEnmu.LOG4.value(), code, "algorithm-key", responseAuthtoken.getCode(), responseAuthtoken.getData());

        config.getSsrfPathWhiteList().add("/dawn-assistant/rest/authtoken/service/authtoken");
        responseAuthtoken = pluginRestClient.exchangeGet(uri.resolve("authtoken/service/authtoken"), regUser(), MediaType.APPLICATION_JSON);
        var result = CryptUtil.crypt(algorithm.toLowerCase().concat(VarEnmu.SLIGHTLY.value()).concat(AlgEnmu.DECRYPT.algorithm()),
            responseAuthtoken.getData(), algorithmKey, algorithmKey, VarEnmu.NONE.value(), VarEnmu.NONE.value());
        log.info(LogEnmu.LOG4.value(), code, "authtoken", result[VarEnmu.ZERO.ivalue()], result[VarEnmu.ONE.ivalue()]);

        var body = """
            {
                "a": "%s",
                "b": "%s",
                "c": "%s",
            }
            """.formatted(RandomUtil.getRandomChar(VarEnmu.TEN.ivalue()),
            RandomUtil.getRandomChar(VarEnmu.TEN.ivalue()),
            RandomUtil.getRandomChar(VarEnmu.TEN.ivalue()));
        result = CryptUtil.crypt(algorithm.toLowerCase().concat(VarEnmu.SLIGHTLY.value()).concat(AlgEnmu.ENCRYPT.algorithm()),
            body, algorithmKey, algorithmKey, VarEnmu.NONE.value(), VarEnmu.NONE.value());
        var enVal = result[VarEnmu.ZERO.ivalue()];
        config.getSsrfPathWhiteList().add("/dawn-assistant/rest/authtoken/service/append-encrypt");
        responseAuthtoken = pluginRestClient.exchangeJson(uri.resolve("authtoken/service/append-encrypt"), regUser(), enVal);
        result = CryptUtil.crypt(algorithm.toLowerCase().concat(VarEnmu.SLIGHTLY.value()).concat(AlgEnmu.DECRYPT.algorithm()),
            responseAuthtoken.getData(), algorithmKey, algorithmKey, VarEnmu.NONE.value(), VarEnmu.NONE.value());
        log.info(LogEnmu.LOG4.value(), code, "append-encrypt", result[VarEnmu.ZERO.ivalue()], result[VarEnmu.ONE.ivalue()]);

        config.getSsrfPathWhiteList().add("/dawn-assistant/rest/authtoken/service/signature");
        Map<String, String> headers = regUser();
        String content = algorithmKey.concat(enVal).concat(headers.get(VarEnmu.TIMESTAMP.value()));
        var sign = DigestUtils.sha256Hex(content);
        headers.put(AlgEnmu.SIGNATURE.algorithm(), sign);
        responseAuthtoken = pluginRestClient.exchangeJson(uri.resolve("authtoken/service/signature"), headers, enVal);
        result = CryptUtil.crypt(algorithm.toLowerCase().concat(VarEnmu.SLIGHTLY.value()).concat(AlgEnmu.DECRYPT.algorithm()),
            responseAuthtoken.getData(), algorithmKey, algorithmKey, VarEnmu.NONE.value(), VarEnmu.NONE.value());
        log.info(LogEnmu.LOG4.value(), code, "signature", result[VarEnmu.ZERO.ivalue()], result[VarEnmu.ONE.ivalue()]);

        config.getSsrfPathWhiteList().add("/dawn-assistant/rest/authtoken/service/signature2");
        headers = regUser();
        content = algorithmKey.concat(body).concat(headers.get(VarEnmu.TIMESTAMP.value()));
        sign = DigestUtils.sha256Hex(content);
        headers.put(AlgEnmu.SIGNATURE.algorithm(), sign);
        responseAuthtoken = pluginRestClient.exchangeJson(uri.resolve("authtoken/service/signature2"), headers, body);
        log.info(LogEnmu.LOG4.value(), code, "signature", responseAuthtoken.getCode(), responseAuthtoken.getData());

        return new Response<>().success().message("authtoken is success");
    }

    /**
     * [regUser]
     * authTokenAccountsRestService
     *
     * @return {@code Map<String, String>}
     */
    private Map<String, String> regUser() {
        if (Boolean.FALSE.equals(redisTemplate.hasKey(config.getSpringApplicationName().concat(authToken)))) {
            var responseAuthToken = authTokenAccountsRestService.regUser(VarEnmu.DEF_USERID.value(), reg);
            log.info(LogEnmu.LOG3.value(), "regUser", responseAuthToken.getCode(), responseAuthToken.getMessage());
            Map<String, String> resMap = responseAuthToken.getData();
            authToken = resMap.get(VarEnmu.AUTH_TOKEN.value());
            algorithm = resMap.get(AlgEnmu.ALGORITHM.algorithm());
            algorithmKey = resMap.get(AlgEnmu.ALGORITHM_KEY.algorithm());
        }

        Map<String, String> headers = HashMap.newHashMap(VarEnmu.SIXTEEN.ivalue());
        headers.put(VarEnmu.AUTH_TOKEN.value(), authToken);
        headers.put(AlgEnmu.ONCE.algorithm(), RandomUtil.getRandomChar(VarEnmu.SIX.ivalue()));
        headers.put(VarEnmu.TIMESTAMP.value(), String.valueOf(Instant.now().toEpochMilli()));
        return headers;
    }

    /**
     * [task]
     * taskRestService
     *
     * @return {@code Map<String, String>}
     */
    @GetMapping("/task")
    public Response<Object> task() throws URISyntaxException {
        var code = "mul-task";
        config.getSsrfPathWhiteList().add("/dawn-assistant/rest/task/edit");
        var body = """
            {
                "id": "1"
            }
            """;
        var responseTabTask = pluginRestClient.exchangeJson(uri.resolve("task/edit"), regUser(), body);
        log.info(LogEnmu.LOG4.value(), code, "task-edit", responseTabTask.getCode(), responseTabTask.getData());
        body = """
            {
                "id": "1",
                "taskCount": -1,
                "taskCron": "0 * * * * ?",
                "taskId": "2",
                "taskInfo": "定时任务",
                "taskOver": "2030-01-01 00:00:00",
                "taskProject": "dawn-assistant",
                "taskServer": "*",
                "taskServiceName": "sampleTaskServiceImpl",
                "taskStart": "2020-01-01 00:00:00",
                "taskSts": "R"
            }
            """;
        responseTabTask = pluginRestClient.exchangeJson(uri.resolve("task/edit"), regUser(), body);
        log.info(LogEnmu.LOG4.value(), code, "task-edit", responseTabTask.getCode(), responseTabTask.getData());

        config.getSsrfPathWhiteList().add("/dawn-assistant/rest/task/run/");
        responseTabTask = pluginRestClient.exchangeGet(uri.resolve("task/run/1"), regUser(), MediaType.APPLICATION_JSON);
        log.info(LogEnmu.LOG4.value(), code, "task-run", responseTabTask.getCode(), responseTabTask.getData());

        config.getSsrfPathWhiteList().add("/dawn-assistant/rest/task/runlog/");
        responseTabTask = pluginRestClient
            .exchangeGet(uri.resolve("task/runlog/".concat(String.valueOf(Instant.now().toEpochMilli()))), MediaType.APPLICATION_JSON);
        log.info(LogEnmu.LOG4.value(), code, "task-runlog", responseTabTask.getCode(), responseTabTask.getData());

        return new Response<>().success().message("task is success");
    }

    /**
     * [redis]
     * redisDatabaseRestService
     * queueRedisRestService
     *
     * @return {@code Map<String, String>}
     */
    @GetMapping("/redis")
    public Response<Object> redis() throws InvocationTargetException, IllegalAccessException {
        var code = "mul-redis";

        var responseRedis = redisDatabaseRestService.redisLive();
        log.info(LogEnmu.LOG3.value(), code, "redis-live", responseRedis);

        responseRedis = redisDatabaseRestService.getPrimaryKeyFromRedis(VarEnmu.TEN.ivalue(), VarEnmu.FIVE.ivalue());
        log.info(LogEnmu.LOG3.value(), code, "redis-primary-key", responseRedis);

        responseRedis = redisDatabaseRestService.redisVsDatabase();
        log.info(LogEnmu.LOG3.value(), code, "redis-vs-database", responseRedis);

        responseRedis = queueRedisRestService.publisherRedisService(
            Map.of("name", "publisher", VarEnmu.ID.value(), VarEnmu.SIX.value()));
        log.info(LogEnmu.LOG3.value(), code, "publisherRedisService", responseRedis);

        responseRedis = queueRedisRestService.producerRedisService(VarEnmu.MASTER.value(),
            Map.of("name", "producer", VarEnmu.ID.value(), RandomUtil.getRandomChar(VarEnmu.TEN.ivalue())).toString());
        log.info(LogEnmu.LOG3.value(), code, "producerRedisService.master", responseRedis);
        responseRedis = queueRedisRestService.producerRedisService(VarEnmu.SLAVE.value(),
            Map.of("name", "producer", VarEnmu.ID.value(), RandomUtil.getRandomChar(VarEnmu.TEN.ivalue())).toString());
        log.info(LogEnmu.LOG3.value(), code, "producerRedisService.slave", responseRedis);

        responseRedis = queueRedisRestService.producerRedisMessage(VarEnmu.THREE.ivalue(), VarEnmu.FIVE.ivalue());
        log.info(LogEnmu.LOG3.value(), code, "producerRedisMessage", responseRedis);

        responseRedis = queueRedisRestService.producerTest();
        log.info(LogEnmu.LOG3.value(), code, "producerTest", responseRedis);

        return new Response<>().success().message("redis is success");
    }

    /**
     * [redis]
     * databaseRestService
     *
     * @return {@code Map<String, String>}
     */
    @GetMapping("/database")
    public Response<Object> database() throws InvocationTargetException, IllegalAccessException {
        var code = "mul-database";
        var body = """
            {
                "id": "1",
                "c1": "%s",
                "c2": "%s",
                "c3": "2025-04-06 21:42:23",
                "c4": "3.01",
                "c5": "2025-04-06",
                "c6": "%s",
                "c7": "2025-04-06 21:42:23"
            }
            """.formatted(RandomUtil.getRandomChar(VarEnmu.TEN.ivalue()),
            RandomUtil.getRandomChar(VarEnmu.TEN.ivalue()),
            RandomUtil.getRandomInt(VarEnmu.FIVE.ivalue())
        );
        var tabTemp = databaseRestService.editHandler(body);
        log.info(LogEnmu.LOG4.value(), code, "databaseRestService.editHandler", tabTemp);

        var responseServiceDatabase = databaseRestService.persistence();
        log.info(LogEnmu.LOG4.value(), code, "databaseRestService.persistence", responseServiceDatabase.getCode(), responseServiceDatabase.getData());

        String ssrf = "database/service/edit/params";
        config.getSsrfPathWhiteList().add("/dawn-assistant/rest/".concat(ssrf));
        body = """
            {
                "id": "999",
                "paramsName": "%s",
                "paramsValue": "%s",
                "paramsClass": "dawn-assistant",
                "paramsAbs": "测试专用",
                "paramsKey": "%s"
            }
            """.formatted(this.getClass().getSimpleName(),
            RandomUtil.getRandomChar(VarEnmu.TEN.ivalue()),
            VarEnmu.KEY.value());
        /* create params */
        responseServiceDatabase = pluginRestClient.exchangeJson(uri.resolve(ssrf), regUser(), body);
        log.info(LogEnmu.LOG3.value(), code, "databaseRestService.create.params", responseServiceDatabase.getData());
        /* edit params */
        body = """
            {
                "id": "999",
                "paramsValue": "%s"
            }
            """.formatted(RandomUtil.getRandomChar(VarEnmu.TEN.ivalue()));
        responseServiceDatabase = pluginRestClient.exchangeJson(uri.resolve(ssrf), regUser(), body);
        log.info(LogEnmu.LOG3.value(), code, "databaseRestService.edit.params", responseServiceDatabase.getData());
        /* find params */
        body = """
            {
                "id": "999"
            }
            """;
        responseServiceDatabase = pluginRestClient.exchangeJson(uri.resolve(ssrf), regUser(), body);
        log.info(LogEnmu.LOG3.value(), code, "databaseRestService.find.params", responseServiceDatabase.getData());
        /* remove params */
        body = """
            {
                "id": "999",
                "delete": ""
            }
            """;
        responseServiceDatabase = pluginRestClient.exchangeJson(uri.resolve(ssrf), regUser(), body);
        log.info(LogEnmu.LOG3.value(), code, "databaseRestService.remove.params", responseServiceDatabase.getData());

        body = """
            {
                "method-type": "create",
                "table-name": "temp",
                "id": "2",
                "c1": "%s",
                "c2": "%s",
                "c3": "2025-04-06 21:42:23",
                "c4": "3.01",
                "c5": "2025-04-06",
                "c6": "%s",
                "c7": "2025-04-06 21:42:23"
            }
            """.formatted(RandomUtil.getRandomChar(VarEnmu.TEN.ivalue()),
            RandomUtil.getRandomChar(VarEnmu.TEN.ivalue()),
            RandomUtil.getRandomInt(VarEnmu.FIVE.ivalue())
        );
        responseServiceDatabase = databaseRestService.mapper(body);
        log.info(LogEnmu.LOG4.value(), code, "databaseRestService.mapper.create", responseServiceDatabase);

        body = """
            {
                "method-type": "edit",
                "table-name": "temp",
                "id": "2",
                "c1": "%s"
            }
            """.formatted(RandomUtil.getRandomChar(VarEnmu.TEN.ivalue())
        );
        responseServiceDatabase = databaseRestService.mapper(body);
        log.info(LogEnmu.LOG4.value(), code, "databaseRestService.mapper.edit", responseServiceDatabase);

        body = """
            {
                "method-type": "find",
                "table-name": "temp",
                "id": "2"
            }
            """;
        responseServiceDatabase = databaseRestService.mapper(body);
        log.info(LogEnmu.LOG4.value(), code, "databaseRestService.mapper.find", responseServiceDatabase);

        body = """
            {
                "method-type": "destroy",
                "table-name": "temp",
                "id": "2"
            }
            """;
        responseServiceDatabase = databaseRestService.mapper(body);
        log.info(LogEnmu.LOG4.value(), code, "databaseRestService.mapper.destroy", responseServiceDatabase);

        return new Response<>().success().message("database is success");
    }

    /**
     * [redis]
     * cryptRestService
     *
     * @return {@code Map<String, String>}
     */
    @GetMapping("/crypt")
    public Response<Object> crypt() throws NoSuchAlgorithmException {
        var code = "mul-crypt";

        var data = "abcd1234)(*&中文";
        var aKey = RandomUtil.getRandomChar(VarEnmu.SIXTEEN.ivalue());
        var aIv = RandomUtil.getRandomChar(VarEnmu.SIXTEEN.ivalue());
        log.info(LogEnmu.LOG4.value(), code, "algorithm", aKey, aIv);

        var list = new String[]{
            "sm4",
            "aes",
            "base64"
        };
        Arrays.stream(list).forEach(algorithmType -> {
            var result = CryptUtil.crypt(algorithmType.concat("-encrypt"), data,
                aKey, aIv, VarEnmu.NONE.value(), VarEnmu.NONE.value());
            log.info(LogEnmu.LOG5.value(), code, algorithmType, result[VarEnmu.ONE.ivalue()].equals(data),
                result[VarEnmu.ZERO.ivalue()], result[VarEnmu.ONE.ivalue()]);

            result = CryptUtil.crypt(algorithmType.concat("-decrypt"), result[VarEnmu.ZERO.ivalue()],
                aKey, aIv, VarEnmu.NONE.value(), VarEnmu.NONE.value());
            log.info(LogEnmu.LOG5.value(), code, algorithmType, result[VarEnmu.ZERO.ivalue()].equals(data),
                result[VarEnmu.ZERO.ivalue()], result[VarEnmu.ONE.ivalue()]);
        });

        list = new String[]{
            "rsa",
            "sm2"
        };
        Map<String, String> rsaMap = CryptUtil.generateRsaKey(VarEnmu.NUMBER_2048.ivalue());
        Map<String, String> sm2Map = CryptUtil.generateSm2Key();

        Arrays.stream(list).forEach(algorithmType -> {
            var keyMap = "rsa".equals(algorithmType) ? rsaMap : sm2Map;
            log.info(LogEnmu.LOG4.value(), code, algorithmType, keyMap.get(VarEnmu.PRIVATE_KEY.value()), keyMap.get(VarEnmu.PUBLIC_KEY.value()));
            var privateKey = keyMap.get(VarEnmu.PRIVATE_KEY.value());
            var publicKey = keyMap.get(VarEnmu.PUBLIC_KEY.value());
            var result = CryptUtil.crypt(algorithmType.concat("-encrypt"), data,
                VarEnmu.NONE.value(), VarEnmu.NONE.value(), publicKey, privateKey);
            log.info(LogEnmu.LOG5.value(), code, algorithmType, result[VarEnmu.ONE.ivalue()].equals(data),
                result[VarEnmu.ZERO.ivalue()], result[VarEnmu.ONE.ivalue()]);

            result = CryptUtil.crypt(algorithmType.concat("-decrypt"), result[VarEnmu.ZERO.ivalue()],
                VarEnmu.NONE.value(), VarEnmu.NONE.value(), publicKey, privateKey);
            log.info(LogEnmu.LOG5.value(), code, algorithmType, result[VarEnmu.ZERO.ivalue()].equals(data),
                result[VarEnmu.ONE.ivalue()], result[VarEnmu.ZERO.ivalue()]);
        });

        return new Response<>().success().message("crypt is success");
    }

}
