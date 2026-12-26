package com.example.otpaccount.exception;

import org.springframework.http.HttpStatus;

public class NotificationException extends ApiException {

    public NotificationException(String message, Throwable cause) {
        super(HttpStatus.SERVICE_UNAVAILABLE, message, cause);
    }
}
