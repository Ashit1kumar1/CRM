package com.example.otpaccount.dto;

import com.example.otpaccount.validation.InputNormalizer;
import com.example.otpaccount.validation.ValidAccountNumber;
import com.example.otpaccount.validation.ValidOtp;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * Login credentials: the account number is the username and the OTP is the password.
 */
public record LoginRequest(
        @Schema(description = "Account number (login user name)", example = "486248569309")
        @NotBlank(message = "Account number is required")
        @ValidAccountNumber
        String accountNumber,

        @Schema(description = "Login OTP (password) received on mobile/email", example = "123456")
        @NotBlank(message = "OTP is required")
        @ValidOtp
        String otp) {

    public LoginRequest {
        accountNumber = InputNormalizer.trim(accountNumber);
        otp = InputNormalizer.trim(otp);
    }
}