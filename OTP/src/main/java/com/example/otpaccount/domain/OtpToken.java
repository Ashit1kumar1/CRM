package com.example.otpaccount.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

/**
 * A one-time password. Only a BCrypt hash of the OTP is stored, never the plain value.
 * {@code referenceKey} is the pending registration id (REGISTRATION) or the account number (LOGIN).
 */
@Entity
@Table(name = "otp_tokens", indexes = @Index(name = "idx_otp_purpose_ref", columnList = "purpose, reference_key"))
public class OtpToken {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OtpPurpose purpose;

    @Column(name = "reference_key", nullable = false, length = 64)
    private String referenceKey;

    @Column(name = "otp_hash", nullable = false, length = 100)
    private String otpHash;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(nullable = false)
    private int attempts;

    @Column(nullable = false)
    private boolean consumed;

    @Version
    private long version;

    protected OtpToken() {
    }

    public OtpToken(OtpPurpose purpose, String referenceKey, String otpHash, Instant createdAt, Instant expiresAt) {
        this.purpose = purpose;
        this.referenceKey = referenceKey;
        this.otpHash = otpHash;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public boolean isUsable(Instant now, int maxAttempts) {
        return !consumed && attempts < maxAttempts && now.isBefore(expiresAt);
    }

    public void registerFailedAttempt() {
        attempts++;
    }

    public void consume() {
        consumed = true;
    }

    public Long getId() {
        return id;
    }

    public OtpPurpose getPurpose() {
        return purpose;
    }

    public String getReferenceKey() {
        return referenceKey;
    }

    public String getOtpHash() {
        return otpHash;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }

    public int getAttempts() {
        return attempts;
    }

    public boolean isConsumed() {
        return consumed;
    }
}
