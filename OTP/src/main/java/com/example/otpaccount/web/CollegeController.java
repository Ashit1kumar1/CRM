package com.example.otpaccount.web;

import com.example.otpaccount.service.CollegeProfile;
import com.example.otpaccount.service.CollegeProfileService;
import com.example.otpaccount.service.CourseCatalog;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.Optional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/college")
@Tag(name = "College", description = "College details shown on the registration page")
public class CollegeController {

    private final CollegeProfileService profiles;
    private final CourseCatalog catalog;

    public CollegeController(CollegeProfileService profiles, CourseCatalog catalog) {
        this.profiles = profiles;
        this.catalog = catalog;
    }

    @GetMapping
    @Operation(summary = "Get college details",
            description = "Configured in config/college.yml. programs lists app.college.featured-courses that are "
                    + "currently offered, or every offered course when none are featured.")
    public CollegeResponse get() {
        CollegeProfile college = profiles.profile();
        List<String> programs = college.featuredCourses().isEmpty()
                ? catalog.courses()
                : college.featuredCourses().stream().map(catalog::find).flatMap(Optional::stream).distinct().toList();
        return CollegeResponse.of(college, programs);
    }

    public record CollegeResponse(
            String name,
            String subtitle,
            String logoUrl,
            String tagline,
            String headline,
            String description,
            String admissionsText,
            List<String> accreditations,
            List<String> highlights,
            List<String> programs,
            CollegeProfile.Contact contact,
            CollegeProfile.Theme theme) {

        static CollegeResponse of(CollegeProfile c, List<String> programs) {
            return new CollegeResponse(c.name(), c.subtitle(), c.logoUrl(), c.tagline(), c.headline(),
                    c.description(), c.admissionsText(), c.accreditations(), c.highlights(), programs,
                    c.contact(), c.theme());
        }
    }
}
