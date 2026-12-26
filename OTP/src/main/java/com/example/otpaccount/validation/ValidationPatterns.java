package com.example.otpaccount.validation;

public final class ValidationPatterns {

    public static final String UUID =
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$";
    public static final String NAME = "^\\p{L}[\\p{L} .'-]*$";
    public static final String COURSE = "^[\\p{L}\\p{N}][\\p{L}\\p{N} .&()+#/,'-]*$";
    public static final String EMAIL = "^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$";
    /**
     * "+" followed by an ITU E.164 country code and a 10-digit phone number, e.g. +919876543210.
     * Country codes are prefix-free, so the split between code and number is unambiguous.
     */
    public static final String MOBILE = "^\\+(?:1|7"
            + "|2[07]|3[0-4679]|4[013-9]|5[1-8]|6[0-6]|8[1246]|9[0-58]"
            + "|2[1-689]\\d|3[578]\\d|42\\d|5[09]\\d|6[7-9]\\d|8[0357-9]\\d|9[679]\\d)"
            + "\\d{10}$";

    private ValidationPatterns() {
    }
}