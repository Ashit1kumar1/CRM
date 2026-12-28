package com.example.otpaccount.security;

import com.example.otpaccount.domain.OtpPurpose;
import com.example.otpaccount.repository.CustomerRepository;
import com.example.otpaccount.service.OtpService;
import java.util.List;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Component;

/**
 * Authenticates with username = application number and password = the login OTP sent to the customer.
 */
@Component
public class OtpAuthenticationProvider implements AuthenticationProvider {

    private static final String BAD_CREDENTIALS = "Invalid application number or OTP";

    private final CustomerRepository customerRepository;
    private final OtpService otpService;

    public OtpAuthenticationProvider(CustomerRepository customerRepository, OtpService otpService) {
        this.customerRepository = customerRepository;
        this.otpService = otpService;
    }

    @Override
    public Authentication authenticate(Authentication authentication) throws AuthenticationException {
        String accountNumber = authentication.getName();
        Object credentials = authentication.getCredentials();
        String otp = credentials == null ? null : credentials.toString();

        if (accountNumber == null || otp == null || !customerRepository.existsByAccountNumber(accountNumber)) {
            throw new BadCredentialsException(BAD_CREDENTIALS);
        }
        if (otpService.verify(OtpPurpose.LOGIN, accountNumber, otp) != OtpService.VerificationResult.VALID) {
            throw new BadCredentialsException(BAD_CREDENTIALS);
        }
        return UsernamePasswordAuthenticationToken.authenticated(accountNumber, null,
                List.of(new SimpleGrantedAuthority("ROLE_CUSTOMER")));
    }

    @Override
    public boolean supports(Class<?> authentication) {
        return UsernamePasswordAuthenticationToken.class.isAssignableFrom(authentication);
    }
}
