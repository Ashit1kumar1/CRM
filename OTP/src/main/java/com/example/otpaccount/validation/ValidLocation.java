package com.example.otpaccount.validation;

import static java.lang.annotation.ElementType.TYPE;
import static java.lang.annotation.RetentionPolicy.RUNTIME;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.Retention;
import java.lang.annotation.Target;

/**
 * The stateId and cityId must exist in the states and cities tables and the city must belong to the state.
 * Errors are reported on the {@code stateId} or {@code cityId} field; missing ids are left to {@code @NotNull}.
 */
@Documented
@Constraint(validatedBy = LocationValidator.class)
@Target(TYPE)
@Retention(RUNTIME)
public @interface ValidLocation {

    String message() default "State or city is not valid";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
