package com.example.otpaccount.service;

import com.example.otpaccount.validation.InputNormalizer;
import com.example.otpaccount.validation.ValidationPatterns;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * The college details shown beside the registration form, configured in ./config/college.yml under
 * {@code app.college}. Blank text is treated as "not set"; list entries are trimmed and blank ones dropped.
 */
public record CollegeProfile(
        String name,
        String subtitle,
        String logoUrl,
        String tagline,
        String headline,
        String description,
        String admissionsText,
        List<String> accreditations,
        List<String> highlights,
        List<String> featuredCourses,
        Contact contact,
        Theme theme) {

    private static final Pattern COLOR = Pattern.compile("^#[0-9a-fA-F]{6}$");
    private static final Pattern EMAIL = Pattern.compile(ValidationPatterns.EMAIL);
    private static final int MAX_TEXT = 200;
    private static final int MAX_LONG_TEXT = 600;
    private static final int MAX_ITEMS = 12;

    public static final CollegeProfile FALLBACK = new CollegeProfile(
            "Your College", null, null,
            "Add your college details in config/college.yml", "Admissions open", null,
            "Admissions Open", List.of(), List.of(), List.of(), null, null);

    public CollegeProfile {
        name = text(name);
        subtitle = text(subtitle);
        logoUrl = text(logoUrl);
        tagline = text(tagline);
        headline = text(headline);
        description = text(description);
        admissionsText = text(admissionsText);
        accreditations = items(accreditations);
        highlights = items(highlights);
        featuredCourses = items(featuredCourses);
        contact = contact == null ? new Contact(null, null, null, null) : contact;
        theme = theme == null ? new Theme(null, null) : theme;
    }

    public record Contact(String phone, String email, String website, String address) {

        public Contact {
            phone = text(phone);
            email = text(email);
            website = text(website);
            address = text(address);
        }
    }

    /** Brand colours as #RRGGBB: {@code primary} for the hero background, {@code accent} for highlights. */
    public record Theme(String primary, String accent) {

        public Theme {
            primary = Objects.requireNonNullElse(text(primary), "#1e2a78");
            accent = Objects.requireNonNullElse(text(accent), "#f7941d");
        }
    }

    /** Throws {@link IllegalStateException} describing the first problem, so a bad edit is easy to fix. */
    public CollegeProfile validated() {
        if (name == null) {
            throw new IllegalStateException("app.college.name is required");
        }
        length("name", name, 100);
        length("subtitle", subtitle, MAX_TEXT);
        length("tagline", tagline, MAX_TEXT);
        length("headline", headline, MAX_TEXT);
        length("description", description, MAX_LONG_TEXT);
        length("admissions-text", admissionsText, MAX_TEXT);
        length("contact.phone", contact.phone(), 40);
        length("contact.address", contact.address(), MAX_TEXT);
        list("accreditations", accreditations);
        list("highlights", highlights);
        list("featured-courses", featuredCourses);
        url("logo-url", logoUrl, true);
        url("contact.website", contact.website(), false);
        if (contact.email() != null && !EMAIL.matcher(contact.email()).matches()) {
            throw new IllegalStateException("app.college.contact.email is not a valid email address");
        }
        color("theme.primary", theme.primary());
        color("theme.accent", theme.accent());
        return this;
    }

    private static void length(String field, String value, int max) {
        if (value != null && value.length() > max) {
            throw new IllegalStateException("app.college." + field + " must be at most " + max + " characters");
        }
    }

    private static void list(String field, List<String> values) {
        if (values.size() > MAX_ITEMS) {
            throw new IllegalStateException("app.college." + field + " can have at most " + MAX_ITEMS + " entries");
        }
        values.forEach(value -> length(field + " entry", value, 120));
    }

    /** Only web links (or, for images, a path on the UI's own site) so the page never renders other URL schemes. */
    private static void url(String field, String value, boolean allowSitePath) {
        if (value == null) {
            return;
        }
        length(field, value, 500);
        boolean web = value.startsWith("https://") || value.startsWith("http://");
        boolean sitePath = allowSitePath && value.startsWith("/") && !value.startsWith("//");
        if (!web && !sitePath) {
            throw new IllegalStateException("app.college." + field + " must start with https:// or http://"
                    + (allowSitePath ? " (or / for an image in the UI's public folder)" : ""));
        }
    }

    private static void color(String field, String value) {
        if (!COLOR.matcher(value).matches()) {
            throw new IllegalStateException("app.college." + field + " must be a colour like #1e2a78");
        }
    }

    private static String text(String value) {
        String collapsed = InputNormalizer.collapseSpaces(value);
        return collapsed == null || collapsed.isEmpty() ? null : collapsed;
    }

    private static List<String> items(List<String> values) {
        return values == null ? List.of() : values.stream().map(CollegeProfile::text).filter(Objects::nonNull).toList();
    }
}
