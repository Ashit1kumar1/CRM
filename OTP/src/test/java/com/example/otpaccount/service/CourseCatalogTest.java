package com.example.otpaccount.service;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.otpaccount.config.AppProperties;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class CourseCatalogTest {

    @TempDir
    Path dir;

    private int writes;

    @Test
    void appliesValidEditsToTheCoursesFileAndIgnoresInvalidOnes() throws Exception {
        Path file = dir.resolve("courses.yml");
        write(file, "MBA");
        CourseCatalog catalog = new CourseCatalog(properties("MBA"), file);

        write(file, "MBA", "Data Science");
        catalog.reloadIfChanged();
        assertThat(catalog.courses()).as("not applied until the file has settled").containsExactly("MBA");
        catalog.reloadIfChanged();
        assertThat(catalog.courses()).containsExactly("MBA", "Data Science");
        assertThat(catalog.find("data  science")).contains("Data Science");
        assertThat(catalog.codeOf("data science")).as("code from app.course-codes").contains("DS");
        assertThat(catalog.codeOf("mba")).as("derived code").contains("MBA");

        write(file, "MBA", "Data Science", "Computer Applications");
        catalog.reloadIfChanged();
        catalog.reloadIfChanged();
        assertThat(catalog.courses()).as("a course without a 1-6 character code is rejected")
                .containsExactly("MBA", "Data Science");

        write(file, "MBA", "@@");
        catalog.reloadIfChanged();
        catalog.reloadIfChanged();
        assertThat(catalog.courses()).as("invalid edit keeps the last good list").containsExactly("MBA", "Data Science");

        Files.writeString(file, "app:\n  courses: [\n");
        touch(file);
        catalog.reloadIfChanged();
        catalog.reloadIfChanged();
        assertThat(catalog.courses()).as("broken YAML keeps the last good list").containsExactly("MBA", "Data Science");

        Files.delete(file);
        catalog.reloadIfChanged();
        catalog.reloadIfChanged();
        assertThat(catalog.courses()).as("deleted file keeps the current list").containsExactly("MBA", "Data Science");

        write(file, "BBA");
        catalog.reloadIfChanged();
        catalog.reloadIfChanged();
        assertThat(catalog.courses()).containsExactly("BBA");
        assertThat(catalog.find("MBA")).isEmpty();
    }

    private void write(Path file, String... courses) throws Exception {
        StringBuilder yaml = new StringBuilder("app:\n  courses:\n");
        for (String course : courses) {
            yaml.append("    - \"").append(course).append("\"\n");
        }
        Files.writeString(file, yaml);
        touch(file);
    }

    /** Gives every write a distinct timestamp so the change is detected even on coarse file-time filesystems. */
    private void touch(Path file) throws Exception {
        Files.setLastModifiedTime(file, FileTime.from(Instant.parse("2026-01-01T00:00:00Z").plusSeconds(++writes)));
    }

    private static AppProperties properties(String... courses) {
        return new AppProperties(null, null, null, null, null, List.of(courses),
                List.of(new AppProperties.CourseCode("Data Science", "DS")));
    }
}
