package com.example.otpaccount.validation;

import com.example.otpaccount.service.CourseCatalog;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

public class OfferedCourseValidator implements ConstraintValidator<OfferedCourse, String> {

    private final CourseCatalog catalog;

    public OfferedCourseValidator(CourseCatalog catalog) {
        this.catalog = catalog;
    }

    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null || value.isBlank() || catalog.find(value).isPresent()) {
            return true;
        }
        context.disableDefaultConstraintViolation();
        context.buildConstraintViolationWithTemplate("Course must be one of: " + String.join(", ", catalog.courses()))
                .addConstraintViolation();
        return false;
    }
}
