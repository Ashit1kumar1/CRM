package com.example.otpaccount;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.otpaccount.domain.Customer;
import com.example.otpaccount.domain.ExamResult;
import com.example.otpaccount.repository.CustomerRepository;
import com.example.otpaccount.repository.ExamResultRepository;
import com.example.otpaccount.repository.IntegrationSyncStateRepository;
import com.example.otpaccount.service.JwtTokenService;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.util.UriComponentsBuilder;

/** Imports results from a fake CodeTantra API and checks matching, idempotent re-sync and who can see what. */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:codetantra-test;DB_CLOSE_DELAY=-1",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "app.notification.email.provider=log",
        "app.notification.sms.provider=log",
        "app.course-levels[0].level=PG",
        "app.course-levels[0].courses=MBA",
        "app.courses-file=target/no-courses-file.yml",
        "app.college-file=target/no-college-file.yml",
        "app.admin.api-key=" + CodeTantraIntegrationTest.ADMIN_KEY,
        "app.codetantra.enabled=true",
        "app.codetantra.auth.api-key=vendor-key",
        "app.codetantra.paging.page-size=2",
        "app.codetantra.initial-delay=PT1H"
})
class CodeTantraIntegrationTest {

    static final String ADMIN_KEY = "test-admin-key";
    private static final HttpServer CODETANTRA = startFakeCodeTantra();
    private static final Map<Integer, String> PAGES = new ConcurrentHashMap<>();
    private static final List<Map<String, String>> REQUESTS = new CopyOnWriteArrayList<>();
    private static volatile int statusCode = 200;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private CustomerRepository customers;

    @Autowired
    private ExamResultRepository examResults;

    @Autowired
    private IntegrationSyncStateRepository syncStates;

    @Autowired
    private JwtTokenService tokens;

    @DynamicPropertySource
    static void codeTantraUrl(DynamicPropertyRegistry registry) {
        registry.add("app.codetantra.base-url",
                () -> "http://localhost:" + CODETANTRA.getAddress().getPort());
    }

    @AfterAll
    static void stopFakeCodeTantra() {
        CODETANTRA.stop(0);
    }

    @BeforeEach
    void reset() {
        examResults.deleteAll();
        syncStates.deleteAll();
        customers.deleteAll();
        PAGES.clear();
        REQUESTS.clear();
        statusCode = 200;
        customers.save(new Customer("MHPUPGMBA2027000001", "Asha", "asha@example.com", "MBA", "PG",
                "+919876543210", "Maharashtra", "Pune", Instant.now()));
        customers.save(new Customer("MHPUPGMBA2027000002", "Ravi", "ravi@example.com", "MBA", "PG",
                "+919811111111", "Maharashtra", "Pune", Instant.now()));
    }

    @Test
    void syncMatchesByEmailAndMobileAndStudentsSeeOnlyTheirResults() throws Exception {
        PAGES.put(1, page(
                result("a1", "ASHA@example.com", "98765 43210", "72.5"),
                result("a2", "ravi@example.com", "+91 98765-43210", "40")));
        PAGES.put(2, page(result("a3", "new@example.com", "9000000000", "55")));

        mockMvc.perform(post("/api/admin/codetantra/sync").header("X-Admin-Api-Key", ADMIN_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fetched").value(3))
                .andExpect(jsonPath("$.created").value(3))
                .andExpect(jsonPath("$.matched").value(1))
                .andExpect(jsonPath("$.mismatched").value(1))
                .andExpect(jsonPath("$.notFound").value(1));

        assertThat(REQUESTS).hasSize(2);
        assertThat(REQUESTS.getFirst()).containsEntry("auth", "Bearer vendor-key")
                .containsEntry("page", "1").containsEntry("size", "2")
                .containsEntry("updatedSince", "2020-01-01T00:00:00Z");
        assertThat(REQUESTS.get(1)).containsEntry("page", "2");

        mockMvc.perform(get("/api/accounts/me/exam-results").header("Authorization", bearer("MHPUPGMBA2027000001")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].examName").value("Final Proctored Exam"))
                .andExpect(jsonPath("$[0].score").value(72.5))
                .andExpect(jsonPath("$[0].proctoringStatus").value("CLEAN"))
                .andExpect(jsonPath("$[0].attemptedAt").value("2027-03-10T05:00:00Z"));
        mockMvc.perform(get("/api/accounts/me/exam-results").header("Authorization", bearer("MHPUPGMBA2027000002")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
        mockMvc.perform(get("/api/admin/exam-results").param("status", "MISMATCH")
                        .header("X-Admin-Api-Key", ADMIN_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].externalId").value("a2"));

        // The unknown student registers; the next sync updates a1 and links a3 without duplicating anything.
        customers.save(new Customer("MHPUPGMBA2027000003", "Neha", "new@example.com", "MBA", "PG",
                "+919000000000", "Maharashtra", "Pune", Instant.now()));
        PAGES.clear();
        REQUESTS.clear();
        PAGES.put(1, page(result("a1", "asha@example.com", "+919876543210", "80")));

        mockMvc.perform(post("/api/admin/codetantra/sync").header("X-Admin-Api-Key", ADMIN_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fetched").value(1))
                .andExpect(jsonPath("$.created").value(0))
                .andExpect(jsonPath("$.relinked").value(1));

        assertThat(REQUESTS).hasSize(1);
        assertThat(Instant.parse(REQUESTS.getFirst().get("updatedSince")))
                .isAfter(Instant.parse("2020-01-01T00:00:00Z"));
        assertThat(examResults.count()).isEqualTo(3);
        assertThat(examResults.findBySourceAndExternalId("CODETANTRA", "a1"))
                .map(ExamResult::getScore).contains(new BigDecimal("80.00"));
        mockMvc.perform(get("/api/accounts/me/exam-results").header("Authorization", bearer("MHPUPGMBA2027000003")))
                .andExpect(jsonPath("$.length()").value(1));
        mockMvc.perform(get("/api/admin/codetantra/status").header("X-Admin-Api-Key", ADMIN_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastStatus").value("SUCCESS"))
                .andExpect(jsonPath("$.results.MATCHED").value(2))
                .andExpect(jsonPath("$.results.MISMATCH").value(1));
    }

    @Test
    void adminApiNeedsTheAdminKey() throws Exception {
        mockMvc.perform(post("/api/admin/codetantra/sync"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/codetantra/status").header("X-Admin-Api-Key", "wrong"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/exam-results").header("Authorization", bearer("MHPUPGMBA2027000001")))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/accounts/me/exam-results"))
                .andExpect(status().isUnauthorized());
        assertThat(REQUESTS).isEmpty();
    }

    @Test
    void vendorErrorIsReportedAndRecorded() throws Exception {
        statusCode = 503;

        mockMvc.perform(post("/api/admin/codetantra/sync").header("X-Admin-Api-Key", ADMIN_KEY))
                .andExpect(status().isBadGateway());
        mockMvc.perform(get("/api/admin/codetantra/status").header("X-Admin-Api-Key", ADMIN_KEY))
                .andExpect(jsonPath("$.lastStatus").value("FAILED"))
                .andExpect(jsonPath("$.lastError").value("CodeTantra returned HTTP 503 for "
                        + "/api/v1/proctored-exams/results"));
    }

    @Test
    void previewShowsMappedAndRawResultsWithoutSaving() throws Exception {
        PAGES.put(1, page(result("a1", "asha@example.com", "9876543210", "72.5")));

        mockMvc.perform(get("/api/admin/codetantra/preview").header("X-Admin-Api-Key", ADMIN_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itemCount").value(1))
                .andExpect(jsonPath("$.mapped[0].mobileNumber").value("+919876543210"))
                .andExpect(jsonPath("$.rawSample.attemptId").value("a1"));
        assertThat(examResults.count()).isZero();
    }

    private String bearer(String accountNumber) {
        return "Bearer " + tokens.issue(accountNumber).accessToken();
    }

    private static String page(String... results) {
        return "{\"data\":[" + String.join(",", results) + "],\"total\":" + results.length + "}";
    }

    private static String result(String attemptId, String email, String mobile, String score) {
        return """
                {"attemptId":"%s","student":{"email":"%s","mobile":"%s"},
                 "exam":{"id":"EX-1","name":"Final Proctored Exam"},"score":%s,"maxScore":"100",
                 "result":"PASS","proctoring":{"status":"CLEAN","violationCount":0},
                 "submittedAt":"2027-03-10 10:30:00"}
                """.formatted(attemptId, email, mobile, score);
    }

    private static HttpServer startFakeCodeTantra() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/api/v1/proctored-exams/results", exchange -> {
                Map<String, String> request = new ConcurrentHashMap<>(UriComponentsBuilder
                        .fromUri(exchange.getRequestURI()).build().getQueryParams().toSingleValueMap());
                String auth = exchange.getRequestHeaders().getFirst("Authorization");
                if (auth != null) {
                    request.put("auth", auth);
                }
                REQUESTS.add(request);
                int page = Integer.parseInt(request.getOrDefault("page", "1"));
                byte[] body = (statusCode == 200 ? PAGES.getOrDefault(page, page()) : "{\"error\":\"down\"}")
                        .getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(statusCode, body.length);
                try (OutputStream out = exchange.getResponseBody()) {
                    out.write(body);
                }
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
