package com.example.otpaccount.config;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Stops the application from starting with the {@code loadtest} profile unless email and SMS are log-only,
 * so a load test can never send real messages (or burn through the Gmail sending quota).
 */
@Component
@Profile("loadtest")
public class LoadTestSafetyGuard {

    public LoadTestSafetyGuard(AppProperties properties) {
        requireLogOnly(properties.notification().email().provider(), properties.notification().sms().provider());
    }

    static void requireLogOnly(String emailProvider, String smsProvider) {
        if (!"log".equals(emailProvider) || !"log".equals(smsProvider)) {
            throw new IllegalStateException("The 'loadtest' profile requires email and SMS provider 'log' (found email="
                    + emailProvider + ", sms=" + smsProvider + ") so that no real messages are sent.");
        }
    }
}
