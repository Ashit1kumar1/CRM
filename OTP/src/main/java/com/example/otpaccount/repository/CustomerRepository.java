package com.example.otpaccount.repository;

import com.example.otpaccount.domain.Customer;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByAccountNumber(String accountNumber);

    boolean existsByAccountNumber(String accountNumber);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByMobileNumber(String mobileNumber);

    Optional<Customer> findByEmailIgnoreCase(String email);

    Optional<Customer> findByMobileNumber(String mobileNumber);
}
