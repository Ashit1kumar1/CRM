package com.example.otpaccount.integration.codetantra;

import com.example.otpaccount.domain.Customer;
import com.example.otpaccount.domain.MatchStatus;
import com.example.otpaccount.repository.CustomerRepository;
import java.util.Optional;
import org.springframework.stereotype.Component;

/**
 * Links a CodeTantra result to a registered student by email address and mobile number. When CodeTantra sends both,
 * both must belong to the same student; otherwise the result is a {@link MatchStatus#MISMATCH} for review.
 */
@Component
public class StudentMatcher {

    private final CustomerRepository customers;

    public StudentMatcher(CustomerRepository customers) {
        this.customers = customers;
    }

    public Match match(String email, String mobileNumber) {
        Optional<Customer> byEmail = email == null ? Optional.empty() : customers.findByEmailIgnoreCase(email);
        Optional<Customer> byMobile = mobileNumber == null ? Optional.empty()
                : customers.findByMobileNumber(mobileNumber);
        if (email != null && mobileNumber != null) {
            if (byEmail.isPresent() && byMobile.isPresent()) {
                return byEmail.get().getId().equals(byMobile.get().getId())
                        ? new Match(byEmail.get(), MatchStatus.MATCHED)
                        : new Match(null, MatchStatus.MISMATCH);
            }
            return byEmail.isEmpty() && byMobile.isEmpty()
                    ? new Match(null, MatchStatus.NOT_FOUND)
                    : new Match(null, MatchStatus.MISMATCH);
        }
        Optional<Customer> single = byEmail.or(() -> byMobile);
        return single.map(customer -> new Match(customer, MatchStatus.MATCHED))
                .orElseGet(() -> new Match(null, MatchStatus.NOT_FOUND));
    }

    public record Match(Customer customer, MatchStatus status) {
    }
}
