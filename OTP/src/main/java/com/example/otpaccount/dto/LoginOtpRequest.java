package com.example.otpaccount.dto;

import com.example.otpaccount.validation.InputNormalizer;
import com.example.otpaccount.validation.ValidAccountNumber;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record LoginOtpRequest(
        @Schema(description = "Application number (login user name); case-insensitive", example = "MHPUUGBBA2027000001")
        @NotBlank(message = "Application number is required")
        @ValidAccountNumber
        String accountNumber) {

    public LoginOtpRequest {
        accountNumber = InputNormalizer.applicationNumber(accountNumber);
    }
}