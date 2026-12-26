package com.example.otpaccount.web;

import com.example.otpaccount.service.CourseCatalog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/courses")
@Tag(name = "Courses", description = "Courses a customer can register for")
public class CourseController {

    private final CourseCatalog catalog;

    public CourseController(CourseCatalog catalog) {
        this.catalog = catalog;
    }

    @GetMapping
    @Operation(summary = "List offered courses",
            description = "The values accepted in the course field of POST /api/registrations. "
                    + "Configured with app.courses (config/courses.yml).")
    public List<String> list() {
        return catalog.courses();
    }
}
