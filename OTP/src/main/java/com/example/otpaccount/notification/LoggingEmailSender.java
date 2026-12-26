package com.example.otpaccount.notification;

import jakarta.annotation.PostConstruct;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Development-only sender that writes the email (including the OTP) to the application log.
 */
@Component
@ConditionalOnProperty(name = "app.notification.email.provider", havingValue = "log", matchIfMissing = true)
public class LoggingEmailSender implements EmailSender {

    private static final Logger log = LogManager.getLogger(LoggingEmailSender.class);

    @PostConstruct
    void warn() {
        log.warn("Email provider is 'log': OTP emails are written to the log. Do NOT use this in production.");
    }

    @Override
    public void send(String to, String subject, String body) {
        log.info("[EMAIL] to={} subject='{}' body='{}'", to, subject, body);
    }
}
