package com.greenloop.infra;

/** 配置缺失或非法，启动阶段即抛出，不进入业务界面。 */
public class ConfigException extends AppException {

    private static final long serialVersionUID = 1L;

    public ConfigException(String message) {
        super("CONFIG_INVALID", message);
    }
}
