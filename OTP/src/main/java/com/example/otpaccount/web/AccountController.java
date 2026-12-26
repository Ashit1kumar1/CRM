package com.example.otpaccount.web;

import com.example.otpaccount.config.OpenApiConfig;
import com.example.otpaccount.dto.CustomerResponse;
import com.example.otpaccount.exception.ApiException;
import com.example.otpaccount.repository.CustomerRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/accounts")
@Tag(name = "Account", description = "Secured account APIs (JWT bearer token required)")
@SecurityRequirement(name = OpenApiConfig.BEARER_AUTH)
public class AccountController {

    private final CustomerRepository customerRepository;

    public AccountController(CustomerRepository customerRepository) {
        this.customerRepository = customerRepository;
    }

    @GetMapping("/me")
    @Operation(summary = "Get my account", description = "Returns the logged-in customer's details.")
    @ApiResponse(responseCode = "200", description = "Customer details")
    @ApiResponse(responseCode = "401", description = "Missing or invalid bearer token")
    public CustomerResponse me(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        return customerRepository.findByAccountNumber(jwt.getSubject())
                .map(CustomerResponse::from)
                .orElseThrow(() -> ApiException.notFound("Account not found."));
    }
}
