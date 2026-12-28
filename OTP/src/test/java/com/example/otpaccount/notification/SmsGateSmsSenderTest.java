package com.example.otpaccount.notification;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.example.otpaccount.config.AppProperties;
import com.example.otpaccount.config.AppProperties.Notification;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

class SmsGateSmsSenderTest {

    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final SmsGateSmsSender sender = new SmsGateSmsSender(builder, properties());

    @Test
    void postsMessageToSmsGateWithBasicAuth() {
        server.expect(requestTo("http://phone:8080/message"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Basic dXNlcjpzZWNyZXQ="))
                .andExpect(content().json(
                        "{\"textMessage\":{\"text\":\"Your OTP is 123456\"},\"phoneNumbers\":[\"+919876543210\"]}"))
                .andRespond(withSuccess("{\"id\":\"abc\",\"state\":\"Pending\"}", MediaType.APPLICATION_JSON));

        sender.send("+919876543210", "Your OTP is 123456");

        server.verify();
    }

    @Test
    void gatewayErrorIsPropagatedSoTheChannelIsReportedAsFailed() {
        server.expect(requestTo("http://phone:8080/message")).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> sender.send("+919876543210", "x")).isInstanceOf(HttpClientErrorException.class);
    }

    private static AppProperties properties() {
        Notification notification = new Notification(
                new Notification.Email("log", "no-reply@example.com"),
                new Notification.Sms("smsgate", new Notification.Twilio(null, null, null),
                        new Notification.SmsGate("http://phone:8080", "user", "secret")));
        return new AppProperties(null, null, null, null, notification, null, null);
    }
}
