package com.greenloop.infra;

/**
 * 业务异常基类，携带错误码与可直接展示的中文提示。
 *
 * <p>约定：下层只抛事实，上层只做转换；控制层根据 code 与 message 决定如何提示用户。</p>
 */
public class AppException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final String code;

    public AppException(String code, String message) {
        super(message);
        this.code = code;
    }

    public AppException(String code, String message, Throwable cause) {
        super(message, cause);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
