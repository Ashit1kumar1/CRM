package com.example.otpaccount.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Set;
import org.junit.jupiter.api.Test;

class LocationCodesTest {

    @Test
    void derivesTwoLetterCodesThatAreNotAlreadyUsed() {
        assertThat(LocationCodes.derive("Pune", Set.of())).isEqualTo("PU");
        assertThat(LocationCodes.derive("Navi Mumbai", Set.of())).isEqualTo("NM");
        assertThat(LocationCodes.derive("Nashik", Set.of("NA"))).isEqualTo("NS");
        assertThat(LocationCodes.derive("Bélgaum", Set.of())).isEqualTo("BE");
        assertThat(LocationCodes.derive("Aa", Set.of("AA"))).isEqualTo("AB");
    }
}
