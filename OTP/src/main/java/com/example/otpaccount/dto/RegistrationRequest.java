package com.example.otpaccount.dto;

import com.example.otpaccount.validation.CourseOfLevel;
import com.example.otpaccount.validation.InputNormalizer;
import com.example.otpaccount.validation.OfferedCourse;
import com.example.otpaccount.validation.ValidLocation;
import com.example.otpaccount.validation.ValidationPatterns;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

@ValidLocation
@CourseOfLevel
public record RegistrationRequest(
        @Schema(description = "Full name: letters, spaces, dot, apostrophe or hyphen", example = "Ashit Kumar")
        @NotBlank(message = "Name is required")
        @Size(min = 2, max = 100, message = "Name must be between 2 and 100 characters")
        @Pattern(regexp = ValidationPatterns.NAME,
                message = "Name can contain only letters, spaces, dot (.), apostrophe (') and hyphen (-)")
        String name,

        @Schema(description = "Email address; the OTP is sent here", example = "ashit@example.com")
        @NotBlank(message = "Email is required")
        @Size(max = 254, message = "Email must be at most 254 characters")
        @Email(regexp = ValidationPatterns.EMAIL, message = "Email must be a valid email address")
        String email,

        @Schema(description = "A course level from GET /api/course-levels (case-insensitive)", example = "UG")
        @NotBlank(message = "Course level is required")
        String courseLevel,

        @Schema(description = "A course of the selected level from GET /api/courses?level={courseLevel} "
                + "(case-insensitive)", example = "BBA")
        @NotBlank(message = "Course is required")
        @OfferedCourse
        String course,

        @Schema(description = "Mobile number as +<country code><10-digit number>; spaces, hyphens, dots and "
                + "brackets are ignored. The OTP is sent here.", example = "+919876543210")
        @NotBlank(message = "Mobile number is required")
        @Pattern(regexp = ValidationPatterns.MOBILE,
                message = "Mobile number must be + followed by country code and 10-digit number (e.g. +919876543210)")
        String mobileNumber,

        @Schema(description = "A state id from GET /api/states", example = "4",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "State is required")
        Long stateId,

        @Schema(description = "A city id from GET /api/states/{stateId}/cities of the selected state", example = "61",
                requiredMode = Schema.RequiredMode.REQUIRED)
        @NotNull(message = "City is required")
        Long cityId) {

    public RegistrationRequest {
        name = InputNormalizer.collapseSpaces(name);
        email = InputNormalizer.trim(email);
        courseLevel = InputNormalizer.collapseSpaces(courseLevel);
        course = InputNormalizer.collapseSpaces(course);
        mobileNumber = InputNormalizer.phone(mobileNumber);
    }
}