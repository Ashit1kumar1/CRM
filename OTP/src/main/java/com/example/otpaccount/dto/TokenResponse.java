package com.example.otpaccount.dto;

public record TokenResponse(String accessToken, String tokenType, long expiresInSeconds, String accountNumber) {
}
