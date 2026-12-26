package com.example.otpaccount.service;

import com.example.otpaccount.config.AppProperties;
import com.example.otpaccount.dto.TokenResponse;
import java.time.Clock;
import java.time.Instant;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

@Service
public class JwtTokenService {

    private final JwtEncoder jwtEncoder;
    private final AppProperties.Jwt settings;
    private final Clock clock;

    public JwtTokenService(JwtEncoder jwtEncoder, AppProperties properties, Clock clock) {
        this.jwtEncoder = jwtEncoder;
        this.settings = properties.jwt();
        this.clock = clock;
    }

    public TokenResponse issue(String accountNumber) {
        Instant now = clock.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(settings.issuer())
                .subject(accountNumber)
                .issuedAt(now)
                .expiresAt(now.plus(settings.expiry()))
                .claim("scope", "customer")
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new TokenResponse(token, "Bearer", settings.expiry().toSeconds(), accountNumber);
    }
}
