package com.example.otpaccount.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

/**
 * Last sequence number handed out for one application number prefix (state + city + course level + course + academic year).
 */
@Entity
@Table(name = "application_sequences")
public class ApplicationSequence implements Persistable<String> {

    @Id
    @Column(length = 24)
    private String prefix;

    @Column(name = "last_number", nullable = false)
    private long lastNumber;

    @Transient
    private boolean isNew;

    protected ApplicationSequence() {
    }

    public static ApplicationSequence start(String prefix) {
        ApplicationSequence sequence = new ApplicationSequence();
        sequence.prefix = prefix;
        sequence.isNew = true;
        return sequence;
    }

    public long next() {
        return ++lastNumber;
    }

    @Override
    public String getId() {
        return prefix;
    }

    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostLoad
    @PostPersist
    void markNotNew() {
        isNew = false;
    }
}
