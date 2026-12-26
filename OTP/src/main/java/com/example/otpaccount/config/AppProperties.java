package com.example.otpaccount.config;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @DefaultValue Otp otp,
        @DefaultValue Registration registration,
        @DefaultValue Account account,
        @DefaultValue Jwt jwt,
        @DefaultValue Notification notification,
        @DefaultValue List<String> courses) {

    public record Otp(
            @DefaultValue("6") int length,
            @DefaultValue("5m") Duration validity,
            @DefaultValue("5") int maxAttempts,
            @DefaultValue("30s") Duration resendCooldown) {
    }

    public record Registration(@DefaultValue("30m") Duration pendingValidity) {
    }

    public record Account(@DefaultValue("12") int numberLength) {
    }

    public record Jwt(String secret, @DefaultValue("otp-account-service") String issuer,
                      @DefaultValue("30m") Duration expiry) {
    }

    public record Notification(@DefaultValue Email email, @DefaultValue Sms sms) {

        public record Email(@DefaultValue("log") String provider, @DefaultValue("no-reply@example.com") String from) {
        }

        public record Sms(@DefaultValue("log") String provider, @DefaultValue Twilio twilio,
                          @DefaultValue SmsGate smsgate) {
        }

        public record Twilio(String accountSid, String authToken, String fromNumber) {
        }

        /** SMSGate (open-source Android SMS gateway, https://sms-gate.app): sends SMS through your own phone's SIM. */
        public record SmsGate(@DefaultValue("https://api.sms-gate.app/3rdparty/v1") String baseUrl,
                              String username, String password) {
        }
    }
}
