package com.example.otpaccount.dto;

import com.example.otpaccount.domain.Customer;
import java.time.Instant;

public record CustomerResponse(String accountNumber, String name, String email, String course, String courseLevel,
                               String mobileNumber,
                               String state, String city, Instant createdAt) {

    public static CustomerResponse from(Customer customer) {
        return new CustomerResponse(customer.getAccountNumber(), customer.getName(), customer.getEmail(),
                customer.getCourse(), customer.getCourseLevel(), customer.getMobileNumber(), customer.getState(), customer.getCity(),
                customer.getCreatedAt());
    }
}
