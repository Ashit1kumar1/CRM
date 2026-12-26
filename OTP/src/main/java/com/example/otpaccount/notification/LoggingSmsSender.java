package com.example.otpaccount.notification;

import jakarta.annotation.PostConstruct;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Development-only sender that writes the SMS (including the OTP) to the application log.
 */
@Component
@ConditionalOnProperty(name = "app.notification.sms.provider", havingValue = "log", matchIfMissing = true)
public class LoggingSmsSender implements SmsSender {

    private static final Logger log = LogManager.getLogger(LoggingSmsSender.class);

    @PostConstruct
    void warn() {
        log.warn("SMS provider is 'log': OTP SMS messages are written to the log. Do NOT use this in production.");
    }

    @Override
    public void send(String mobileNumber, String message) {
        log.info("[SMS] to={} message='{}'", mobileNumber, message);
    }
}
