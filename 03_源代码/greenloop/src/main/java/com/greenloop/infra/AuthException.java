package com.greenloop.infra;

/** 登录失败、账号被禁用或越权操作。 */
public class AuthException extends AppException {

    private static final long serialVersionUID = 1L;

    public AuthException(String message) {
        super("AUTH_FAILED", message);
    }

    public AuthException(String code, String message) {
        super(code, message);
    }
}
