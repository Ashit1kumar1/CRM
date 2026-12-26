package com.example.otpaccount.service;

import com.example.otpaccount.domain.Customer;
import com.example.otpaccount.domain.OtpPurpose;
import com.example.otpaccount.notification.OtpNotificationService;
import com.example.otpaccount.repository.CustomerRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class LoginOtpService {

    private final CustomerRepository customerRepository;
    private final OtpService otpService;
    private final OtpNotificationService notificationService;
    private final TransactionTemplate transactionTemplate;

    public LoginOtpService(CustomerRepository customerRepository, OtpService otpService,
                           OtpNotificationService notificationService, TransactionTemplate transactionTemplate) {
        this.customerRepository = customerRepository;
        this.otpService = otpService;
        this.notificationService = notificationService;
        this.transactionTemplate = transactionTemplate;
    }

    /**
     * Sends a login OTP (the "password") to the registered mobile and email. Unknown account numbers are
     * silently ignored so callers cannot discover which account numbers exist. Delivery happens after the
     * OTP is committed so no database connection is held while email/SMS is sent.
     */
    public void sendLoginOtp(String accountNumber) {
        record LoginOtp(Customer customer, OtpService.IssuedOtp issued) {
        }
        LoginOtp loginOtp = transactionTemplate.execute(status -> customerRepository.findByAccountNumber(accountNumber)
                .map(customer -> new LoginOtp(customer,
                        otpService.issue(OtpPurpose.LOGIN, customer.getAccountNumber())))
                .orElse(null));
        if (loginOtp != null) {
            Customer customer = loginOtp.customer();
            notificationService.sendOtp(customer.getName(), customer.getEmail(), customer.getMobileNumber(),
                    loginOtp.issued().otp(), OtpPurpose.LOGIN, otpService.validity());
        }
    }
}
