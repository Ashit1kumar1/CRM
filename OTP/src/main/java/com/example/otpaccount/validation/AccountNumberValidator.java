package com.example.otpaccount.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.regex.Pattern;

public class AccountNumberValidator implements ConstraintValidator<ValidAccountNumber, String> {

    /** Application numbers such as MHPUUGBBA2027000001, and the 12-digit numbers of older accounts. */
    private static final Pattern FORMAT = Pattern.compile("^[A-Z0-9]{8,32}$");

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isEmpty()) {
            return true;
        }
        if (FORMAT.matcher(value).matches()) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(
                        "Application number must be 8 to 32 letters and digits, e.g. MHPUUGBBA2027000001")
                .addConstraintViolation();
        return false;
    }
}
