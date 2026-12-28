package com.example.otpaccount;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.otpaccount.domain.State;
import com.example.otpaccount.notification.EmailSender;
import com.example.otpaccount.notification.SmsSender;
import com.example.otpaccount.repository.CityRepository;
import com.example.otpaccount.repository.CustomerRepository;
import com.example.otpaccount.repository.StateRepository;
import com.example.otpaccount.service.ApplicationNumberGenerator;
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

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:otp-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.otp.resend-cooldown=0s",
        "app.otp.max-attempts=3",
        "app.notification.email.provider=log",
        "app.notification.sms.provider=log",
        "app.course-levels[0].level=PG",
        "app.course-levels[0].courses=MBA",
        "app.course-levels[1].level=UG",
        "app.course-levels[1].courses=B.Tech CSE",
        "app.courses-file=target/no-courses-file.yml",
        "app.college-file=target/no-college-file.yml"
})
class RegistrationAndLoginFlowTest {

    private static final Pattern OTP_PATTERN = Pattern.compile("OTP to [a-z ]+ is (\\d{6})");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private StateRepository stateRepository;

    @Autowired
    private CityRepository cityRepository;

    @Autowired
    private ApplicationNumberGenerator applicationNumberGenerator;

    @MockitoBean
    private SmsSender smsSender;

    @MockitoBean
    private EmailSender emailSender;

    @Test
    void registerVerifyAndLoginWithAccountNumberAndOtp() throws Exception {
        String registrationId = register("Asha", "asha@example.com", "+919876543210");
        String registrationOtp = lastOtpSentTo("+919876543210", "asha@example.com");

        assertThat(customerRepository.existsByEmailIgnoreCase("asha@example.com"))
                .as("customer must not be saved before OTP verification").isFalse();

        String verifyBody = mockMvc.perform(post("/api/registrations/{id}/verify", registrationId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"otp\":\"" + registrationOtp + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Asha"))
                .andExpect(jsonPath("$.course").value("MBA"))
                .andExpect(jsonPath("$.courseLevel").value("PG"))
                .andReturn().getResponse().getContentAsString();
        String accountNumber = JsonPath.read(verifyBody, "$.accountNumber");
        State state = stateRepository.findAllByOrderByNameAsc().get(0);
        String cityCode = cityRepository.findByStateIdOrderByNameAsc(state.getId()).get(0).getCode();
        assertThat(state.getCode()).isEqualTo("AN");
        assertThat(accountNumber).as("state + city + course level + course + academic year + sequence")
                .matches("AN" + cityCode + "PG" + "MBA" + applicationNumberGenerator.academicYear() + "\\d{6}");
        assertThat(customerRepository.findByAccountNumber(accountNumber)).isPresent();

        mockMvc.perform(get("/api/accounts/me")).andExpect(status().isUnauthorized());

        clearInvocations(smsSender, emailSender);
        mockMvc.perform(post("/api/auth/otp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":\" " + accountNumber.toLowerCase() + " \"}"))
                .andExpect(status().isAccepted());
        String loginOtp = lastOtpSentTo("+919876543210", "asha@example.com");

        String loginBody = mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(accountNumber, loginOtp)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tokenType").value("Bearer"))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(loginBody, "$.accessToken");

        mockMvc.perform(get("/api/accounts/me").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountNumber").value(accountNumber))
                .andExpect(jsonPath("$.email").value("asha@example.com"));

        // An OTP is single use.
        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content(loginJson(accountNumber, loginOtp)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void wrongOtpIsRejectedAndOtpIsLockedAfterMaxAttempts() throws Exception {
        String registrationId = register("Ravi", "ravi@example.com", "+919800000001");
        String otp = lastOtpSentTo("+919800000001", "ravi@example.com");
        String wrongOtp = otp.equals("000000") ? "111111" : "000000";

        for (int i = 0; i < 3; i++) {
            mockMvc.perform(post("/api/registrations/{id}/verify", registrationId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"otp\":\"" + wrongOtp + "\"}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value("Invalid OTP."));
        }

        mockMvc.perform(post("/api/registrations/{id}/verify", registrationId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"otp\":\"" + otp + "\"}"))
                .andExpect(status().isBadRequest());
        assertThat(customerRepository.existsByEmailIgnoreCase("ravi@example.com")).isFalse();
    }

    @Test
    void openApiDocsArePublicAndListAllEndpoints() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/registrations'].post").exists())
                .andExpect(jsonPath("$.paths['/api/registrations/{registrationId}/verify'].post").exists())
                .andExpect(jsonPath("$.paths['/api/registrations/{registrationId}/resend-otp'].post").exists())
                .andExpect(jsonPath("$.paths['/api/auth/otp'].post").exists())
                .andExpect(jsonPath("$.paths['/api/auth/login'].post").exists())
                .andExpect(jsonPath("$.paths['/api/courses'].get").exists())
                .andExpect(jsonPath("$.paths['/api/college'].get").exists())
                .andExpect(jsonPath("$.paths['/api/states'].get").exists())
                .andExpect(jsonPath("$.paths['/api/states/{stateId}/cities'].get").exists())
                .andExpect(jsonPath("$.paths['/api/accounts/me'].get.security[0].bearerAuth").exists());
    }

    @Test
    void duplicateEmailCannotRegisterAgain() throws Exception {
        String registrationId = register("Meena", "meena@example.com", "+919800000002");
        String otp = lastOtpSentTo("+919800000002", "meena@example.com");
        mockMvc.perform(post("/api/registrations/{id}/verify", registrationId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"otp\":\"" + otp + "\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                        .content(registrationJson("Meena", "MEENA@example.com", "+919800000003")))
                .andExpect(status().isConflict());
    }

    @Test
    void registrationInputIsValidatedFieldByField() throws Exception {
        mockMvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"  \",\"email\":\"not-an-email\",\"course\":\"@@\","
                                + "\"mobileNumber\":\"9876543210\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Validation failed"))
                .andExpect(jsonPath("$.errors.length()").value(7))
                .andExpect(jsonPath("$.errors[?(@.field=='name')].message").value("Name is required"))
                .andExpect(jsonPath("$.errors[?(@.field=='email')]").exists())
                .andExpect(jsonPath("$.errors[?(@.field=='courseLevel')].message").value("Course level is required"))
                .andExpect(jsonPath("$.errors[?(@.field=='course')]").exists())
                .andExpect(jsonPath("$.errors[?(@.field=='mobileNumber')]").exists())
                .andExpect(jsonPath("$.errors[?(@.field=='stateId')].message").value("State is required"))
                .andExpect(jsonPath("$.errors[?(@.field=='cityId')].message").value("City is required"));
    }

    @Test
    void collegeDetailsArePublicAndListOfferedCoursesAsPrograms() throws Exception {
        mockMvc.perform(get("/api/college"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Your College"))
                .andExpect(jsonPath("$.programs.length()").value(2))
                .andExpect(jsonPath("$.programs[0]").value("MBA"))
                .andExpect(jsonPath("$.theme.primary").value("#1e2a78"));
    }

    @Test
    void courseMustBeAnOfferedCourseOfTheSelectedLevelAndIsSavedWithTheConfiguredSpelling() throws Exception {
        mockMvc.perform(get("/api/course-levels"))
                .andExpect(status().isOk())
                .andExpect(content().json("[\"PG\",\"UG\"]", true));
        mockMvc.perform(get("/api/courses").param("level", "ug"))
                .andExpect(status().isOk())
                .andExpect(content().json("[\"B.Tech CSE\"]", true));
        mockMvc.perform(get("/api/courses").param("level", "PhD"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        mockMvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                        .content(registrationJson("Neha", "neha@example.com", "+919800000004", "UG", "MBA")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("course"))
                .andExpect(jsonPath("$.errors[0].message").value("MBA is not a UG course. Choose one of: B.Tech CSE"));
        mockMvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                        .content(registrationJson("Neha", "neha@example.com", "+919800000004", "PhD", "MBA")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("courseLevel"))
                .andExpect(jsonPath("$.errors[0].message").value("Course level must be one of: PG, UG"));

        mockMvc.perform(get("/api/courses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0]").value("MBA"))
                .andExpect(jsonPath("$[1]").value("B.Tech CSE"));

        mockMvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                        .content(registrationJson("Neha", "neha@example.com", "+919800000004", "Java")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("course"))
                .andExpect(jsonPath("$.errors[0].message").value("Course must be one of: MBA, B.Tech CSE"));

        String body = mockMvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                        .content(registrationJson("Neha", "neha@example.com", "+919800000004", " b.tech   cse ")))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        String otp = lastOtpSentTo("+919800000004", "neha@example.com");
        mockMvc.perform(post("/api/registrations/{id}/verify", JsonPath.<String>read(body, "$.registrationId"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"otp\":\"" + otp + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.course").value("B.Tech CSE"))
                .andExpect(jsonPath("$.courseLevel").value("UG"))
                .andExpect(jsonPath("$.accountNumber", org.hamcrest.Matchers.endsWith(
                        "UGBTCSE" + applicationNumberGenerator.academicYear() + "000001")));
    }

    @Test
    void stateAndCityComeFromTheDatabaseAndAreSavedByName() throws Exception {
        String states = mockMvc.perform(get("/api/states"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(36))
                .andExpect(jsonPath("$[0].name").value("Andaman and Nicobar Islands"))
                .andReturn().getResponse().getContentAsString();
        long bihar = ((Number) JsonPath.<List<Object>>read(states, "$[?(@.name=='Bihar')].id").get(0)).longValue();
        long delhi = ((Number) JsonPath.<List<Object>>read(states, "$[?(@.name=='Delhi')].id").get(0)).longValue();

        String cities = mockMvc.perform(get("/api/states/{id}/cities", bihar))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name=='Patna')]").exists())
                .andExpect(jsonPath("$[?(@.name=='Gaya')]").exists())
                .andExpect(jsonPath("$[?(@.name=='Pune')]").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        long patna = ((Number) JsonPath.<List<Object>>read(cities, "$[?(@.name=='Patna')].id").get(0)).longValue();

        mockMvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                        .content(registrationJson("Sita", "sita@example.com", "+919800000005", delhi, patna)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("cityId"))
                .andExpect(jsonPath("$.errors[0].message").value("City is not in the selected state"));
        mockMvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                        .content(registrationJson("Sita", "sita@example.com", "+919800000005", null, patna)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("stateId"))
                .andExpect(jsonPath("$.errors[0].message").value("State is required"));
        mockMvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                        .content(registrationJson("Sita", "sita@example.com", "+919800000005", bihar, null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("cityId"))
                .andExpect(jsonPath("$.errors[0].message").value("City is required"));
        mockMvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                        .content(registrationJson("Sita", "sita@example.com", "+919800000005", 999999L, patna)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].message").value("State is not valid"));

        String body = mockMvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                        .content(registrationJson("Sita", "sita@example.com", "+919800000005", bihar, patna)))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        String otp = lastOtpSentTo("+919800000005", "sita@example.com");
        mockMvc.perform(post("/api/registrations/{id}/verify", JsonPath.<String>read(body, "$.registrationId"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"otp\":\"" + otp + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.state").value("Bihar"))
                .andExpect(jsonPath("$.city").value("Patna"));
    }

    @Test
    void applicationNumbersCountUpPerStateCityLevelCourseAndYear() throws Exception {
        State bihar = stateRepository.findAllByOrderByNameAsc().stream()
                .filter(s -> s.getName().equals("Bihar")).findFirst().orElseThrow();
        var gaya = cityRepository.findByStateIdOrderByNameAsc(bihar.getId()).stream()
                .filter(c -> c.getName().equals("Gaya")).findFirst().orElseThrow();
        String prefix = "BR" + gaya.getCode() + "PG" + "MBA" + applicationNumberGenerator.academicYear();
        assertThat(bihar.getCode()).isEqualTo("BR");
        assertThat(gaya.getCode()).matches("[A-Z]{2}");

        assertThat(registerAndVerify("Gita", "gita@example.com", "+919800000011", bihar.getId(), gaya.getId()))
                .isEqualTo(prefix + "000001");
        assertThat(registerAndVerify("Hari", "hari@example.com", "+919800000012", bihar.getId(), gaya.getId()))
                .isEqualTo(prefix + "000002");
    }

    private String registerAndVerify(String name, String email, String mobile, Long stateId, Long cityId)
            throws Exception {
        String body = mockMvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                        .content(registrationJson(name, email, mobile, stateId, cityId)))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        String otp = lastOtpSentTo(mobile, email);
        String verified = mockMvc.perform(post("/api/registrations/{id}/verify",
                                JsonPath.<String>read(body, "$.registrationId"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"otp\":\"" + otp + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(verified, "$.accountNumber");
    }

    @Test
    void mobileNumberMustBeCountryCodePlusTenDigits() throws Exception {
        for (String bad : List.of("+91987654321", "+9198765432100", "+919876", "919876543210",
                "+0919876543210", "+91-98765-4321a")) {
            mockMvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                            .content(registrationJson("Kiran", "kiran@example.com", bad)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors[0].field").value("mobileNumber"));
        }

        // Separators are stripped before validation; 1- and 3-digit country codes are accepted.
        register("Kiran", "kiran@example.com", "+1 (987) 654-3210");
        lastOtpSentTo("+19876543210", "kiran@example.com");
        register("Omar", "omar@example.com", "+971 50123 45678");
        lastOtpSentTo("+9715012345678", "omar@example.com");
    }

    @Test
    void registrationIdAndOtpFormatAreValidated() throws Exception {
        mockMvc.perform(post("/api/registrations/{id}/verify", "not-a-uuid")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"otp\":\"12ab\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("otp"))
                .andExpect(jsonPath("$.errors[0].message").value("OTP must be exactly 6 digits"))
                .andExpect(jsonPath("$.errors[1].field").value("registrationId"));

        mockMvc.perform(post("/api/registrations/{id}/resend-otp", "123"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].message").value("registrationId must be a valid UUID"));

        mockMvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON).content("{bad json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Request body is missing or is not valid JSON."));
    }

    @Test
    void loginInputFormatIsValidatedBeforeAuthentication() throws Exception {
        mockMvc.perform(post("/api/auth/otp").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":\"012\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("accountNumber"));

        mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"accountNumber\":\"\",\"otp\":\"12\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].message").value("Application number is required"))
                .andExpect(jsonPath("$.errors[1].message").value("OTP must be exactly 6 digits"));
    }

    private String register(String name, String email, String mobile) throws Exception {
        String body = mockMvc.perform(post("/api/registrations").contentType(MediaType.APPLICATION_JSON)
                        .content(registrationJson(name, email, mobile)))
                .andExpect(status().isAccepted())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.registrationId");
    }

    /** Asserts the OTP was sent to both mobile and email and returns it. */
    private String lastOtpSentTo(String mobile, String email) {
        ArgumentCaptor<String> sms = ArgumentCaptor.forClass(String.class);
        verify(smsSender, atLeastOnce()).send(eq(mobile), sms.capture());
        ArgumentCaptor<String> mail = ArgumentCaptor.forClass(String.class);
        verify(emailSender, atLeastOnce()).send(eq(email), anyString(), mail.capture());

        String otp = extractOtp(sms.getAllValues());
        assertThat(extractOtp(mail.getAllValues())).isEqualTo(otp);
        return otp;
    }

    private static String extractOtp(List<String> messages) {
        for (int i = messages.size() - 1; i >= 0; i--) {
            Matcher m = OTP_PATTERN.matcher(messages.get(i));
            if (m.find()) {
                return m.group(1);
            }
        }
        throw new AssertionError("No OTP found in " + messages);
    }

    private String registrationJson(String name, String email, String mobile) {
        return registrationJson(name, email, mobile, "MBA");
    }

    private String registrationJson(String name, String email, String mobile, String course) {
        return registrationJson(name, email, mobile, levelOf(course), course);
    }

    private String registrationJson(String name, String email, String mobile, String level, String course) {
        State state = stateRepository.findAllByOrderByNameAsc().get(0);
        Long city = cityRepository.findByStateIdOrderByNameAsc(state.getId()).get(0).getId();
        return registrationJson(name, email, mobile, level, course, state.getId(), city);
    }

    private static String registrationJson(String name, String email, String mobile, Long stateId, Long cityId) {
        return registrationJson(name, email, mobile, "MBA", stateId, cityId);
    }

    /** Test courses: MBA is PG, B.Tech CSE is UG. */
    private static String levelOf(String course) {
        return course.strip().equalsIgnoreCase("MBA") ? "PG" : "UG";
    }

    private static String registrationJson(String name, String email, String mobile, String course,
                                           Long stateId, Long cityId) {
        return registrationJson(name, email, mobile, levelOf(course), course, stateId, cityId);
    }

    private static String registrationJson(String name, String email, String mobile, String level, String course,
                                           Long stateId, Long cityId) {
        return "{\"name\":\"" + name + "\",\"email\":\"" + email + "\",\"courseLevel\":\"" + level
                + "\",\"course\":\"" + course
                + "\",\"mobileNumber\":\"" + mobile + "\",\"stateId\":" + stateId + ",\"cityId\":" + cityId + "}";
    }

    private static String loginJson(String accountNumber, String otp) {
        return "{\"accountNumber\":\"" + accountNumber + "\",\"otp\":\"" + otp + "\"}";
    }
}
