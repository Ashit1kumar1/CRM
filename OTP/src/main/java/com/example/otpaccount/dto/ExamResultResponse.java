package com.example.otpaccount.dto;

import com.example.otpaccount.domain.ExamResult;
import java.math.BigDecimal;
import java.time.Instant;

/** A proctored exam result as shown to the student. */
public record ExamResultResponse(
        String examId,
        String examName,
        BigDecimal score,
        BigDecimal maxScore,
        String result,
        String proctoringStatus,
        Integer violations,
        Instant attemptedAt) {

    public static ExamResultResponse from(ExamResult result) {
        return new ExamResultResponse(result.getExamId(), result.getExamName(), result.getScore(),
                result.getMaxScore(), result.getResult(), result.getProctoringStatus(), result.getViolations(),
                result.getAttemptedAt());
    }
}
