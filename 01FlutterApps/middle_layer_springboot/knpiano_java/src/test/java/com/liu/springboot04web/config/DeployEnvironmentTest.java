package com.liu.springboot04web.config;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 按打包参数 ENV 判断部署环境的测试
 */
class DeployEnvironmentTest {

    @ParameterizedTest(name = "{0} → {1}")
    @DisplayName("按打包参数判断环境")
    @CsvSource({
            "prod, 生产环境, true",
            "test, 测试环境, false",
            "@ENV@, 本地开发环境, false",
            "other, 本地开发环境, false"
    })
    void environment(String env, String name, boolean production) {
        DeployEnvironment environment = new DeployEnvironment(env);
        assertEquals(name, environment.getName());
        assertEquals(production, environment.isProduction());
    }
}
