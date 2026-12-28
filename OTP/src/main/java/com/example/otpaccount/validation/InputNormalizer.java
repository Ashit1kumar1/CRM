package com.example.otpaccount.validation;

/**
 * Normalizes raw request values before Bean Validation runs (called from DTO record constructors).
 */
public final class InputNormalizer {

    private InputNormalizer() {
    }

    public static String trim(String value) {
        return value == null ? null : value.strip();
    }

    /** Trims and collapses repeated internal whitespace to a single space. */
    public static String collapseSpaces(String value) {
        return value == null ? null : value.strip().replaceAll("\\s+", " ");
    }

    /** Removes common phone-number separators so "+91 98765-43210" becomes "+919876543210". */
    public static String phone(String value) {
        return value == null ? null : value.replaceAll("[\\s().-]", "");
    }

    /** Trims and upper-cases, so "mhpuugbba2027000001" logs in as MHPUUGBBA2027000001. */
    public static String applicationNumber(String value) {
        return value == null ? null : value.strip().toUpperCase(java.util.Locale.ROOT);
    }
}