package com.example.otpaccount.repository;

import com.example.otpaccount.domain.State;
import java.util.List;
import java.util.Set;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface StateRepository extends JpaRepository<State, Long> {

    List<State> findAllByOrderByNameAsc();

    List<State> findByCodeIsNullOrderByIdAsc();

    @Query("select s.code from State s where s.code is not null")
    Set<String> findAllCodes();
}
