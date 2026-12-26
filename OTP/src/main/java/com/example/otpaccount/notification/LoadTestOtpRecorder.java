package com.example.otpaccount.notification;

import com.example.otpaccount.domain.OtpPurpose;
import jakarta.annotation.PreDestroy;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Load-test only: appends every issued OTP as {@code email<TAB>purpose<TAB>otp} to a per-process file so the
 * Gatling client (load-test/) can complete the register, verify and login flow without the API ever returning
 * an OTP. One file per JVM lets several instances share the same directory.
 */
@Component
@Profile("loadtest")
public class LoadTestOtpRecorder implements AutoCloseable {

    private static final Logger log = LogManager.getLogger(LoadTestOtpRecorder.class);

    private final Path file;
    private final BufferedWriter writer;

    public LoadTestOtpRecorder(@Value("${app.loadtest.otp-dir:./data/loadtest}") Path directory) throws IOException {
        Files.createDirectories(directory);
        this.file = directory.resolve("otps-" + ProcessHandle.current().pid() + ".tsv");
        this.writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8, StandardOpenOption.CREATE,
                StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
        log.warn("LOAD TEST profile: OTPs are written to {} for the load-test client. Never use it in production.",
                file.toAbsolutePath());
    }

    public Path file() {
        return file;
    }

    public synchronized void record(String email, OtpPurpose purpose, String otp) {
        try {
            writer.write(email + '\t' + purpose.name() + '\t' + otp + '\n');
            writer.flush();
        } catch (IOException ex) {
            log.error("Could not record load-test OTP in {}", file, ex);
        }
    }

    @PreDestroy
    @Override
    public synchronized void close() throws IOException {
        writer.close();
    }
}
