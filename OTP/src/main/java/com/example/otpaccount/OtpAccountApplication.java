package com.example.otpaccount;

import com.example.otpaccount.config.AppProperties;
import com.example.otpaccount.config.CodeTantraProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties({AppProperties.class, CodeTantraProperties.class})
public class OtpAccountApplication {

    public static void main(String[] args) {
        SpringApplication.run(OtpAccountApplication.class, args);
    }
}
