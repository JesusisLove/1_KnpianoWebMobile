package com.liu.springboot04web.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 部署环境（生产环境／测试环境／本地开发环境），画面的环境标识用这里判断
 * 值是打包时的参数 -DENV=prod／test，由部署脚本指定。没有指定时是本地开发环境，和 Flutter 相同
 */
@Component
public class DeployEnvironment {

    private final String name;

    public DeployEnvironment(@Value("${knpiano.deploy.env}") String env) {
        switch (env) {
            case "prod":
                name = "生产环境";
                break;
            case "test":
                name = "测试环境";
                break;
            default:
                name = "本地开发环境";
        }
    }

    public String getName() {
        return name;
    }

    public boolean isProduction() {
        return "生产环境".equals(name);
    }
}
