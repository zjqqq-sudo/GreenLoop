package com.greenloop.infra;

/** 数据库读写失败，包装原始异常，避免 SQLException 扩散到上层。 */
public class DataAccessException extends AppException {

    private static final long serialVersionUID = 1L;

    public DataAccessException(String message, Throwable cause) {
        super("DATA_ACCESS_FAILED", message, cause);
    }
}
