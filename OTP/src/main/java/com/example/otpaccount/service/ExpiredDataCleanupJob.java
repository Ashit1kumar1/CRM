package com.example.otpaccount.service;

import com.example.otpaccount.repository.OtpTokenRepository;
import com.example.otpaccount.repository.PendingRegistrationRepository;
import java.time.Clock;
import java.time.Instant;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class ExpiredDataCleanupJob {

    private static final Logger log = LogManager.getLogger(ExpiredDataCleanupJob.class);

    private final PendingRegistrationRepository pendingRepository;
    private final OtpTokenRepository otpTokenRepository;
    private final Clock clock;

    public ExpiredDataCleanupJob(PendingRegistrationRepository pendingRepository, OtpTokenRepository otpTokenRepository,
                                 Clock clock) {
        this.pendingRepository = pendingRepository;
        this.otpTokenRepository = otpTokenRepository;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.cleanup.interval:PT10M}")
    @Transactional
    public void purgeExpired() {
        Instant now = clock.instant();
        int otps = otpTokenRepository.deleteExpired(now);
        int pending = pendingRepository.deleteExpired(now);
        if (otps > 0 || pending > 0) {
            log.info("Purged {} expired OTP(s) and {} expired pending registration(s)", otps, pending);
        }
    }
}
