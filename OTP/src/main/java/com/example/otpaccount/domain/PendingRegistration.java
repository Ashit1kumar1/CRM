package com.example.otpaccount.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Registration details held until the OTP is verified; only then is a {@link Customer} created.
 */
@Entity
@Table(name = "pending_registrations")
public class PendingRegistration {

    @Id
    @Column(length = 36)
    private String id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(nullable = false, length = 100)
    private String course;

    @Column(name = "mobile_number", nullable = false, length = 16)
    private String mobileNumber;

    @Column(length = 100)
    private String state;

    @Column(length = 100)
    private String city;

    /** Codes for the application number, fixed when the OTP is sent. Null only for rows saved by older versions. */
    @Column(name = "state_code", length = 2)
    private String stateCode;

    @Column(name = "city_code", length = 2)
    private String cityCode;

    @Column(name = "course_code", length = 6)
    private String courseCode;

    @Column(name = "course_level", length = 30)
    private String courseLevel;

    @Column(name = "course_level_code", length = 3)
    private String courseLevelCode;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    protected PendingRegistration() {
    }

    public PendingRegistration(String name, String email, String course, String mobileNumber, String state,
                               String city, String stateCode, String cityCode, String courseCode,
                               String courseLevel, String courseLevelCode, Instant createdAt, Instant expiresAt) {
        this.id = UUID.randomUUID().toString();
        this.name = name;
        this.email = email;
        this.course = course;
        this.mobileNumber = mobileNumber;
        this.state = state;
        this.city = city;
        this.stateCode = stateCode;
        this.cityCode = cityCode;
        this.courseCode = courseCode;
        this.courseLevel = courseLevel;
        this.courseLevelCode = courseLevelCode;
        this.createdAt = createdAt;
        this.expiresAt = expiresAt;
    }

    public boolean isExpired(Instant now) {
        return !now.isBefore(expiresAt);
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getEmail() {
        return email;
    }

    public String getCourse() {
        return course;
    }

    public String getMobileNumber() {
        return mobileNumber;
    }

    public String getState() {
        return state;
    }

    public String getCity() {
        return city;
    }

    public String getStateCode() {
        return stateCode;
    }

    public String getCityCode() {
        return cityCode;
    }

    public String getCourseCode() {
        return courseCode;
    }

    public String getCourseLevel() {
        return courseLevel;
    }

    public String getCourseLevelCode() {
        return courseLevelCode;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getExpiresAt() {
        return expiresAt;
    }
}
