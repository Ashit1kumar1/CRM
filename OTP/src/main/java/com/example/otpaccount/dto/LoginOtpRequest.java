package com.example.otpaccount.dto;

import com.example.otpaccount.validation.InputNormalizer;
import com.example.otpaccount.validation.ValidAccountNumber;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record LoginOtpRequest(
        @Schema(description = "Account number (login user name)", example = "486248569309")
        @NotBlank(message = "Account number is required")
        @ValidAccountNumber
        String accountNumber) {

    public LoginOtpRequest {
        accountNumber = InputNormalizer.trim(accountNumber);
    }
}