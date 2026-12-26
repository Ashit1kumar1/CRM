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

/** OTP must contain exactly {@code app.otp.length} digits. Null/empty values are left to {@code @NotBlank}. */
@Documented
@Constraint(validatedBy = OtpValidator.class)
@Target({FIELD, METHOD, PARAMETER})
@Retention(RUNTIME)
public @interface ValidOtp {

    String message() default "OTP must contain only digits";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}