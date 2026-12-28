package com.example.otpaccount.web;

import com.example.otpaccount.dto.LoginOtpRequest;
import com.example.otpaccount.dto.LoginRequest;
import com.example.otpaccount.dto.MessageResponse;
import com.example.otpaccount.dto.TokenResponse;
import com.example.otpaccount.service.JwtTokenService;
import com.example.otpaccount.service.LoginOtpService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Authentication", description = "Login with application number (user) and OTP (password)")
public class AuthController {

    private final LoginOtpService loginOtpService;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenService jwtTokenService;

    public AuthController(LoginOtpService loginOtpService, AuthenticationManager authenticationManager,
                          JwtTokenService jwtTokenService) {
        this.loginOtpService = loginOtpService;
        this.authenticationManager = authenticationManager;
        this.jwtTokenService = jwtTokenService;
    }

    @PostMapping("/otp")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Request login OTP",
            description = "Sends a login OTP (the password) to the mobile number and email registered for the account. "
                    + "Always returns the same message so application numbers cannot be enumerated.")
    @ApiResponse(responseCode = "202", description = "Request accepted")
    @ApiResponse(responseCode = "400", description = "Validation failed (e.g. application number format)")
    public MessageResponse requestLoginOtp(@Valid @RequestBody LoginOtpRequest request) {
        loginOtpService.sendLoginOtp(request.accountNumber());
        return new MessageResponse(
                "If the account exists, an OTP has been sent to the registered mobile number and email.");
    }

    @PostMapping("/login")
    @Operation(summary = "Login",
            description = "Application number is the user name and the login OTP is the password. Returns a JWT; click "
                    + "'Authorize' in Swagger UI and paste the accessToken to call secured APIs.")
    @ApiResponse(responseCode = "200", description = "Authenticated; JWT returned")
    @ApiResponse(responseCode = "400", description = "Validation failed (e.g. application number or OTP format)")
    @ApiResponse(responseCode = "401", description = "Invalid application number or OTP")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(request.accountNumber(), request.otp()));
        return jwtTokenService.issue(authentication.getName());
    }
}
