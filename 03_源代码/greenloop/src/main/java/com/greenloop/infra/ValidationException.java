package com.greenloop.infra;

/** 输入不合法。携带字段名，便于界面把焦点移到对应控件。 */
public class ValidationException extends AppException {

    private static final long serialVersionUID = 1L;

    private final String field;

    public ValidationException(String field, String message) {
        super("BAD_INPUT", message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
