package com.example.otpaccount.service;

import java.io.IOException;
import java.nio.file.Path;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Serves the college details from ./config/college.yml. The file is watched while the app runs: a valid edit is
 * applied within a few seconds and an invalid one is logged and ignored. The details are only cosmetic, so a
 * missing or invalid file never stops the app: it falls back to {@link CollegeProfile#FALLBACK}.
 */
@Component
public class CollegeProfileService {

    private static final Logger log = LogManager.getLogger(CollegeProfileService.class);

    private final WatchedFile file;
    private volatile CollegeProfile current;

    public CollegeProfileService(@Value("${app.college-file:./config/college.yml}") Path file) {
        this.file = new WatchedFile(file);
        this.current = initial();
    }

    public CollegeProfile profile() {
        return current;
    }

    @Scheduled(fixedDelayString = "${app.college-reload-interval:PT2S}",
            initialDelayString = "${app.college-reload-interval:PT2S}")
    public void reloadIfChanged() {
        switch (file.poll()) {
            case NONE -> { }
            case REMOVED -> log.warn("{} was removed; keeping the current college details.", file.path());
            case MODIFIED -> {
                try {
                    CollegeProfile next = read();
                    if (!next.equals(current)) {
                        current = next;
                        log.info("Reloaded college details for '{}' from {}", next.name(), file.path());
                    }
                } catch (RuntimeException | IOException e) {
                    log.error("Ignoring invalid {}: {}. Still showing the previous college details.",
                            file.path(), message(e));
                }
            }
        }
    }

    private CollegeProfile initial() {
        if (!file.exists()) {
            log.warn("{} not found; showing placeholder college details.", file.path());
            return CollegeProfile.FALLBACK;
        }
        try {
            CollegeProfile profile = read();
            log.info("Loaded college details for '{}' from {}", profile.name(), file.path());
            return profile;
        } catch (RuntimeException | IOException e) {
            log.error("Ignoring invalid {}: {}. Showing placeholder college details.", file.path(), message(e));
            return CollegeProfile.FALLBACK;
        }
    }

    private CollegeProfile read() throws IOException {
        return file.bind("app.college", Bindable.of(CollegeProfile.class))
                .orElseThrow(() -> new IllegalStateException("no app.college section found"))
                .validated();
    }

    /** Binding errors wrap the useful message (e.g. a bad value) in a generic "Failed to bind" exception. */
    private static String message(Throwable e) {
        Throwable root = e;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        return root == e ? e.getMessage() : e.getMessage() + " (" + root.getMessage() + ")";
    }
}
