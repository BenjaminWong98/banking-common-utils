package com.benjaminwong.portfolio.common.core.exception;

import com.benjaminwong.portfolio.common.core.base.ServiceId;
import lombok.Getter;

@Getter
public class ExternalServiceException extends BaseException {

    private final String serviceName;

    /**
     * Constructor for internal microservices using the ServiceId Enum
     */
    public ExternalServiceException(ServiceId serviceId, String code, String message) {
        super(serviceId, code, message);
        this.serviceName = serviceId.name();
    }

    /**
     * Constructor for third-party or external integrations
     * The downstream service may not have a banking service ID.
     */
    public ExternalServiceException(String serviceName, String code, String message) {
        super(ServiceId.UNKNOWN_SERVICE, code, message);
        this.serviceName = serviceName;
    }
}
