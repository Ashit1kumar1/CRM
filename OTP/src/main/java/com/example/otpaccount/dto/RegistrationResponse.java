package com.example.otpaccount.dto;

import java.time.Instant;

public record RegistrationResponse(String registrationId, String message, Instant otpExpiresAt) {
}
