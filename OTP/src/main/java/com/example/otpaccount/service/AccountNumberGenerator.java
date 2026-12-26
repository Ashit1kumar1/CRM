package com.example.otpaccount.service;

import com.example.otpaccount.config.AppProperties;
import com.example.otpaccount.repository.CustomerRepository;
import java.security.SecureRandom;
import org.springframework.stereotype.Component;

/**
 * Generates random numeric account numbers that do not start with 0. Uniqueness is checked here and also
 * enforced by a unique constraint on {@code customers.account_number}.
 */
@Component
public class AccountNumberGenerator {

    private static final int MAX_ATTEMPTS = 20;

    private final SecureRandom random = new SecureRandom();
    private final CustomerRepository customerRepository;
    private final int length;

    public AccountNumberGenerator(CustomerRepository customerRepository, AppProperties properties) {
        this.customerRepository = customerRepository;
        this.length = properties.account().numberLength();
        if (length < 8 || length > 20) {
            throw new IllegalStateException("app.account.number-length must be between 8 and 20");
        }
    }

    public String generateUnique() {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            String candidate = randomNumber();
            if (!customerRepository.existsByAccountNumber(candidate)) {
                return candidate;
            }
        }
        throw new IllegalStateException("Could not generate a unique account number");
    }

    private String randomNumber() {
        StringBuilder sb = new StringBuilder(length);
        sb.append(1 + random.nextInt(9));
        for (int i = 1; i < length; i++) {
            sb.append(random.nextInt(10));
        }
        return sb.toString();
    }
}
