package com.example.otpaccount.notification;

import com.example.otpaccount.domain.OtpPurpose;
import com.example.otpaccount.exception.NotificationException;
import java.time.Duration;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

/**
 * Delivers the same OTP to both the mobile number (SMS) and the email address.
 * Succeeds if at least one channel delivers; fails only if both channels fail.
 */
@Service
public class OtpNotificationService {

    private static final Logger log = LogManager.getLogger(OtpNotificationService.class);

    private final EmailSender emailSender;
    private final SmsSender smsSender;
    private final ObjectProvider<LoadTestOtpRecorder> loadTestRecorder;

    public OtpNotificationService(EmailSender emailSender, SmsSender smsSender,
                                  ObjectProvider<LoadTestOtpRecorder> loadTestRecorder) {
        this.emailSender = emailSender;
        this.smsSender = smsSender;
        this.loadTestRecorder = loadTestRecorder;
        log.info("OTP delivery channels: SMS via {}, email via {}",
                smsSender.getClass().getSimpleName(), emailSender.getClass().getSimpleName());
    }

    public void sendOtp(String name, String email, String mobileNumber, String otp, OtpPurpose purpose,
                        Duration validity) {
        String action = purpose == OtpPurpose.REGISTRATION ? "complete your registration" : "log in";
        long minutes = Math.max(1, validity.toMinutes());
        String text = "Your OTP to " + action + " is " + otp + ". It is valid for " + minutes
                + " minute(s). Do not share it with anyone.";
        loadTestRecorder.ifAvailable(recorder -> recorder.record(email, purpose, otp));

        Exception smsError = null;
        Exception emailError = null;
        try {
            smsSender.send(mobileNumber, text);
        } catch (Exception ex) {
            smsError = ex;
            log.error("Failed to send OTP SMS to {}", mask(mobileNumber), ex);
        }
        try {
            emailSender.send(email, "Your one-time password", "Hello " + name + ",\n\n" + text);
        } catch (Exception ex) {
            emailError = ex;
            log.error("Failed to send OTP email to {}", mask(email), ex);
        }
        if (smsError != null && emailError != null) {
            NotificationException failure = new NotificationException(
                    "Unable to deliver OTP via SMS or email. Please try again later.", smsError);
            failure.addSuppressed(emailError);
            throw failure;
        }
    }

    /**
     * Best-effort confirmation containing the new application number (the login user id). Never fails the caller,
     * since the account is already persisted and the number is also returned in the API response.
     */
    public void sendAccountCreated(String name, String email, String mobileNumber, String accountNumber) {
        String text = "Your registration is complete. Your application number (login id) is " + accountNumber
                + ". Use it with an OTP to log in.";
        try {
            smsSender.send(mobileNumber, text);
        } catch (Exception ex) {
            log.warn("Failed to send account confirmation SMS to {}", mask(mobileNumber), ex);
        }
        try {
            emailSender.send(email, "Your application number", "Hello " + name + ",\n\n" + text);
        } catch (Exception ex) {
            log.warn("Failed to send account confirmation email to {}", mask(email), ex);
        }
    }

    private static String mask(String value) {
        if (value == null || value.length() <= 4) {
            return "****";
        }
        return "****" + value.substring(value.length() - 4);
    }
}
