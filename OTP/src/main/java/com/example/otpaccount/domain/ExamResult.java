package com.example.otpaccount.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Lob;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.math.BigDecimal;
import java.time.Instant;

/** A proctored exam result imported from an external exam platform (CodeTantra). */
@Entity
@Table(name = "exam_results",
        uniqueConstraints = @UniqueConstraint(name = "uk_exam_results_source_external_id",
                columnNames = {"source", "external_id"}),
        indexes = {
                @Index(name = "ix_exam_results_customer", columnList = "customer_id"),
                @Index(name = "ix_exam_results_match_status", columnList = "match_status")
        })
public class ExamResult {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 20, updatable = false)
    private String source;

    @Column(name = "external_id", nullable = false, length = 200, updatable = false)
    private String externalId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "customer_id")
    private Customer customer;

    @Enumerated(EnumType.STRING)
    @Column(name = "match_status", nullable = false, length = 20)
    private MatchStatus matchStatus;

    @Column(length = 254)
    private String email;

    @Column(name = "mobile_number", length = 20)
    private String mobileNumber;

    @Column(name = "exam_id", length = 100)
    private String examId;

    @Column(name = "exam_name", length = 200)
    private String examName;

    @Column(precision = 10, scale = 2)
    private BigDecimal score;

    @Column(name = "max_score", precision = 10, scale = 2)
    private BigDecimal maxScore;

    @Column(length = 50)
    private String result;

    @Column(name = "proctoring_status", length = 50)
    private String proctoringStatus;

    private Integer violations;

    @Column(name = "attempted_at")
    private Instant attemptedAt;

    @Column(name = "synced_at", nullable = false)
    private Instant syncedAt;

    /** The result as CodeTantra sent it, to check the field mapping. */
    @Lob
    @Column(name = "raw_json")
    private String rawJson;

    protected ExamResult() {
    }

    public ExamResult(String source, String externalId) {
        this.source = source;
        this.externalId = externalId;
    }

    public void update(Customer customer, MatchStatus matchStatus, String email, String mobileNumber, String examId,
                       String examName, BigDecimal score, BigDecimal maxScore, String result,
                       String proctoringStatus, Integer violations, Instant attemptedAt, String rawJson,
                       Instant syncedAt) {
        this.email = email;
        this.mobileNumber = mobileNumber;
        this.examId = examId;
        this.examName = examName;
        this.score = score;
        this.maxScore = maxScore;
        this.result = result;
        this.proctoringStatus = proctoringStatus;
        this.violations = violations;
        this.attemptedAt = attemptedAt;
        this.rawJson = rawJson;
        this.syncedAt = syncedAt;
        link(customer, matchStatus);
    }

    public void link(Customer customer, MatchStatus matchStatus) {
        this.customer = customer;
        this.matchStatus = matchStatus;
    }

    public Long getId() {
        return id;
    }

    public String getSource() {
        return source;
    }

    public String getExternalId() {
        return externalId;
    }

    public Customer getCustomer() {
        return customer;
    }

    public MatchStatus getMatchStatus() {
        return matchStatus;
    }

    public String getEmail() {
        return email;
    }

    public String getMobileNumber() {
        return mobileNumber;
    }

    public String getExamId() {
        return examId;
    }

    public String getExamName() {
        return examName;
    }

    public BigDecimal getScore() {
        return score;
    }

    public BigDecimal getMaxScore() {
        return maxScore;
    }

    public String getResult() {
        return result;
    }

    public String getProctoringStatus() {
        return proctoringStatus;
    }

    public Integer getViolations() {
        return violations;
    }

    public Instant getAttemptedAt() {
        return attemptedAt;
    }

    public Instant getSyncedAt() {
        return syncedAt;
    }

    public String getRawJson() {
        return rawJson;
    }
}
