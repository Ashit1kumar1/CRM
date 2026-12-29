package com.example.otpaccount.web;

import com.example.otpaccount.config.OpenApiConfig;
import com.example.otpaccount.domain.Customer;
import com.example.otpaccount.dto.CustomerResponse;
import com.example.otpaccount.dto.ExamResultResponse;
import com.example.otpaccount.exception.ApiException;
import com.example.otpaccount.repository.CustomerRepository;
import com.example.otpaccount.repository.ExamResultRepository;
import java.util.List;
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
    private final ExamResultRepository examResultRepository;

    public AccountController(CustomerRepository customerRepository, ExamResultRepository examResultRepository) {
        this.customerRepository = customerRepository;
        this.examResultRepository = examResultRepository;
    }

    @GetMapping("/me/exam-results")
    @Operation(summary = "Get my proctored exam results",
            description = "Results imported from CodeTantra and matched to this student by email and mobile number, "
                    + "newest first.")
    @ApiResponse(responseCode = "200", description = "Exam results (empty if none yet)")
    @ApiResponse(responseCode = "401", description = "Missing or invalid bearer token")
    public List<ExamResultResponse> myExamResults(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
        Customer customer = customerRepository.findByAccountNumber(jwt.getSubject())
                .orElseThrow(() -> ApiException.notFound("Account not found."));
        return examResultRepository.findByCustomerIdOrderByAttemptedAtDescIdDesc(customer.getId()).stream()
                .map(ExamResultResponse::from)
                .toList();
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
