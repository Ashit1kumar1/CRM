package com.example.otpaccount.dto;

import com.example.otpaccount.validation.InputNormalizer;
import com.example.otpaccount.validation.ValidOtp;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

public record VerifyOtpRequest(
        @Schema(description = "OTP received on mobile/email", example = "123456")
        @NotBlank(message = "OTP is required")
        @ValidOtp
        String otp) {

    public VerifyOtpRequest {
        otp = InputNormalizer.trim(otp);
    }
}