package com.example.otpaccount.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.Optional;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.io.FileSystemResource;

/**
 * A YAML config file that is polled for changes. A change is only reported once the file has stayed the same for
 * one polling interval, so a file that is still being saved is never read half-written.
 */
final class WatchedFile {

    enum Change { NONE, MODIFIED, REMOVED }

    private final Path path;
    private Stamp applied;
    private Stamp lastSeen;

    WatchedFile(Path path) {
        this.path = path;
        this.applied = Stamp.of(path);
        this.lastSeen = applied;
    }

    Path path() {
        return path;
    }

    boolean exists() {
        return Files.isRegularFile(path);
    }

    synchronized Change poll() {
        Stamp stamp = Stamp.of(path);
        boolean settled = stamp.equals(lastSeen);
        lastSeen = stamp;
        if (stamp.equals(applied) || !settled) {
            return Change.NONE;
        }
        applied = stamp;
        return stamp.exists() ? Change.MODIFIED : Change.REMOVED;
    }

    /** Binds the {@code prefix} section of the file (relaxed binding, as for application.yml). */
    <T> Optional<T> bind(String prefix, Bindable<T> type) throws IOException {
        var sources = new YamlPropertySourceLoader().load(path.toString(), new FileSystemResource(path));
        var result = new Binder(ConfigurationPropertySources.from(sources)).bind(prefix, type);
        return result.isBound() ? Optional.of(result.get()) : Optional.empty();
    }

    private record Stamp(boolean exists, long lastModified, long size) {

        static Stamp of(Path file) {
            try {
                BasicFileAttributes attrs = Files.readAttributes(file, BasicFileAttributes.class);
                return new Stamp(true, attrs.lastModifiedTime().toMillis(), attrs.size());
            } catch (IOException e) {
                return new Stamp(false, 0, 0);
            }
        }
    }
}
