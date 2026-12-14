package com.greenloop.util;

/**
 * 业务结果包装。
 *
 * <p>业务失败（如“物品已被他人领走”）属于正常流程，用返回值表达而不是异常，
 * 控制层据 code 与 message 给出提示；真正的程序缺陷由异常中断。</p>
 */
public final class Result<T> {

    private final boolean ok;
    private final T data;
    private final String code;
    private final String message;

    private Result(boolean ok, T data, String code, String message) {
        this.ok = ok;
        this.data = data;
        this.code = code;
        this.message = message;
    }

    public static <T> Result<T> ok(T data) {
        return new Result<>(true, data, "OK", "成功");
    }

    public static <T> Result<T> ok() {
        return ok(null);
    }

    public static <T> Result<T> fail(String code, String message) {
        return new Result<>(false, null, code, message);
    }

    public boolean isOk() {
        return ok;
    }

    public T getData() {
        return data;
    }

    public String getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}
