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

/** Course must be one of {@code app.courses} (case-insensitive). Null/empty values are left to {@code @NotBlank}. */
@Documented
@Constraint(validatedBy = OfferedCourseValidator.class)
@Target({FIELD, METHOD, PARAMETER})
@Retention(RUNTIME)
public @interface OfferedCourse {

    String message() default "Course must be one of the offered courses";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
