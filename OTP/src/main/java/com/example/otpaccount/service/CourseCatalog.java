package com.example.otpaccount.service;

import com.example.otpaccount.config.AppProperties;
import com.example.otpaccount.config.AppProperties.CourseCode;
import com.example.otpaccount.validation.InputNormalizer;
import com.example.otpaccount.validation.ValidationPatterns;
import java.io.IOException;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * The courses a customer can register for, configured with {@code app.courses}
 * (default list in application.yml, overridden by ./config/courses.yml).
 * Matching is case-insensitive and whitespace-insensitive; the configured spelling is what gets stored.
 * <p>
 * Each course has a code of 1-6 letters/digits used in application numbers: its letters and digits in upper case
 * (B.Com -> BCOM) unless {@code app.course-codes} sets one (B.Tech CSE -> BTCSE). Codes must be unique.
 * <p>
 * ./config/courses.yml is watched while the app runs: a valid edit is applied within a few seconds, an invalid
 * edit is logged and ignored (the last good list stays in use).
 */
@Component
public class CourseCatalog {

    private static final Logger log = LogManager.getLogger(CourseCatalog.class);
    private static final Pattern COURSE = Pattern.compile(ValidationPatterns.COURSE);
    private static final Pattern CODE = Pattern.compile("^[A-Z0-9]{1,6}$");

    private final WatchedFile file;
    private final List<CourseCode> defaultCodes;
    private volatile Courses current;

    public CourseCatalog(AppProperties properties,
                         @Value("${app.courses-file:./config/courses.yml}") Path file) {
        this.defaultCodes = properties.courseCodes() == null ? List.of() : properties.courseCodes();
        this.current = Courses.of(properties.courses(), defaultCodes);
        this.file = new WatchedFile(file);
    }

    public List<String> courses() {
        return current.list();
    }

    /** Returns the configured spelling of {@code value}, if it is an offered course. */
    public Optional<String> find(String value) {
        return value == null ? Optional.empty() : Optional.ofNullable(current.byKey().get(key(value)));
    }

    /** Returns the application-number code of {@code value}, if it is an offered course. */
    public Optional<String> codeOf(String value) {
        return value == null ? Optional.empty() : Optional.ofNullable(current.codes().get(key(value)));
    }

    /** Applies settled changes to the courses file. */
    @Scheduled(fixedDelayString = "${app.courses-reload-interval:PT2S}",
            initialDelayString = "${app.courses-reload-interval:PT2S}")
    public void reloadIfChanged() {
        switch (file.poll()) {
            case NONE -> { }
            case REMOVED -> log.warn("{} was removed; keeping the current {} courses. "
                    + "Restart to use the built-in default list.", file.path(), current.list().size());
            case MODIFIED -> {
                try {
                    Courses next = Courses.of(file.bind("app.courses", Bindable.listOf(String.class))
                                    .orElseThrow(() -> new IllegalStateException("no app.courses list found")),
                            file.bind("app.course-codes", Bindable.listOf(CourseCode.class)).orElse(defaultCodes));
                    if (!next.equals(current)) {
                        current = next;
                        log.info("Reloaded {} courses from {}: {}", next.list().size(), file.path(), next.list());
                    }
                } catch (RuntimeException | IOException e) {
                    log.error("Ignoring invalid {}: {}. Still offering the previous {} courses.",
                            file.path(), e.getMessage(), current.list().size());
                }
            }
        }
    }

    private static String key(String value) {
        return InputNormalizer.collapseSpaces(value).toLowerCase(Locale.ROOT);
    }

    private static String derivedCode(String course) {
        return Normalizer.normalize(course, Normalizer.Form.NFD).toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    private record Courses(List<String> list, Map<String, String> byKey, Map<String, String> codes) {

        static Courses of(List<String> configured, List<CourseCode> overrides) {
            Map<String, String> map = new LinkedHashMap<>();
            for (String raw : configured) {
                String course = InputNormalizer.collapseSpaces(raw);
                if (course == null || course.isEmpty()) {
                    continue;
                }
                if (course.length() < 2 || course.length() > 100 || !COURSE.matcher(course).matches()) {
                    throw new IllegalStateException("Invalid course in app.courses: '" + course
                            + "'. Use 2-100 letters, digits, spaces and . & ( ) + # / , ' -");
                }
                map.putIfAbsent(key(course), course);
            }
            if (map.isEmpty()) {
                throw new IllegalStateException("app.courses must list at least one course");
            }

            Map<String, String> overrideByKey = new HashMap<>();
            for (CourseCode override : overrides) {
                if (override == null || override.course() == null || override.code() == null) {
                    throw new IllegalStateException("Each app.course-codes entry needs a course and a code");
                }
                overrideByKey.put(key(override.course()), override.code().strip().toUpperCase(Locale.ROOT));
            }
            Map<String, String> codes = new LinkedHashMap<>();
            Map<String, String> courseByCode = new HashMap<>();
            map.forEach((key, course) -> {
                String code = overrideByKey.getOrDefault(key, derivedCode(course));
                if (!CODE.matcher(code).matches()) {
                    throw new IllegalStateException("Course '" + course + "' needs a code of 1-6 letters or digits "
                            + "for application numbers (got '" + code + "'). Set one under app.course-codes");
                }
                String other = courseByCode.putIfAbsent(code, course);
                if (other != null) {
                    throw new IllegalStateException("Courses '" + other + "' and '" + course + "' both have code "
                            + code + ". Set different codes under app.course-codes");
                }
                codes.put(key, code);
            });
            return new Courses(List.copyOf(map.values()), Map.copyOf(map), Map.copyOf(codes));
        }
    }
}
