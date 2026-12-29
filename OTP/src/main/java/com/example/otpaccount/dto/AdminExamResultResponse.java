package com.example.otpaccount.dto;

import com.example.otpaccount.domain.ExamResult;
import com.example.otpaccount.domain.MatchStatus;
import java.math.BigDecimal;
import java.time.Instant;

/** An imported exam result with how it was matched to a student, for administrators. */
public record AdminExamResultResponse(
        Long id,
        String source,
        String externalId,
        MatchStatus matchStatus,
        String accountNumber,
        String studentName,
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
        Instant syncedAt) {

    public static AdminExamResultResponse from(ExamResult r) {
        return new AdminExamResultResponse(r.getId(), r.getSource(), r.getExternalId(), r.getMatchStatus(),
                r.getCustomer() == null ? null : r.getCustomer().getAccountNumber(),
                r.getCustomer() == null ? null : r.getCustomer().getName(),
                r.getEmail(), r.getMobileNumber(), r.getExamId(), r.getExamName(), r.getScore(), r.getMaxScore(),
                r.getResult(), r.getProctoringStatus(), r.getViolations(), r.getAttemptedAt(), r.getSyncedAt());
    }
}
