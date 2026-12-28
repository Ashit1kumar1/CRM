package com.example.otpaccount.service;

import com.example.otpaccount.config.AppProperties;
import com.example.otpaccount.config.AppProperties.CourseCode;
import com.example.otpaccount.config.AppProperties.CourseLevel;
import com.example.otpaccount.validation.InputNormalizer;
import com.example.otpaccount.validation.ValidationPatterns;
import java.io.IOException;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.ArrayList;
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
 * The courses a customer can register for, grouped by course level (UG, PG, Diploma, ...) and configured with
 * {@code app.course-levels} (default in application.yml, overridden by ./config/courses.yml).
 * A course belongs to exactly one level. Matching of courses and levels is case-insensitive and
 * whitespace-insensitive; the configured spelling is what gets stored.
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
    private static final Pattern NAME = Pattern.compile(ValidationPatterns.COURSE);
    private static final Pattern CODE = Pattern.compile("^[A-Z0-9]{1,6}$");
    private static final Pattern LEVEL_CODE = Pattern.compile("^[A-Z0-9]{1,3}$");

    private final WatchedFile file;
    private final List<CourseCode> defaultCodes;
    private volatile Courses current;

    public CourseCatalog(AppProperties properties,
                         @Value("${app.courses-file:./config/courses.yml}") Path file) {
        this.defaultCodes = properties.courseCodes() == null ? List.of() : properties.courseCodes();
        this.current = Courses.of(properties.courseLevels(), defaultCodes);
        this.file = new WatchedFile(file);
    }

    /** All offered courses, level by level. */
    public List<String> courses() {
        return current.list();
    }

    /** The configured levels, in order. */
    public List<String> levels() {
        return current.levels().stream().map(Level::name).toList();
    }

    /** Courses of {@code level} (case-insensitive); empty for an unknown level. */
    public List<String> courses(String level) {
        if (level == null) {
            return List.of();
        }
        return levelNamed(level).map(Level::courses).orElse(List.of());
    }

    /** Returns the configured spelling of {@code value}, if it is an offered course. */
    public Optional<String> find(String value) {
        return value == null ? Optional.empty() : Optional.ofNullable(current.byKey().get(key(value)));
    }

    /** Returns the application-number code of {@code value}, if it is an offered course. */
    public Optional<String> codeOf(String value) {
        return value == null ? Optional.empty() : Optional.ofNullable(current.codes().get(key(value)));
    }

    /** Returns the configured spelling of {@code value}, if it is a course level. */
    public Optional<String> findLevel(String value) {
        return value == null ? Optional.empty() : levelNamed(value).map(Level::name);
    }

    /** Returns the application-number code (UG, PG, DIP) of the level {@code value}, if it is a course level. */
    public Optional<String> levelCodeOf(String value) {
        return value == null ? Optional.empty() : levelNamed(value).map(Level::code);
    }

    private Optional<Level> levelNamed(String value) {
        String key = key(value);
        return current.levels().stream().filter(l -> key(l.name()).equals(key)).findFirst();
    }

    /** Returns the level of {@code value}, if it is an offered course. */
    public Optional<String> levelOf(String value) {
        return value == null ? Optional.empty() : Optional.ofNullable(current.levelByKey().get(key(value)));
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
                    Courses next = Courses.of(file.bind("app.course-levels", Bindable.listOf(CourseLevel.class))
                                    .orElseThrow(() -> new IllegalStateException("no app.course-levels list found")),
                            file.bind("app.course-codes", Bindable.listOf(CourseCode.class)).orElse(defaultCodes));
                    if (!next.equals(current)) {
                        current = next;
                        log.info("Reloaded {} courses from {}: {}", next.list().size(), file.path(), next.levels());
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

    /** Validates a level or course name; returns it with collapsed spaces. */
    private static String name(String raw, String what, int max) {
        String value = raw == null ? "" : InputNormalizer.collapseSpaces(raw);
        if (value.length() < 2 || value.length() > max || !NAME.matcher(value).matches()) {
            throw new IllegalStateException("Invalid " + what + " in app.course-levels: '" + value + "'. Use 2-"
                    + max + " letters, digits, spaces and . & ( ) + # / , ' -");
        }
        return value;
    }

    public record Level(String name, String code, List<String> courses) {
    }

    private record Courses(List<Level> levels, List<String> list, Map<String, String> byKey,
                           Map<String, String> levelByKey, Map<String, String> codes) {

        static Courses of(List<CourseLevel> configured, List<CourseCode> overrides) {
            List<Level> levels = new ArrayList<>();
            Map<String, String> byKey = new LinkedHashMap<>();
            Map<String, String> levelByKey = new HashMap<>();
            Map<String, String> levelNames = new HashMap<>();
            for (CourseLevel entry : configured == null ? List.<CourseLevel>of() : configured) {
                if (entry == null) {
                    continue;
                }
                String level = name(entry.level(), "course level", 30);
                if (levelNames.putIfAbsent(key(level), level) != null) {
                    throw new IllegalStateException("Course level '" + level + "' is listed twice");
                }
                List<String> courses = new ArrayList<>();
                for (String raw : entry.courses() == null ? List.<String>of() : entry.courses()) {
                    if (raw == null || raw.isBlank()) {
                        continue;
                    }
                    String course = name(raw, "course", 100);
                    String other = levelByKey.putIfAbsent(key(course), level);
                    if (other == null) {
                        byKey.put(key(course), course);
                        courses.add(course);
                    } else if (!other.equals(level)) {
                        throw new IllegalStateException("Course '" + course + "' is listed under both " + other
                                + " and " + level + "; a course can belong to one level only");
                    }
                }
                if (courses.isEmpty()) {
                    throw new IllegalStateException("Course level '" + level + "' must list at least one course");
                }
                String code = entry.code() == null || entry.code().isBlank()
                        ? derivedCode(level).substring(0, Math.min(3, derivedCode(level).length()))
                        : entry.code().strip().toUpperCase(Locale.ROOT);
                if (!LEVEL_CODE.matcher(code).matches()) {
                    throw new IllegalStateException("Course level '" + level + "' needs a code of 1-3 letters or "
                            + "digits (got '" + code + "')");
                }
                for (Level other : levels) {
                    if (other.code().equals(code)) {
                        throw new IllegalStateException("Course levels '" + other.name() + "' and '" + level
                                + "' both have code " + code + ". Set a different code");
                    }
                }
                levels.add(new Level(level, code, List.copyOf(courses)));
            }
            if (levels.isEmpty()) {
                throw new IllegalStateException("app.course-levels must list at least one level with courses");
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
            byKey.forEach((key, course) -> {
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
            return new Courses(List.copyOf(levels), List.copyOf(byKey.values()), Map.copyOf(byKey),
                    Map.copyOf(levelByKey), Map.copyOf(codes));
        }
    }
}
