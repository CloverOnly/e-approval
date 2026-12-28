package com.company.approval.common;

/** 업무 규칙에 맞지 않을 때 던진다. 메시지는 사용자에게 그대로 보인다. */
public class BusinessException extends RuntimeException {

    public BusinessException(String message) {
        super(message);
    }
}
