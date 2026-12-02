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
     * Defaults ServiceId to API_GATEWAY or a generic EXTERNAL type
     */
    public ExternalServiceException(String serviceName, String code, String message) {
        super(ServiceId.API_GATEWAY, code, message); // Mapping unknown externals to Gateway context
        this.serviceName = serviceName;
    }
}