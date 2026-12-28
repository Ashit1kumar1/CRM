package com.example.otpaccount.repository;

import com.example.otpaccount.domain.ApplicationSequence;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ApplicationSequenceRepository extends JpaRepository<ApplicationSequence, String> {

    /** Locks the row until the transaction ends, so two registrations never get the same number. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from ApplicationSequence s where s.prefix = :prefix")
    Optional<ApplicationSequence> findForUpdate(@Param("prefix") String prefix);
}
