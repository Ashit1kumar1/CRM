package com.example.otpaccount.service;

import com.example.otpaccount.config.AppProperties;
import com.example.otpaccount.validation.InputNormalizer;
import com.example.otpaccount.validation.ValidationPatterns;
import java.io.IOException;
import java.nio.file.Path;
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
 * ./config/courses.yml is watched while the app runs: a valid edit is applied within a few seconds, an invalid
 * edit is logged and ignored (the last good list stays in use).
 */
@Component
public class CourseCatalog {

    private static final Logger log = LogManager.getLogger(CourseCatalog.class);
    private static final Pattern COURSE = Pattern.compile(ValidationPatterns.COURSE);

    private final WatchedFile file;
    private volatile Courses current;

    public CourseCatalog(AppProperties properties,
                         @Value("${app.courses-file:./config/courses.yml}") Path file) {
        this.current = Courses.of(properties.courses());
        this.file = new WatchedFile(file);
    }

    public List<String> courses() {
        return current.list();
    }

    /** Returns the configured spelling of {@code value}, if it is an offered course. */
    public Optional<String> find(String value) {
        return value == null ? Optional.empty() : Optional.ofNullable(current.byKey().get(key(value)));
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
                            .orElseThrow(() -> new IllegalStateException("no app.courses list found")));
                    if (!next.list().equals(current.list())) {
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

    private record Courses(List<String> list, Map<String, String> byKey) {

        static Courses of(List<String> configured) {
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
            return new Courses(List.copyOf(map.values()), Map.copyOf(map));
        }
    }
}