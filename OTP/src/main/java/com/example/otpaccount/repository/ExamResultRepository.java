package com.example.otpaccount.repository;

import com.example.otpaccount.domain.ExamResult;
import com.example.otpaccount.domain.MatchStatus;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface ExamResultRepository extends JpaRepository<ExamResult, Long> {

    Optional<ExamResult> findBySourceAndExternalId(String source, String externalId);

    List<ExamResult> findByCustomerIdOrderByAttemptedAtDescIdDesc(Long customerId);

    List<ExamResult> findByMatchStatusNot(MatchStatus matchStatus);

    List<ExamResult> findTop500ByOrderByIdDesc();

    List<ExamResult> findTop500ByMatchStatusOrderByIdDesc(MatchStatus matchStatus);

    @Query("select r.matchStatus as status, count(r) as total from ExamResult r group by r.matchStatus")
    List<StatusCount> countByMatchStatus();

    interface StatusCount {
        MatchStatus getStatus();

        long getTotal();
    }
}
