package com.example.otpaccount.validation;

import com.example.otpaccount.config.AppProperties;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class AccountNumberValidator implements ConstraintValidator<ValidAccountNumber, String> {

    private final int length;

    public AccountNumberValidator(AppProperties properties) {
        this.length = properties.account().numberLength();
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isEmpty()) {
            return true;
        }
        if (value.length() == length && value.charAt(0) != '0'
                && value.chars().allMatch(c -> c >= '0' && c <= '9')) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(
                        "Account number must be exactly " + length + " digits and must not start with 0")
                .addConstraintViolation();
        return false;
    }
}