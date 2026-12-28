package com.example.otpaccount.web;

import com.example.otpaccount.service.CourseCatalog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Courses", description = "Course levels and the courses a customer can register for")
public class CourseController {

    private final CourseCatalog catalog;

    public CourseController(CourseCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping("/api/course-levels")
    @Operation(summary = "List course levels",
            description = "The values accepted in the courseLevel field of POST /api/registrations, e.g. UG, PG, "
                    + "Diploma. Configured with app.course-levels (config/courses.yml).")
    public List<String> levels() {
        return catalog.levels();
    }

    @GetMapping("/api/courses")
    @Operation(summary = "List offered courses",
            description = "The values accepted in the course field of POST /api/registrations. With level, only "
                    + "that level's courses (empty for an unknown level). Configured with app.course-levels "
                    + "(config/courses.yml).")
    public List<String> list(@Parameter(description = "Course level, e.g. UG (case-insensitive)", example = "UG")
                             @RequestParam(required = false) String level) {
        return level == null ? catalog.courses() : catalog.courses(level);
    }
}
