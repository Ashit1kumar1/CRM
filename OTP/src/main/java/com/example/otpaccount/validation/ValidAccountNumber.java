package com.example.otpaccount.validation;

import static java.lang.annotation.ElementType.FIELD;
import static java.lang.annotation.ElementType.METHOD;
import static java.lang.annotation.ElementType.PARAMETER;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/**
 * Account number must have exactly {@code app.account.number-length} digits and must not start with 0.
 * Null/empty values are left to {@code @NotBlank}.
 */
@Documented
@Constraint(validatedBy = AccountNumberValidator.class)
@Target({FIELD, METHOD, PARAMETER})
@Retention(RUNTIME)
public @interface ValidAccountNumber {

    String message() default "Account number is not valid";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}