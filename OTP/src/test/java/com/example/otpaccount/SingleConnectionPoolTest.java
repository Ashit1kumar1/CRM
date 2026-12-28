package com.example.otpaccount;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.otpaccount.domain.State;
import com.example.otpaccount.notification.EmailSender;
import com.example.otpaccount.notification.SmsSender;
import com.example.otpaccount.repository.CityRepository;
import com.example.otpaccount.repository.StateRepository;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Each request must need at most one pooled connection at a time. Nesting the OTP check (its own
 * transaction) inside another transaction needs two, which deadlocks the pool under load; with a
 * one-connection pool that shows up here as a connection timeout.
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:otp-single-conn;DB_CLOSE_DELAY=-1",
        "spring.datasource.hikari.maximum-pool-size=1",
        "spring.datasource.hikari.connection-timeout=250",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.otp.resend-cooldown=0s",
        "app.notification.email.provider=log",
        "app.notification.sms.provider=log",
        "app.course-levels[0].level=PG",
        "app.course-levels[0].courses=MBA",
        "app.courses-file=target/no-courses-file.yml",
        "app.college-file=target/no-college-file.yml"
})
class SingleConnectionPoolTest {

    private static final Pattern OTP_PATTERN = Pattern.compile("OTP to [a-z ]+ is (\\d{6})");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StateRepository stateRepository;

    @Autowired
    private CityRepository cityRepository;

    @MockitoBean
    private SmsSender smsSender;

    @MockitoBean
    private EmailSender emailSender;

    @Test
    void registrationAndLoginNeverNeedASecondConnection() throws Exception {
        String mobile = "+919811111111";
        State state = stateRepository.findAllByOrderByNameAsc().get(0);
        Long city = cityRepository.findByStateIdOrderByNameAsc(state.getId()).get(0).getId();
        String registered = mockMvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"name":"Pool","email":"pool@example.com","courseLevel":"PG","course":"MBA","mobileNumber":"%s",
                                 "stateId":%d,"cityId":%d}
                                """.formatted(mobile, state.getId(), city)))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        String registrationId = JsonPath.read(registered, "$.registrationId");

        String verified = mockMvc.perform(post("/api/registrations/{id}/verify", registrationId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"otp\":\"" + lastOtpSentTo(mobile) + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String accountNumber = JsonPath.read(verified, "$.accountNumber");

        mockMvc.perform(post("/api/auth/otp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":\"" + accountNumber + "\"}"))
                .andExpect(status().isAccepted());
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":\"" + accountNumber + "\",\"otp\":\"" + lastOtpSentTo(mobile)
                                + "\"}"))
                .andExpect(status().isOk());
    }

    private String lastOtpSentTo(String mobile) {
        ArgumentCaptor<String> sms = ArgumentCaptor.forClass(String.class);
        verify(smsSender, atLeastOnce()).send(eq(mobile), sms.capture());
        List<String> messages = sms.getAllValues();
        Matcher m = OTP_PATTERN.matcher(messages.get(messages.size() - 1));
        assertThat(m.find()).isTrue();
        return m.group(1);
    }
}
