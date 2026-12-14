package com.tw.auction.configration.error;

import java.util.Arrays;

public enum ErrorCode {
    UNKNOWN("unknown_error"),
    INVALID_PARAMETER("invalid_parameter"),
    SERVICE_REQUEST_ERROR("service_request_error"),
    NOT_FOUND("not_found"),
    ACCESS_DENIED("access_denied"),
    DUPLICATE("duplicate"),
    UNAUTHENTICATED("unauthenticated"),
    INVALID_CREDENTIALS("invalid_credentials");

    private String value;

    private String descriptionCn;

    ErrorCode(String errCode) {
        this.value = errCode;
    }

    ErrorCode(String errCode, String descriptionCn) {
        this.value = errCode;
        this.descriptionCn = descriptionCn;
    }

    public String getValue() {
        return value;
    }

    public String getDescriptionCn() {
        return descriptionCn;
    }

    public static ErrorCode fromValue(String value) {
        return Arrays.stream(ErrorCode.values())
                .filter(errorCode -> errorCode.value.equals(value)).findFirst()
                .orElse(null);
    }
}
