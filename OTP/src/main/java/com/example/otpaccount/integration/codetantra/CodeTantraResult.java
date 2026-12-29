package com.example.otpaccount.integration.codetantra;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * One proctored exam result read from CodeTantra, after applying the configured field mapping.
 *
 * @param externalId   CodeTantra's id of the attempt (or exam id + student when the response has none)
 * @param email        lower-cased
 * @param mobileNumber normalized to +&lt;country code&gt;&lt;number&gt;, e.g. +919876543210
 */
public record CodeTantraResult(
        String externalId,
        String email,
        String mobileNumber,
        String examId,
        String examName,
        BigDecimal score,
        BigDecimal maxScore,
        String result,
        String proctoringStatus,
        Integer violations,
        Instant attemptedAt,
        String rawJson) {
}
