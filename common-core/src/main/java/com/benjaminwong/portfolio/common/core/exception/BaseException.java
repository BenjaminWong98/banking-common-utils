package com.benjaminwong.portfolio.common.core.exception;

import com.benjaminwong.portfolio.common.core.base.ServiceId;
import lombok.Getter;

@Getter
public abstract class BaseException extends RuntimeException {
    private final String code;
    private final ServiceId serviceId; // Type-safe identification

    public BaseException(ServiceId serviceId, String code, String message) {
        super(message);
        this.serviceId = serviceId;
        this.code = code;
    }
}