package com.greenloop.infra;

/** 违反业务规则，携带规则编号（如 BR-06、BR-09）便于追溯需求。 */
public class BusinessRuleException extends AppException {

    private static final long serialVersionUID = 1L;

    private final String ruleNo;

    public BusinessRuleException(String ruleNo, String message) {
        super(ruleNo, message);
        this.ruleNo = ruleNo;
    }

    public String getRuleNo() {
        return ruleNo;
    }
}
