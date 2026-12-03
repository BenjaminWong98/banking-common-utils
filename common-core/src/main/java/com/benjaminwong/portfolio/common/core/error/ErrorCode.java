package com.benjaminwong.portfolio.common.core.error;

public interface ErrorCode {
    String code();
    String message();
    default int httpStatus() { return 400; }
}
