package com.benjaminwong.portfolio.common.core.error;

import com.benjaminwong.portfolio.common.core.base.ServiceId;
import com.benjaminwong.portfolio.common.core.exception.BaseException;
import lombok.Getter;

@Getter
public class DomainException extends BaseException {
    private final ErrorCode errorCode;

    public DomainException(ServiceId serviceId, ErrorCode errorCode) {
        super(serviceId, errorCode.code(), errorCode.message());
        this.errorCode = errorCode;
    }
}