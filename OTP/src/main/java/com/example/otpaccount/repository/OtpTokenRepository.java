package com.example.otpaccount.repository;

import com.example.otpaccount.domain.OtpPurpose;
import com.example.otpaccount.domain.OtpToken;
import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface OtpTokenRepository extends JpaRepository<OtpToken, Long> {

    Optional<OtpToken> findFirstByPurposeAndReferenceKeyOrderByCreatedAtDesc(OtpPurpose purpose, String referenceKey);

    @Modifying
    @Query("delete from OtpToken t where t.purpose = :purpose and t.referenceKey = :referenceKey")
    int deleteAllFor(OtpPurpose purpose, String referenceKey);

    @Modifying
    @Query("delete from OtpToken t where t.expiresAt < :cutoff")
    int deleteExpired(Instant cutoff);
}
