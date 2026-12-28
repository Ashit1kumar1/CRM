package com.example.otpaccount.web;

import com.example.otpaccount.dto.CustomerResponse;
import com.example.otpaccount.dto.RegistrationRequest;
import com.example.otpaccount.dto.RegistrationResponse;
import com.example.otpaccount.dto.VerifyOtpRequest;
import com.example.otpaccount.service.RegistrationService;
import com.example.otpaccount.validation.ValidationPatterns;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/registrations")
@Tag(name = "Registration", description = "Register a customer and verify the OTP sent to mobile and email")
public class RegistrationController {

    private final RegistrationService registrationService;

    public RegistrationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Start registration",
            description = "Accepts name, email, course and mobile number and sends one OTP to both the mobile number "
                    + "and the email. Nothing is saved as a customer until the OTP is verified.")
    @ApiResponse(responseCode = "202", description = "OTP sent; use the returned registrationId to verify")
    @ApiResponse(responseCode = "400", description = "Validation failed")
    @ApiResponse(responseCode = "409", description = "Email or mobile number already registered")
    public RegistrationResponse register(@Valid @RequestBody RegistrationRequest request) {
        return registrationService.initiate(request);
    }

    @PostMapping("/{registrationId}/resend-otp")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Resend registration OTP", description = "Issues a new OTP (subject to a cooldown).")
    @ApiResponse(responseCode = "202", description = "New OTP sent")
    @ApiResponse(responseCode = "400", description = "Invalid registrationId")
    @ApiResponse(responseCode = "404", description = "Registration not found")
    @ApiResponse(responseCode = "410", description = "Registration expired")
    @ApiResponse(responseCode = "429", description = "Requested again too soon")
    public RegistrationResponse resendOtp(
            @Parameter(description = "registrationId returned by POST /api/registrations. The UI keeps it in memory; the user only types the OTP.") @PathVariable @Pattern(regexp = ValidationPatterns.UUID, message = "registrationId must be a valid UUID") String registrationId) {
        return registrationService.resendOtp(registrationId);
    }

    @PostMapping("/{registrationId}/verify")
    @Operation(summary = "Verify registration OTP",
            description = "On a valid OTP the customer is saved with a unique application number "
                    + "(state + city + course level + course + academic year + sequence, e.g. MHPUUGBBA2027000001). "
                    + "The application number (field accountNumber) is the login user name.")
    @ApiResponse(responseCode = "200", description = "Customer saved; response contains the application number")
    @ApiResponse(responseCode = "400", description = "Validation failed, or invalid / expired OTP")
    @ApiResponse(responseCode = "404", description = "Registration not found")
    @ApiResponse(responseCode = "410", description = "Registration expired")
    public CustomerResponse verify(
            @Parameter(description = "registrationId returned by POST /api/registrations. The UI keeps it in memory; the user only types the OTP.") @PathVariable @Pattern(regexp = ValidationPatterns.UUID, message = "registrationId must be a valid UUID") String registrationId,
            @Valid @RequestBody VerifyOtpRequest request) {
        return registrationService.verify(registrationId, request.otp());
    }
}
