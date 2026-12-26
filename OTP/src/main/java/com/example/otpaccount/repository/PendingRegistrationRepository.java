package com.example.otpaccount.repository;

import com.example.otpaccount.domain.PendingRegistration;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PendingRegistrationRepository extends JpaRepository<PendingRegistration, String> {

    @Modifying
    @Query("delete from PendingRegistration p where p.expiresAt < :cutoff")
    int deleteExpired(Instant cutoff);
}
