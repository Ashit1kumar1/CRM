package com.example.otpaccount.integration.codetantra;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CodeTantraResultMapperTest {

    @Test
    void normalizesMobileNumbersToTheStoredFormat() {
        assertThat(CodeTantraResultMapper.normalizeMobile("9876543210", "+91")).isEqualTo("+919876543210");
        assertThat(CodeTantraResultMapper.normalizeMobile("09876543210", "+91")).isEqualTo("+919876543210");
        assertThat(CodeTantraResultMapper.normalizeMobile("91 98765 43210", "+91")).isEqualTo("+919876543210");
        assertThat(CodeTantraResultMapper.normalizeMobile("+91-98765-43210", "+91")).isEqualTo("+919876543210");
        assertThat(CodeTantraResultMapper.normalizeMobile("0044 7700 900123", "+91")).isEqualTo("+447700900123");
        assertThat(CodeTantraResultMapper.normalizeMobile(" - ", "+91")).isNull();
    }
}
