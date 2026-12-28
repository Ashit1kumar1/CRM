package com.example.otpaccount.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "customers")
public class Customer {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "account_number", nullable = false, unique = true, length = 32, updatable = false)
    private String accountNumber;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, unique = true, length = 254)
    private String email;

    @Column(nullable = false, length = 100)
    private String course;

    /** UG, PG, Diploma, ...; null for customers registered before course levels existed. */
    @Column(name = "course_level", length = 30)
    private String courseLevel;

    @Column(name = "mobile_number", nullable = false, unique = true, length = 16)
    private String mobileNumber;

    @Column(length = 100)
    private String state;

    @Column(length = 100)
    private String city;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Customer() {
    }

    public Customer(String accountNumber, String name, String email, String course, String courseLevel,
                    String mobileNumber, String state, String city, Instant createdAt) {
        this.accountNumber = accountNumber;
        this.name = name;
        this.email = email;
        this.course = course;
        this.courseLevel = courseLevel;
        this.mobileNumber = mobileNumber;
        this.state = state;
        this.city = city;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getAccountNumber() {
        return accountNumber;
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

    public String getCourseLevel() {
        return courseLevel;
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

    public Instant getCreatedAt() {
        return createdAt;
    }
}
