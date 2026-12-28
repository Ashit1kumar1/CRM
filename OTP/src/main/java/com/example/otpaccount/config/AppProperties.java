package com.example.otpaccount.config;

import java.time.Duration;
import java.time.ZoneId;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "app")
public record AppProperties(
        @DefaultValue Otp otp,
        @DefaultValue Registration registration,
        @DefaultValue ApplicationNumber applicationNumber,
        @DefaultValue Jwt jwt,
        @DefaultValue Notification notification,
        @DefaultValue List<String> courses,
        @DefaultValue List<CourseCode> courseCodes) {

    public record Otp(
            @DefaultValue("6") int length,
            @DefaultValue("5m") Duration validity,
            @DefaultValue("5") int maxAttempts,
            @DefaultValue("30s") Duration resendCooldown) {
    }

    public record Registration(@DefaultValue("30m") Duration pendingValidity) {
    }

    /**
     * Application number = state code + city code + course code + academic year + 6-digit sequence,
     * e.g. MHPUBBA2027000001.
     *
     * @param academicYear         fixed year to use; when null it is worked out from today's date
     * @param nextSessionFromMonth from this month (1-12) on, applications are for next year's session
     * @param timeZone             zone used to read today's date
     */
    public record ApplicationNumber(
            Integer academicYear,
            @DefaultValue("9") int nextSessionFromMonth,
            @DefaultValue("Asia/Kolkata") ZoneId timeZone) {
    }

    /** Overrides the course code used in application numbers, e.g. B.Tech CSE -> BTCSE. */
    public record CourseCode(String course, String code) {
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
