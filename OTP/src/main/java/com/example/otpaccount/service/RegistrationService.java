package com.example.otpaccount.service;

import com.example.otpaccount.config.AppProperties;
import com.example.otpaccount.domain.City;
import com.example.otpaccount.domain.Customer;
import com.example.otpaccount.domain.OtpPurpose;
import com.example.otpaccount.domain.PendingRegistration;
import com.example.otpaccount.domain.State;
import com.example.otpaccount.dto.CustomerResponse;
import com.example.otpaccount.dto.RegistrationRequest;
import com.example.otpaccount.dto.RegistrationResponse;
import com.example.otpaccount.exception.ApiException;
import com.example.otpaccount.notification.OtpNotificationService;
import com.example.otpaccount.repository.CityRepository;
import com.example.otpaccount.repository.CustomerRepository;
import com.example.otpaccount.repository.OtpTokenRepository;
import com.example.otpaccount.repository.PendingRegistrationRepository;
import com.example.otpaccount.repository.StateRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Database work runs in short explicit transactions; OTP checks and notifications run outside them so a
 * request never holds a pooled connection while waiting for another connection or for SMTP/SMS delivery.
 */
@Service
public class RegistrationService {

    private final PendingRegistrationRepository pendingRepository;
    private final CustomerRepository customerRepository;
    private final OtpTokenRepository otpTokenRepository;
    private final OtpService otpService;
    private final OtpNotificationService notificationService;
    private final AccountNumberGenerator accountNumberGenerator;
    private final CourseCatalog courseCatalog;
    private final StateRepository stateRepository;
    private final CityRepository cityRepository;
    private final AppProperties properties;
    private final Clock clock;
    private final TransactionTemplate transactionTemplate;

    public RegistrationService(PendingRegistrationRepository pendingRepository, CustomerRepository customerRepository,
                               OtpTokenRepository otpTokenRepository, OtpService otpService,
                               OtpNotificationService notificationService,
                               AccountNumberGenerator accountNumberGenerator, CourseCatalog courseCatalog,
                               StateRepository stateRepository, CityRepository cityRepository,
                               AppProperties properties, Clock clock, TransactionTemplate transactionTemplate) {
        this.transactionTemplate = transactionTemplate;
        this.pendingRepository = pendingRepository;
        this.customerRepository = customerRepository;
        this.otpTokenRepository = otpTokenRepository;
        this.otpService = otpService;
        this.notificationService = notificationService;
        this.accountNumberGenerator = accountNumberGenerator;
        this.courseCatalog = courseCatalog;
        this.stateRepository = stateRepository;
        this.cityRepository = cityRepository;
        this.properties = properties;
        this.clock = clock;
    }

    /**
     * Step 1: hold the details as a pending registration and send one OTP to both mobile and email.
     * Nothing is written to the customers table yet.
     */
    public RegistrationResponse initiate(RegistrationRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        String mobile = request.mobileNumber().trim();

        PendingOtp created = transactionTemplate.execute(status -> {
            ensureNotAlreadyRegistered(email, mobile);
            String course = courseCatalog.find(request.course())
                    .orElseThrow(() -> ApiException.badRequest("Course is not offered."));
            Location location = resolveLocation(request);
            Instant now = clock.instant();
            PendingRegistration pending = pendingRepository.save(new PendingRegistration(request.name().trim(),
                    email, course, mobile, location.state(), location.city(), now,
                    now.plus(properties.registration().pendingValidity())));
            return new PendingOtp(pending, otpService.issue(OtpPurpose.REGISTRATION, pending.getId()));
        });

        sendRegistrationOtp(created);
        return new RegistrationResponse(created.pending().getId(),
                "OTP sent to your mobile number and email address. Verify it to create your account.",
                created.otp().expiresAt());
    }

    public RegistrationResponse resendOtp(String registrationId) {
        PendingOtp reissued = transactionTemplate.execute(status -> {
            PendingRegistration pending = loadActivePending(registrationId);
            return new PendingOtp(pending, otpService.issue(OtpPurpose.REGISTRATION, pending.getId()));
        });

        sendRegistrationOtp(reissued);
        return new RegistrationResponse(reissued.pending().getId(),
                "A new OTP has been sent to your mobile number and email.", reissued.otp().expiresAt());
    }

    /**
     * Step 2: once the OTP is verified, persist the customer with a newly generated unique account number.
     * The OTP check commits on its own first, so failed attempts count even if account creation fails.
     */
    public CustomerResponse verify(String registrationId, String otp) {
        PendingRegistration pending = loadActivePending(registrationId);

        switch (otpService.verify(OtpPurpose.REGISTRATION, pending.getId(), otp)) {
            case INVALID -> throw ApiException.badRequest("Invalid OTP.");
            case EXPIRED -> throw ApiException.badRequest(
                    "OTP has expired or too many invalid attempts were made. Please request a new OTP.");
            case VALID -> {
            }
        }

        Customer customer = transactionTemplate.execute(status -> {
            ensureNotAlreadyRegistered(pending.getEmail(), pending.getMobileNumber());
            Customer saved = customerRepository.saveAndFlush(new Customer(accountNumberGenerator.generateUnique(),
                    pending.getName(), pending.getEmail(), pending.getCourse(), pending.getMobileNumber(),
                    pending.getState(), pending.getCity(), clock.instant()));
            otpTokenRepository.deleteAllFor(OtpPurpose.REGISTRATION, pending.getId());
            pendingRepository.delete(pending);
            return saved;
        });

        notificationService.sendAccountCreated(customer.getName(), customer.getEmail(), customer.getMobileNumber(),
                customer.getAccountNumber());
        return CustomerResponse.from(customer);
    }

    private record PendingOtp(PendingRegistration pending, OtpService.IssuedOtp otp) {
    }

    private record Location(String state, String city) {
    }

    /** Looks up the names to store; {@code @ValidLocation} has already checked the ids. */
    private Location resolveLocation(RegistrationRequest request) {
        if (request.stateId() == null) {
            return new Location(null, null);
        }
        String state = stateRepository.findById(request.stateId()).map(State::getName)
                .orElseThrow(() -> ApiException.badRequest("State is not valid."));
        String city = request.cityId() == null ? null
                : cityRepository.findByIdAndStateId(request.cityId(), request.stateId()).map(City::getName)
                        .orElseThrow(() -> ApiException.badRequest("City is not in the selected state."));
        return new Location(state, city);
    }

    private void sendRegistrationOtp(PendingOtp issued) {
        PendingRegistration pending = issued.pending();
        notificationService.sendOtp(pending.getName(), pending.getEmail(), pending.getMobileNumber(),
                issued.otp().otp(), OtpPurpose.REGISTRATION, otpService.validity());
    }

    private PendingRegistration loadActivePending(String registrationId) {
        PendingRegistration pending = pendingRepository.findById(registrationId)
                .orElseThrow(() -> ApiException.notFound("Registration not found. Please register again."));
        if (pending.isExpired(clock.instant())) {
            throw ApiException.gone("Registration has expired. Please register again.");
        }
        return pending;
    }

    private void ensureNotAlreadyRegistered(String email, String mobile) {
        if (customerRepository.existsByEmailIgnoreCase(email)) {
            throw ApiException.conflict("An account with this email already exists.");
        }
        if (customerRepository.existsByMobileNumber(mobile)) {
            throw ApiException.conflict("An account with this mobile number already exists.");
        }
    }
}
