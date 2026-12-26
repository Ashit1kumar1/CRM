package com.example.otpaccount.validation;

import com.example.otpaccount.config.AppProperties;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class OtpValidator implements ConstraintValidator<ValidOtp, String> {

    private final int length;

    public OtpValidator(AppProperties properties) {
        this.length = properties.otp().length();
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isEmpty()) {
            return true;
        }
        if (value.length() == length && value.chars().allMatch(c -> c >= '0' && c <= '9')) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate("OTP must be exactly " + length + " digits")
                .addConstraintViolation();
        return false;
    }
}