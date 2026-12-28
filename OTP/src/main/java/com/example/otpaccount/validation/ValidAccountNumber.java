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
 * Application number (login id): 8-20 upper-case letters and digits. Covers new numbers such as
 * MHPUUGBBA2027000001 and the 12-digit numbers of older accounts. Null/empty values are left to {@code @NotBlank}.
 */
@Documented
@Constraint(validatedBy = AccountNumberValidator.class)
@Target({FIELD, METHOD, PARAMETER})
@Retention(RUNTIME)
public @interface ValidAccountNumber {

    String message() default "Application number is not valid";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}