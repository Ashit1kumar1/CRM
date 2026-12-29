package com.example.otpaccount.integration.codetantra;

import com.example.otpaccount.config.CodeTantraProperties;
import com.example.otpaccount.domain.ExamResult;
import com.example.otpaccount.domain.IntegrationSyncState;
import com.example.otpaccount.domain.MatchStatus;
import com.example.otpaccount.repository.ExamResultRepository;
import com.example.otpaccount.repository.IntegrationSyncStateRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Imports proctored exam results from CodeTantra into {@code exam_results} and links them to registered students.
 * Runs every {@code app.codetantra.sync-interval} when enabled, and on demand from the admin API. Each sync asks
 * only for results changed since the previous successful sync; re-imported results are updated, not duplicated.
 */
@Service
public class ExamResultSyncService {

    public static final String SOURCE = "CODETANTRA";
    private static final Logger log = LogManager.getLogger(ExamResultSyncService.class);

    private final CodeTantraProperties properties;
    private final CodeTantraClient client;
    private final StudentMatcher matcher;
    private final ExamResultRepository results;
    private final IntegrationSyncStateRepository syncStates;
    private final TransactionTemplate transactions;
    private final Clock clock;
    private final AtomicBoolean running = new AtomicBoolean();

    public ExamResultSyncService(CodeTantraProperties properties, CodeTantraClient client, StudentMatcher matcher,
                                 ExamResultRepository results, IntegrationSyncStateRepository syncStates,
                                 TransactionTemplate transactions, Clock clock) {
        this.properties = properties;
        this.client = client;
        this.matcher = matcher;
        this.results = results;
        this.syncStates = syncStates;
        this.transactions = transactions;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.codetantra.sync-interval:PT30M}",
            initialDelayString = "${app.codetantra.initial-delay:PT1M}")
    void scheduledSync() {
        if (!properties.enabled() || running.get()) {
            return;
        }
        try {
            SyncReport report = sync();
            log.info("CodeTantra sync: {}", report);
        } catch (RuntimeException e) {
            log.error("CodeTantra sync failed: {}", e.getMessage());
        }
    }

    /**
     * @throws IllegalStateException if the integration is disabled or a sync is already running
     * @throws CodeTantraException   if CodeTantra could not be read (already-saved pages are kept)
     */
    public SyncReport sync() {
        if (!properties.enabled()) {
            throw new IllegalStateException("CodeTantra integration is disabled (app.codetantra.enabled=false)");
        }
        if (!running.compareAndSet(false, true)) {
            throw new IllegalStateException("A CodeTantra sync is already running");
        }
        Instant startedAt = clock.instant();
        try {
            IntegrationSyncState state = syncStates.findById(SOURCE).orElseGet(() -> new IntegrationSyncState(SOURCE));
            Instant since = state.getWatermark() == null
                    ? properties.initialSince()
                    : state.getWatermark().minus(properties.sinceOverlap());
            Map<MatchStatus, Integer> counts = new EnumMap<>(MatchStatus.class);
            int[] created = {0};
            int fetched;
            try {
                fetched = client.fetchAll(since, page -> transactions.executeWithoutResult(
                        tx -> page.forEach(result -> {
                            MatchStatus status = upsert(result, startedAt, created);
                            counts.merge(status, 1, Integer::sum);
                        })));
            } catch (RuntimeException e) {
                transactions.executeWithoutResult(tx -> {
                    state.failed(startedAt, e.getMessage());
                    syncStates.save(state);
                });
                throw e;
            }
            int relinked = transactions.execute(tx -> relinkUnmatched());
            Instant finishedAt = clock.instant();
            transactions.executeWithoutResult(tx -> {
                state.succeeded(startedAt, finishedAt, fetched);
                syncStates.save(state);
            });
            return new SyncReport(since, startedAt, finishedAt, fetched, created[0],
                    counts.getOrDefault(MatchStatus.MATCHED, 0), counts.getOrDefault(MatchStatus.NOT_FOUND, 0),
                    counts.getOrDefault(MatchStatus.MISMATCH, 0), relinked);
        } finally {
            running.set(false);
        }
    }

    public boolean isRunning() {
        return running.get();
    }

    private MatchStatus upsert(CodeTantraResult result, Instant syncedAt, int[] created) {
        StudentMatcher.Match match = matcher.match(result.email(), result.mobileNumber());
        ExamResult entity = results.findBySourceAndExternalId(SOURCE, result.externalId())
                .orElseGet(() -> {
                    created[0]++;
                    return new ExamResult(SOURCE, result.externalId());
                });
        entity.update(match.customer(), match.status(), result.email(), result.mobileNumber(), result.examId(),
                result.examName(), result.score(), result.maxScore(), result.result(), result.proctoringStatus(),
                result.violations(), result.attemptedAt(), result.rawJson(), syncedAt);
        results.save(entity);
        return match.status();
    }

    /** Students who register after their exam result arrived get linked on the next sync. */
    private int relinkUnmatched() {
        List<ExamResult> unmatched = results.findByMatchStatusNot(MatchStatus.MATCHED);
        int relinked = 0;
        for (ExamResult result : unmatched) {
            StudentMatcher.Match match = matcher.match(result.getEmail(), result.getMobileNumber());
            if (match.status() != result.getMatchStatus()) {
                result.link(match.customer(), match.status());
                if (match.status() == MatchStatus.MATCHED) {
                    relinked++;
                }
            }
        }
        return relinked;
    }

    /**
     * @param fetched  results read from CodeTantra
     * @param created  results not seen before (the rest were updated)
     * @param relinked earlier unmatched results now linked to a student who registered since
     */
    public record SyncReport(Instant since, Instant startedAt, Instant finishedAt, int fetched, int created,
                             int matched, int notFound, int mismatched, int relinked) {
    }
}
