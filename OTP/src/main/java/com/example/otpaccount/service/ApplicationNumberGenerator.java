package com.example.otpaccount.service;

import com.example.otpaccount.config.AppProperties;
import com.example.otpaccount.domain.ApplicationSequence;
import com.example.otpaccount.repository.ApplicationSequenceRepository;
import java.time.Clock;
import java.time.LocalDate;
import org.springframework.stereotype.Component;

/**
 * Builds application numbers: state code + city code + course level code + course code + academic year +
 * 6-digit sequence, e.g. MHPUUGBBA2027000001. The sequence starts at 000001 for every
 * state/city/level/course/year combination.
 */
@Component
public class ApplicationNumberGenerator {

    private static final long MAX_SEQUENCE = 999_999;

    private final ApplicationSequenceRepository sequenceRepository;
    private final AppProperties.ApplicationNumber config;
    private final Clock clock;

    public ApplicationNumberGenerator(ApplicationSequenceRepository sequenceRepository, AppProperties properties,
                                      Clock clock) {
        this.sequenceRepository = sequenceRepository;
        this.config = properties.applicationNumber();
        this.clock = clock;
        if (config.nextSessionFromMonth() < 1 || config.nextSessionFromMonth() > 12) {
            throw new IllegalStateException("app.application-number.next-session-from-month must be 1-12");
        }
        if (config.academicYear() != null && (config.academicYear() < 2000 || config.academicYear() > 9999)) {
            throw new IllegalStateException("app.application-number.academic-year must be a 4-digit year");
        }
    }

    /**
     * Takes the next number for the prefix. Must run in the transaction that saves the customer: the sequence row
     * stays locked until it commits, and a rolled-back registration does not use up a number.
     */
    public String next(String stateCode, String cityCode, String levelCode, String courseCode) {
        String prefix = stateCode + cityCode + levelCode + courseCode + academicYear();
        ApplicationSequence sequence = sequenceRepository.findForUpdate(prefix)
                .orElseGet(() -> sequenceRepository.saveAndFlush(ApplicationSequence.start(prefix)));
        long number = sequence.next();
        if (number > MAX_SEQUENCE) {
            throw new IllegalStateException("All " + MAX_SEQUENCE + " application numbers for " + prefix
                    + " are used");
        }
        return prefix + String.format("%06d", number);
    }

    /** The configured year, otherwise this year, or next year from {@code next-session-from-month} onwards. */
    public int academicYear() {
        if (config.academicYear() != null) {
            return config.academicYear();
        }
        LocalDate today = LocalDate.now(clock.withZone(config.timeZone()));
        return today.getMonthValue() >= config.nextSessionFromMonth() ? today.getYear() + 1 : today.getYear();
    }
}
