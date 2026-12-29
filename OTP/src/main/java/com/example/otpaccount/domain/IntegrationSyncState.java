package com.example.otpaccount.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/** Progress of a scheduled import from an external system, e.g. CodeTantra. */
@Entity
@Table(name = "integration_sync_state")
public class IntegrationSyncState {

    public static final String SUCCESS = "SUCCESS";
    public static final String FAILED = "FAILED";

    @Id
    @Column(length = 40)
    private String name;

    /** Start time of the last successful sync: the next sync asks for results changed since then. */
    private Instant watermark;

    @Column(name = "last_run_at")
    private Instant lastRunAt;

    @Column(name = "last_success_at")
    private Instant lastSuccessAt;

    @Column(name = "last_status", length = 20)
    private String lastStatus;

    @Column(name = "last_error", length = 500)
    private String lastError;

    @Column(name = "last_fetched")
    private Integer lastFetched;

    protected IntegrationSyncState() {
    }

    public IntegrationSyncState(String name) {
        this.name = name;
    }

    public void succeeded(Instant startedAt, Instant finishedAt, int fetched) {
        watermark = startedAt;
        lastRunAt = startedAt;
        lastSuccessAt = finishedAt;
        lastStatus = SUCCESS;
        lastError = null;
        lastFetched = fetched;
    }

    public void failed(Instant startedAt, String error) {
        lastRunAt = startedAt;
        lastStatus = FAILED;
        lastError = error == null || error.length() <= 500 ? error : error.substring(0, 500);
    }

    public String getName() {
        return name;
    }

    public Instant getWatermark() {
        return watermark;
    }

    public Instant getLastRunAt() {
        return lastRunAt;
    }

    public Instant getLastSuccessAt() {
        return lastSuccessAt;
    }

    public String getLastStatus() {
        return lastStatus;
    }

    public String getLastError() {
        return lastError;
    }

    public Integer getLastFetched() {
        return lastFetched;
    }
}
