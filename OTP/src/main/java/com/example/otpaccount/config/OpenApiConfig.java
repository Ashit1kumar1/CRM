package com.example.otpaccount.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    public static final String BEARER_AUTH = "bearerAuth";
    public static final String ADMIN_API_KEY = "adminApiKey";

    @Bean
    OpenAPI otpAccountOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("OTP Account Service API")
                        .version("v1")
                        .description("""
                                Register with name, email, state, city, course and mobile number (all required). An
                                OTP is sent to both the mobile number and the email; once verified, the customer is
                                saved with a unique application number: state + city + course level + course + academic year +
                                sequence, e.g. MHPUUGBBA2027000001. Log in with the application number as the user
                                name and a fresh login OTP as the password to receive a JWT bearer token.
                                """))
                .components(new Components().addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("Paste the accessToken returned by POST /api/auth/login"))
                        .addSecuritySchemes(ADMIN_API_KEY, new SecurityScheme()
                                .type(SecurityScheme.Type.APIKEY)
                                .in(SecurityScheme.In.HEADER)
                                .name("X-Admin-Api-Key")
                                .description("Value of ADMIN_API_KEY, for the /api/admin endpoints")));
    }
}
