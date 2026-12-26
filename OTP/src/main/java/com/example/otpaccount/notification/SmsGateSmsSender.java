package com.example.otpaccount.notification;

import com.example.otpaccount.config.AppProperties;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

/**
 * Sends SMS through SMSGate (https://sms-gate.app), the open-source Android SMS gateway. Messages leave from the SIM of
 * the Android phone running the app, so there is no per-message gateway fee. Works with the public cloud server
 * (default base URL) or the phone's Local Server mode (http://&lt;phone-ip&gt;:8080).
 */
@Component
@ConditionalOnProperty(name = "app.notification.sms.provider", havingValue = "smsgate")
public class SmsGateSmsSender implements SmsSender {

    private final RestClient restClient;

    public SmsGateSmsSender(RestClient.Builder builder, AppProperties properties) {
        AppProperties.Notification.SmsGate gate = properties.notification().sms().smsgate();
        if (gate == null || !StringUtils.hasText(gate.username()) || !StringUtils.hasText(gate.password())) {
            throw new IllegalStateException(
                    "app.notification.sms.smsgate.username and password must be configured");
        }
        String basic = Base64.getEncoder().encodeToString(
                (gate.username() + ":" + gate.password()).getBytes(StandardCharsets.UTF_8));
        this.restClient = builder
                .baseUrl(gate.baseUrl())
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Basic " + basic)
                .build();
    }

    @Override
    public void send(String mobileNumber, String message) {
        restClient.post()
                .uri("/message")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("textMessage", Map.of("text", message), "phoneNumbers", List.of(mobileNumber)))
                .retrieve()
                .toBodilessEntity();
    }
}
