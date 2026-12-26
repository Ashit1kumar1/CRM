package com.example.otpaccount.service;

import com.example.otpaccount.config.AppProperties;
import com.example.otpaccount.domain.OtpPurpose;
import com.example.otpaccount.domain.OtpToken;
import com.example.otpaccount.exception.ApiException;
import com.example.otpaccount.repository.OtpTokenRepository;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OtpService {

    public enum VerificationResult {
        VALID,
        INVALID,
        EXPIRED
    }

    public record IssuedOtp(String otp, Instant expiresAt) {
    }

    private final SecureRandom random = new SecureRandom();
    private final OtpTokenRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final AppProperties.Otp settings;
    private final Clock clock;

    public OtpService(OtpTokenRepository repository, PasswordEncoder passwordEncoder, AppProperties properties,
                      Clock clock) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.settings = properties.otp();
        this.clock = clock;
    }

    public Duration validity() {
        return settings.validity();
    }

    /**
     * Generates a new OTP for the given purpose/key, replacing any previous one. The plain OTP is returned
     * only so it can be delivered; just its hash is persisted.
     */
    @Transactional
    public IssuedOtp issue(OtpPurpose purpose, String referenceKey) {
        Instant now = clock.instant();
        Optional<OtpToken> latest = repository.findFirstByPurposeAndReferenceKeyOrderByCreatedAtDesc(purpose,
                referenceKey);
        if (latest.isPresent() && !latest.get().isConsumed()
                && now.isBefore(latest.get().getCreatedAt().plus(settings.resendCooldown()))) {
            throw ApiException.tooManyRequests("An OTP was sent recently. Please wait "
                    + settings.resendCooldown().toSeconds() + " seconds before requesting another.");
        }
        repository.deleteAllFor(purpose, referenceKey);

        String otp = generate();
        Instant expiresAt = now.plus(settings.validity());
        repository.save(new OtpToken(purpose, referenceKey, passwordEncoder.encode(otp), now, expiresAt));
        return new IssuedOtp(otp, expiresAt);
    }

    /**
     * Runs in its own transaction so failed-attempt counters are persisted even when the caller fails
     * afterwards. Callers must not hold a transaction of their own: that would need two pooled connections
     * per request and deadlocks the pool under load.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public VerificationResult verify(OtpPurpose purpose, String referenceKey, String otp) {
        Optional<OtpToken> found = repository.findFirstByPurposeAndReferenceKeyOrderByCreatedAtDesc(purpose,
                referenceKey);
        if (found.isEmpty()) {
            return VerificationResult.EXPIRED;
        }
        OtpToken token = found.get();
        if (!token.isUsable(clock.instant(), settings.maxAttempts())) {
            return VerificationResult.EXPIRED;
        }
        if (otp == null || !passwordEncoder.matches(otp, token.getOtpHash())) {
            token.registerFailedAttempt();
            repository.saveAndFlush(token);
            return VerificationResult.INVALID;
        }
        token.consume();
        repository.saveAndFlush(token);
        return VerificationResult.VALID;
    }

    private String generate() {
        int length = settings.length();
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(random.nextInt(10));
        }
        return sb.toString();
    }
}
