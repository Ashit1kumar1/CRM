package com.example.otpaccount.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.otpaccount.domain.OtpPurpose;
import com.example.otpaccount.notification.LoadTestOtpRecorder;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LoadTestSupportTest {

    @Test
    void loadTestProfileRefusesToStartWhenRealMessagesWouldBeSent() {
        assertThatCode(() -> LoadTestSafetyGuard.requireLogOnly("log", "log")).doesNotThrowAnyException();
        assertThatThrownBy(() -> LoadTestSafetyGuard.requireLogOnly("smtp", "log"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("email=smtp");
        assertThatThrownBy(() -> LoadTestSafetyGuard.requireLogOnly("log", "twilio"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("sms=twilio");
    }

    @Test
    void recorderWritesOneTabSeparatedLinePerOtpImmediately(@TempDir Path dir) throws Exception {
        try (LoadTestOtpRecorder recorder = new LoadTestOtpRecorder(dir.resolve("otps"))) {
            recorder.record("a@loadtest.example", OtpPurpose.REGISTRATION, "123456");
            recorder.record("a@loadtest.example", OtpPurpose.LOGIN, "654321");

            assertThat(recorder.file().getFileName().toString()).startsWith("otps-").endsWith(".tsv");
            assertThat(Files.readAllLines(recorder.file())).containsExactly(
                    "a@loadtest.example\tREGISTRATION\t123456",
                    "a@loadtest.example\tLOGIN\t654321");
        }
    }
}
