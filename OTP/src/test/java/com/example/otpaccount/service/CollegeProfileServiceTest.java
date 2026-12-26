package com.example.otpaccount.service;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CollegeProfileServiceTest {

    @TempDir
    Path dir;

    private int writes;

    @Test
    void missingFileShowsPlaceholderDetails() {
        var service = new CollegeProfileService(dir.resolve("college.yml"));

        assertThat(service.profile()).isEqualTo(CollegeProfile.FALLBACK);
    }

    @Test
    void invalidFileAtStartupShowsPlaceholderDetails() throws Exception {
        Path file = dir.resolve("college.yml");
        write(file, """
                app:
                  college:
                    name: Sunrise
                    theme:
                      primary: blue
                """);

        assertThat(new CollegeProfileService(file).profile()).isEqualTo(CollegeProfile.FALLBACK);
    }

    @Test
    void appliesValidEditsAndIgnoresInvalidOnes() throws Exception {
        Path file = dir.resolve("college.yml");
        write(file, """
                app:
                  college:
                    name: "  Sunrise   Institute "
                    admissions-text: Admissions Open for 2026-27
                    highlights: [ "No-cost EMI", " " ]
                    contact:
                      website: https://example.edu
                """);
        var service = new CollegeProfileService(file);

        CollegeProfile loaded = service.profile();
        assertThat(loaded.name()).isEqualTo("Sunrise Institute");
        assertThat(loaded.admissionsText()).isEqualTo("Admissions Open for 2026-27");
        assertThat(loaded.highlights()).containsExactly("No-cost EMI");
        assertThat(loaded.accreditations()).isEmpty();
        assertThat(loaded.contact().website()).isEqualTo("https://example.edu");
        assertThat(loaded.theme().primary()).as("default colour").isEqualTo("#1e2a78");

        write(file, "app:\n  college:\n    name: Moonrise College\n    theme:\n      accent: \"#AA00ff\"\n");
        service.reloadIfChanged();
        assertThat(service.profile()).as("not applied until the file has settled").isEqualTo(loaded);
        service.reloadIfChanged();
        assertThat(service.profile().name()).isEqualTo("Moonrise College");
        assertThat(service.profile().theme().accent()).isEqualTo("#AA00ff");

        CollegeProfile good = service.profile();
        write(file, "app:\n  college:\n    name: Moonrise\n    logo-url: javascript:alert(1)\n");
        service.reloadIfChanged();
        service.reloadIfChanged();
        assertThat(service.profile()).as("unsafe logo URL is rejected").isEqualTo(good);

        write(file, "app:\n  college:\n    subtitle: no name\n");
        service.reloadIfChanged();
        service.reloadIfChanged();
        assertThat(service.profile()).as("name is required").isEqualTo(good);

        write(file, "app:\n  college: [\n");
        service.reloadIfChanged();
        service.reloadIfChanged();
        assertThat(service.profile()).as("broken YAML keeps the last good details").isEqualTo(good);

        Files.delete(file);
        service.reloadIfChanged();
        service.reloadIfChanged();
        assertThat(service.profile()).as("deleted file keeps the current details").isEqualTo(good);
    }

    private void write(Path file, String yaml) throws Exception {
        Files.writeString(file, yaml);
        // A distinct timestamp per write so the change is detected even on coarse file-time filesystems.
        Files.setLastModifiedTime(file, FileTime.from(Instant.parse("2026-01-01T00:00:00Z").plusSeconds(++writes)));
    }
}
