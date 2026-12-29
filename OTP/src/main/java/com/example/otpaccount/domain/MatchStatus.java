package com.example.otpaccount.domain;

/** How an exam result from CodeTantra was linked to a registered student (by email and mobile number). */
public enum MatchStatus {
    /** Email and mobile number (whichever CodeTantra sent) belong to the same registered student. */
    MATCHED,
    /** No registered student has that email or mobile number. */
    NOT_FOUND,
    /** Email and mobile number belong to different students, or only one of them is registered: needs review. */
    MISMATCH
}
