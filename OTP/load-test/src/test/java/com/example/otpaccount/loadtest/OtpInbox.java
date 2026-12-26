package com.example.otpaccount.loadtest;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Tails the {@code otps-*.tsv} files written by the app's loadtest profile (one per app instance) and keeps the
 * latest OTP per {@code email + purpose} until a virtual user takes it.
 */
final class OtpInbox implements AutoCloseable {

    private static final int MAX_CHUNK = 4 * 1024 * 1024;

    private final Path directory;
    private final Map<String, String> otps = new ConcurrentHashMap<>();
    private final Map<Path, Long> positions = new HashMap<>();
    private final ScheduledExecutorService tailer = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "otp-inbox");
        thread.setDaemon(true);
        return thread;
    });

    OtpInbox(Path directory) {
        this.directory = directory;
        tailer.scheduleWithFixedDelay(this::scan, 0, 50, TimeUnit.MILLISECONDS);
    }

    Optional<String> take(String email, String purpose) {
        return Optional.ofNullable(otps.remove(key(email, purpose)));
    }

    private static String key(String email, String purpose) {
        return email.toLowerCase() + '\t' + purpose;
    }

    private void scan() {
        try (DirectoryStream<Path> files = Files.newDirectoryStream(directory, "otps-*.tsv")) {
            for (Path file : files) {
                readNewLines(file);
            }
        } catch (NoSuchFileException ignored) {
            // The app has not created the directory yet.
        } catch (IOException | RuntimeException ex) {
            System.err.println("OtpInbox: " + ex);
        }
    }

    private void readNewLines(Path file) throws IOException {
        long position = positions.getOrDefault(file, 0L);
        try (FileChannel channel = FileChannel.open(file, StandardOpenOption.READ)) {
            long size = channel.size();
            if (size < position) {
                position = 0; // file was recreated
            }
            while (size > position) {
                ByteBuffer buffer = ByteBuffer.allocate((int) Math.min(size - position, MAX_CHUNK));
                int read = channel.read(buffer, position);
                if (read <= 0) {
                    break;
                }
                byte[] bytes = buffer.array();
                int end = read - 1;
                while (end >= 0 && bytes[end] != '\n') {
                    end--;
                }
                if (end < 0) {
                    break; // only a partial line so far
                }
                for (String line : new String(bytes, 0, end, StandardCharsets.UTF_8).split("\n")) {
                    String[] parts = line.split("\t");
                    if (parts.length == 3) {
                        otps.put(key(parts[0], parts[1]), parts[2].trim());
                    }
                }
                position += end + 1;
            }
        }
        positions.put(file, position);
    }

    @Override
    public void close() {
        tailer.shutdownNow();
    }
}
