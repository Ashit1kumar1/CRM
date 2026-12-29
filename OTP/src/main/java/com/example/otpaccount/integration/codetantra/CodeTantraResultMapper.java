package com.example.otpaccount.integration.codetantra;

import com.example.otpaccount.config.CodeTantraProperties;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import tools.jackson.databind.JsonNode;

/** Reads results out of CodeTantra JSON using the JSON Pointers configured under {@code app.codetantra.mapping}. */
@Component
public class CodeTantraResultMapper {

    private static final Logger log = LogManager.getLogger(CodeTantraResultMapper.class);
    private static final int MAX_RAW_LENGTH = 20_000;
    private static final List<DateTimeFormatter> LOCAL_FORMATS = List.of(
            DateTimeFormatter.ISO_LOCAL_DATE_TIME,
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm[:ss][.SSS]"),
            DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm[:ss]"),
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm[:ss]"));

    private final CodeTantraProperties.Mapping mapping;
    private final String defaultCountryCode;
    private final ZoneId zone;

    public CodeTantraResultMapper(CodeTantraProperties properties) {
        this.mapping = properties.mapping();
        this.defaultCountryCode = properties.defaultCountryCode();
        this.zone = properties.timeZone();
    }

    /** The result items of one response page; an error if {@code mapping.items} does not point at an array. */
    public List<JsonNode> items(JsonNode response) {
        JsonNode items = StringUtils.hasText(mapping.items()) ? response.at(mapping.items()) : response;
        if (items.isMissingNode() || items.isNull()) {
            return List.of();
        }
        if (!items.isArray()) {
            throw new CodeTantraException("app.codetantra.mapping.items '" + mapping.items()
                    + "' does not point at a JSON array in the CodeTantra response");
        }
        return items.valueStream().toList();
    }

    /** Maps one result; empty (and logged) when it has neither an attempt id nor an exam id plus student. */
    public Optional<CodeTantraResult> map(JsonNode item) {
        String email = text(item, mapping.email());
        email = email == null ? null : email.toLowerCase(Locale.ROOT);
        String mobile = normalizeMobile(text(item, mapping.mobile()), defaultCountryCode);
        String examId = text(item, mapping.examId());
        String externalId = text(item, mapping.externalId());
        if (externalId == null && examId != null && (email != null || mobile != null)) {
            externalId = examId + ":" + (email != null ? email : mobile);
        }
        if (externalId == null) {
            log.warn("Skipping CodeTantra result without {} (or {} plus email/mobile)", mapping.externalId(),
                    mapping.examId());
            return Optional.empty();
        }
        String raw = item.toString();
        return Optional.of(new CodeTantraResult(
                truncate(externalId, 200),
                truncate(email, 254),
                mobile,
                truncate(examId, 100),
                truncate(text(item, mapping.examName()), 200),
                decimal(item, mapping.score()),
                decimal(item, mapping.maxScore()),
                truncate(text(item, mapping.result()), 50),
                truncate(text(item, mapping.proctoringStatus()), 50),
                integer(item, mapping.violations()),
                instant(item, mapping.attemptedAt()),
                raw.length() > MAX_RAW_LENGTH ? raw.substring(0, MAX_RAW_LENGTH) : raw));
    }

    /**
     * Normalizes to +&lt;digits&gt;: "+91 98765-43210", "919876543210", "09876543210" and "9876543210" all
     * become +919876543210 with the default country code +91.
     */
    static String normalizeMobile(String raw, String defaultCountryCode) {
        if (raw == null) {
            return null;
        }
        String digits = raw.replaceAll("\\D", "");
        if (digits.isEmpty()) {
            return null;
        }
        if (raw.trim().startsWith("+")) {
            return "+" + digits;
        }
        if (digits.startsWith("00")) {
            return "+" + digits.substring(2);
        }
        if (digits.length() == 11 && digits.startsWith("0")) {
            digits = digits.substring(1);
        }
        if (digits.length() == 10) {
            return "+" + defaultCountryCode.replaceAll("\\D", "") + digits;
        }
        return "+" + digits;
    }

    private static JsonNode value(JsonNode item, String pointer) {
        if (!StringUtils.hasText(pointer)) {
            return null;
        }
        JsonNode node = item.at(pointer);
        return node.isMissingNode() || node.isNull() || !node.isValueNode() ? null : node;
    }

    private static String text(JsonNode item, String pointer) {
        JsonNode node = value(item, pointer);
        if (node == null) {
            return null;
        }
        String text = node.asString().trim();
        return text.isEmpty() ? null : text;
    }

    private static BigDecimal decimal(JsonNode item, String pointer) {
        JsonNode node = value(item, pointer);
        if (node == null) {
            return null;
        }
        if (node.isNumber()) {
            return node.decimalValue();
        }
        try {
            String text = node.asString().trim();
            return text.isEmpty() ? null : new BigDecimal(text);
        } catch (NumberFormatException e) {
            log.warn("CodeTantra field {} is not a number: {}", pointer, node);
            return null;
        }
    }

    private static Integer integer(JsonNode item, String pointer) {
        BigDecimal value = decimal(item, pointer);
        return value == null ? null : value.intValue();
    }

    private Instant instant(JsonNode item, String pointer) {
        JsonNode node = value(item, pointer);
        if (node == null) {
            return null;
        }
        if (node.isIntegralNumber()) {
            long epoch = node.longValue();
            // Values below 1e11 are epoch seconds (until year 5138), larger ones epoch milliseconds.
            return epoch < 100_000_000_000L ? Instant.ofEpochSecond(epoch) : Instant.ofEpochMilli(epoch);
        }
        String text = node.asString().trim();
        try {
            return OffsetDateTime.parse(text).toInstant();
        } catch (DateTimeParseException ignored) {
            // no offset: try local formats in the configured zone
        }
        for (DateTimeFormatter format : LOCAL_FORMATS) {
            try {
                return LocalDateTime.parse(text, format).atZone(zone).toInstant();
            } catch (DateTimeParseException ignored) {
                // next format
            }
        }
        try {
            return LocalDate.parse(text).atStartOfDay(zone).toInstant();
        } catch (DateTimeParseException e) {
            log.warn("CodeTantra field {} is not a date-time: {}", pointer, text);
            return null;
        }
    }

    private static String truncate(String value, int max) {
        return value == null || value.length() <= max ? value : value.substring(0, max);
    }
}
