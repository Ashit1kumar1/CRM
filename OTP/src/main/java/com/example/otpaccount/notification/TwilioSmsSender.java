package com.example.otpaccount.notification;

import com.example.otpaccount.config.AppProperties;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

/**
 * Sends SMS through the Twilio REST API (no SDK dependency required).
 */
@Component
@ConditionalOnProperty(name = "app.notification.sms.provider", havingValue = "twilio")
public class TwilioSmsSender implements SmsSender {

    private final RestClient restClient;
    private final String accountSid;
    private final String fromNumber;

    public TwilioSmsSender(RestClient.Builder builder, AppProperties properties) {
        AppProperties.Notification.Twilio twilio = properties.notification().sms().twilio();
        if (twilio == null || !StringUtils.hasText(twilio.accountSid()) || !StringUtils.hasText(twilio.authToken())
                || !StringUtils.hasText(twilio.fromNumber())) {
            throw new IllegalStateException(
                    "app.notification.sms.twilio.account-sid, auth-token and from-number must be configured");
        }
        this.accountSid = twilio.accountSid();
        this.fromNumber = twilio.fromNumber();
        String basic = Base64.getEncoder().encodeToString(
                (twilio.accountSid() + ":" + twilio.authToken()).getBytes(StandardCharsets.UTF_8));
        this.restClient = builder
                .baseUrl("https://api.twilio.com/2010-04-01")
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Basic " + basic)
                .build();
    }

    @Override
    public void send(String mobileNumber, String message) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("To", mobileNumber);
        form.add("From", fromNumber);
        form.add("Body", message);
        restClient.post()
                .uri("/Accounts/{sid}/Messages.json", accountSid)
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(form)
                .retrieve()
                .toBodilessEntity();
    }
}
