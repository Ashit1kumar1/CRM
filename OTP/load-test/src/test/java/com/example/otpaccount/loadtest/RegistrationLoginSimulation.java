package com.example.otpaccount.loadtest;

import static io.gatling.javaapi.core.CoreDsl.StringBody;
import static io.gatling.javaapi.core.CoreDsl.asLongAsDuring;
import static io.gatling.javaapi.core.CoreDsl.constantConcurrentUsers;
import static io.gatling.javaapi.core.CoreDsl.exec;
import static io.gatling.javaapi.core.CoreDsl.jmesPath;
import static io.gatling.javaapi.core.CoreDsl.jsonPath;
import static io.gatling.javaapi.core.CoreDsl.pause;
import static io.gatling.javaapi.core.CoreDsl.rampConcurrentUsers;
import static io.gatling.javaapi.core.CoreDsl.scenario;
import static io.gatling.javaapi.core.CoreDsl.slo;
import static io.gatling.javaapi.http.HttpDsl.http;
import static io.gatling.javaapi.http.HttpDsl.status;

import io.gatling.javaapi.core.ChainBuilder;
import io.gatling.javaapi.core.ClosedInjectionStep;
import io.gatling.javaapi.core.ScenarioBuilder;
import io.gatling.javaapi.core.Simulation;
import io.gatling.javaapi.http.HttpProtocolBuilder;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Stream;

/**
 * Full user journey under a stepped, closed-model load (each virtual user restarts as soon as it finishes):
 * load the register page data, register, verify the registration OTP, request a login OTP, log in and call a
 * secured API. Each step ramps to the next concurrency level and holds it, so throughput and latency can be
 * compared per level to find the breaking point.
 *
 * <p>System properties (all optional): {@code baseUrls} (comma separated; virtual users are spread round-robin,
 * e.g. over several instances), {@code steps} (default 50,200,500), {@code rampSeconds} (30),
 * {@code holdSeconds} (60), {@code courseLevel} (PG), {@code course} (MBA), {@code otpDir}, {@code otpWaitSeconds} (15),
 * {@code maxFailedPercent} (1), {@code p95Millis} (2000).
 */
public class RegistrationLoginSimulation extends Simulation {

    private static final String[] BASE_URLS = System.getProperty("baseUrls", "http://localhost:8081").split(",");
    private static final int[] STEPS = Arrays.stream(System.getProperty("steps", "50,200,500").split(","))
            .map(String::trim).mapToInt(Integer::parseInt).toArray();
    private static final Duration RAMP = Duration.ofSeconds(Long.getLong("rampSeconds", 30));
    private static final Duration HOLD = Duration.ofSeconds(Long.getLong("holdSeconds", 60));
    private static final Duration OTP_WAIT = Duration.ofSeconds(Long.getLong("otpWaitSeconds", 15));
    private static final String COURSE_LEVEL = System.getProperty("courseLevel", "PG");
    private static final String COURSE = System.getProperty("course", "MBA");
    private static final double MAX_FAILED_PERCENT = Double.parseDouble(System.getProperty("maxFailedPercent", "1"));
    private static final int P95_MILLIS = Integer.getInteger("p95Millis", 2000);

    private static final OtpInbox INBOX = new OtpInbox(Path.of(System.getProperty("otpDir", "../data/loadtest")));
    private static final AtomicLong OTP_NOT_RECEIVED = new AtomicLong();

    // Unique email and +91 mobile per virtual user; the random block keeps repeated runs on one database apart.
    private static final String RUN_ID = Long.toString(System.currentTimeMillis(), 36);
    private static final int MOBILE_BLOCK = 1000 + new SecureRandom().nextInt(9000);
    private static final AtomicLong SEQUENCE = new AtomicLong();

    private final Iterator<Map<String, Object>> users = Stream.generate(() -> {
        long n = SEQUENCE.incrementAndGet();
        return Map.<String, Object>of(
                "email", "lt-" + RUN_ID + "-" + n + "@loadtest.example",
                "mobile", "+919" + MOBILE_BLOCK + String.format("%05d", n % 100_000));
    }).iterator();

    private final HttpProtocolBuilder protocol = http
            .baseUrls(BASE_URLS)
            .acceptHeader("application/json")
            .contentTypeHeader("application/json")
            // Pool connections like a load balancer / browser fleet would, instead of one per short-lived user.
            .shareConnections();

    private static ChainBuilder awaitOtp(String purpose) {
        return exec(session -> session.remove("otp"))
                .asLongAsDuring(session -> !session.contains("otp"), OTP_WAIT).on(
                        exec(session -> INBOX.take(session.getString("email"), purpose)
                                .map(otp -> session.set("otp", otp))
                                .orElse(session))
                                .doIf(session -> !session.contains("otp")).then(pause(Duration.ofMillis(100))))
                .exec(session -> {
                    if (session.contains("otp")) {
                        return session;
                    }
                    OTP_NOT_RECEIVED.incrementAndGet();
                    return session.markAsFailed();
                })
                .exitHereIfFailed();
    }

    private final ScenarioBuilder journey = scenario("Register, verify OTP, log in")
            .feed(users)
            .exec(http("GET /api/courses").get("/api/courses").check(status().is(200)))
            .exec(http("GET /api/college").get("/api/college").check(status().is(200)))
            .exec(http("GET /api/states").get("/api/states")
                    .check(status().is(200), jsonPath("$[*].id").findRandom().saveAs("stateId")))
            .exec(http("GET /api/states/{id}/cities").get("/api/states/#{stateId}/cities")
                    .check(status().is(200), jsonPath("$[*].id").findRandom().saveAs("cityId")))
            .exitHereIfFailed()
            .exec(http("POST /api/registrations").post("/api/registrations")
                    .body(StringBody("{\"name\":\"Load Test User\",\"email\":\"#{email}\",\"courseLevel\":\"" + COURSE_LEVEL + "\",\"course\":\"" + COURSE
                            + "\",\"mobileNumber\":\"#{mobile}\",\"stateId\":#{stateId},\"cityId\":#{cityId}}"))
                    .check(status().is(202), jmesPath("registrationId").saveAs("registrationId")))
            .exitHereIfFailed()
            .exec(awaitOtp("REGISTRATION"))
            .exec(http("POST /api/registrations/{id}/verify").post("/api/registrations/#{registrationId}/verify")
                    .body(StringBody("{\"otp\":\"#{otp}\"}"))
                    .check(status().is(200), jmesPath("accountNumber").saveAs("accountNumber")))
            .exitHereIfFailed()
            .exec(http("POST /api/auth/otp").post("/api/auth/otp")
                    .body(StringBody("{\"accountNumber\":\"#{accountNumber}\"}"))
                    .check(status().is(202)))
            .exitHereIfFailed()
            .exec(awaitOtp("LOGIN"))
            .exec(http("POST /api/auth/login").post("/api/auth/login")
                    .body(StringBody("{\"accountNumber\":\"#{accountNumber}\",\"otp\":\"#{otp}\"}"))
                    .check(status().is(200), jmesPath("accessToken").saveAs("accessToken")))
            .exitHereIfFailed()
            .exec(http("GET /api/accounts/me").get("/api/accounts/me")
                    .header("Authorization", "Bearer #{accessToken}")
                    .check(status().is(200)));

    {
        List<ClosedInjectionStep> injection = new ArrayList<>();
        int previous = 0;
        for (int level : STEPS) {
            injection.add(rampConcurrentUsers(previous).to(level).during(RAMP));
            injection.add(constantConcurrentUsers(level).during(HOLD));
            previous = level;
        }
        System.out.printf("Load test: baseUrls=%s steps=%s ramp=%ss hold=%ss%n", String.join(",", BASE_URLS),
                Arrays.toString(STEPS), RAMP.toSeconds(), HOLD.toSeconds());

        setUp(journey.injectClosed(injection.toArray(ClosedInjectionStep[]::new)))
                .protocols(protocol)
                .slos(
                        slo.requests().errorRatio().lt(MAX_FAILED_PERCENT),
                        slo.requests().responseTime().percentile(95).lt(P95_MILLIS));
    }

    @Override
    public void after() {
        INBOX.close();
        System.out.println("Virtual users that never received an OTP: " + OTP_NOT_RECEIVED.get());
    }
}
