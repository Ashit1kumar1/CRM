package com.example.otpaccount.dto;

import com.example.otpaccount.validation.InputNormalizer;
import com.example.otpaccount.validation.ValidAccountNumber;
import com.example.otpaccount.validation.ValidOtp;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * Login credentials: the application number is the username and the OTP is the password.
 */
public record LoginRequest(
        @Schema(description = "Application number (login user name); case-insensitive", example = "MHPUUGBBA2027000001")
        @NotBlank(message = "Application number is required")
        @ValidAccountNumber
        String accountNumber,

        @Schema(description = "Login OTP (password) received on mobile/email", example = "123456")
        @NotBlank(message = "OTP is required")
        @ValidOtp
        String otp) {

    public LoginRequest {
        accountNumber = InputNormalizer.applicationNumber(accountNumber);
        otp = InputNormalizer.trim(otp);
    }
}