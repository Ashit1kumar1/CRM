package com.example.otpaccount.validation;

import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/**
 * The courseLevel must be a configured course level and the course must belong to it. Errors are reported on the
 * {@code courseLevel} or {@code course} field; blank values are left to {@code @NotBlank} and unknown courses to
 * {@code @OfferedCourse}.
 */
@Documented
@Constraint(validatedBy = CourseOfLevelValidator.class)
@Target(TYPE)
@Retention(RUNTIME)
public @interface CourseOfLevel {

    String message() default "Course does not belong to the selected course level";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
