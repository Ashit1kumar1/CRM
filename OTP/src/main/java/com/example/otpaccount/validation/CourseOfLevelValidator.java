package com.example.otpaccount.validation;

import com.example.otpaccount.dto.RegistrationRequest;
import com.example.otpaccount.service.CourseCatalog;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.util.Optional;

public class CourseOfLevelValidator implements ConstraintValidator<CourseOfLevel, RegistrationRequest> {

    private final CourseCatalog catalog;

    public CourseOfLevelValidator(CourseCatalog catalog) {
        this.catalog = catalog;
    }

    @Override
    public boolean isValid(RegistrationRequest request, ConstraintValidatorContext context) {
        if (request == null || request.courseLevel() == null || request.courseLevel().isBlank()) {
            return true;
        }
        Optional<String> level = catalog.findLevel(request.courseLevel());
        if (level.isEmpty()) {
            return fail(context, "courseLevel", "Course level must be one of: " + String.join(", ", catalog.levels()));
        }
        Optional<String> courseLevel = catalog.levelOf(request.course());
        if (courseLevel.isPresent() && !courseLevel.get().equals(level.get())) {
            return fail(context, "course", catalog.find(request.course()).orElse(request.course()) + " is not a "
                    + level.get() + " course. Choose one of: " + String.join(", ", catalog.courses(level.get())));
        }
        return true;
    }

    private static boolean fail(ConstraintValidatorContext context, String field, String message) {
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate(message).addPropertyNode(field).addConstraintViolation();
        return false;
    }
}
