package com.example.otpaccount.web;

import com.example.otpaccount.config.CodeTantraProperties;
import com.example.otpaccount.config.OpenApiConfig;
import com.example.otpaccount.domain.IntegrationSyncState;
import com.example.otpaccount.domain.MatchStatus;
import com.example.otpaccount.dto.AdminExamResultResponse;
import com.example.otpaccount.exception.ApiException;
import com.example.otpaccount.integration.codetantra.CodeTantraClient;
import com.example.otpaccount.integration.codetantra.CodeTantraException;
import com.example.otpaccount.integration.codetantra.CodeTantraResult;
import com.example.otpaccount.integration.codetantra.CodeTantraResultMapper;
import com.example.otpaccount.integration.codetantra.ExamResultSyncService;
import com.example.otpaccount.repository.ExamResultRepository;
import com.example.otpaccount.repository.IntegrationSyncStateRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/admin")
@Tag(name = "Admin: CodeTantra exam results",
        description = "Import proctored exam results from CodeTantra (X-Admin-Api-Key header required)")
@SecurityRequirement(name = OpenApiConfig.ADMIN_API_KEY)
public class AdminExamResultController {

    private final CodeTantraProperties properties;
    private final ExamResultSyncService syncService;
    private final CodeTantraClient client;
    private final CodeTantraResultMapper mapper;
    private final ExamResultRepository results;
    private final IntegrationSyncStateRepository syncStates;

    public AdminExamResultController(CodeTantraProperties properties, ExamResultSyncService syncService,
                                     CodeTantraClient client, CodeTantraResultMapper mapper,
                                     ExamResultRepository results, IntegrationSyncStateRepository syncStates) {
        this.properties = properties;
        this.syncService = syncService;
        this.client = client;
        this.mapper = mapper;
        this.results = results;
        this.syncStates = syncStates;
    }

    @PostMapping("/codetantra/sync")
    @Operation(summary = "Sync now", description = "Imports results changed since the last successful sync.")
    @ApiResponse(responseCode = "200", description = "Sync report")
    @ApiResponse(responseCode = "409", description = "Integration disabled or a sync is already running")
    @ApiResponse(responseCode = "502", description = "CodeTantra could not be read")
    public ExamResultSyncService.SyncReport sync() {
        try {
            return syncService.sync();
        } catch (IllegalStateException e) {
            throw ApiException.conflict(e.getMessage());
        } catch (CodeTantraException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, e.getMessage(), e);
        }
    }

    @GetMapping("/codetantra/status")
    @Operation(summary = "Sync status", description = "Last sync outcome and imported result counts.")
    public SyncStatus status() {
        Optional<IntegrationSyncState> state = syncStates.findById(ExamResultSyncService.SOURCE);
        Map<MatchStatus, Long> counts = new EnumMap<>(MatchStatus.class);
        for (MatchStatus status : MatchStatus.values()) {
            counts.put(status, 0L);
        }
        results.countByMatchStatus().forEach(c -> counts.put(c.getStatus(), c.getTotal()));
        return new SyncStatus(properties.enabled(),
                StringUtils.hasText(properties.baseUrl()) && StringUtils.hasText(properties.auth().apiKey()),
                syncService.isRunning(),
                state.map(IntegrationSyncState::getLastRunAt).orElse(null),
                state.map(IntegrationSyncState::getLastSuccessAt).orElse(null),
                state.map(IntegrationSyncState::getLastStatus).orElse(null),
                state.map(IntegrationSyncState::getLastError).orElse(null),
                state.map(IntegrationSyncState::getLastFetched).orElse(null),
                state.map(IntegrationSyncState::getWatermark).orElse(null),
                counts);
    }

    @GetMapping("/codetantra/preview")
    @Operation(summary = "Preview the field mapping",
            description = "Reads the first page from CodeTantra without saving anything and shows how the first "
                    + "results map, plus the first raw result, to tune app.codetantra.mapping. Works while the "
                    + "integration is still disabled.")
    @ApiResponse(responseCode = "502", description = "CodeTantra could not be read or the mapping is wrong")
    public Preview preview() {
        try {
            JsonNode page = client.firstPage(properties.initialSince());
            List<JsonNode> items = mapper.items(page);
            List<CodeTantraResult> mapped = items.stream().limit(5)
                    .map(mapper::map).flatMap(Optional::stream).toList();
            return new Preview(items.size(), mapped, items.isEmpty() ? page : items.getFirst());
        } catch (CodeTantraException e) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, e.getMessage(), e);
        }
    }

    @GetMapping("/exam-results")
    @Transactional(readOnly = true)
    @Operation(summary = "Imported exam results",
            description = "Latest 500 results, optionally only those with the given match status (e.g. MISMATCH "
                    + "or NOT_FOUND to review).")
    public List<AdminExamResultResponse> examResults(@RequestParam(required = false) MatchStatus status) {
        return (status == null ? results.findTop500ByOrderByIdDesc()
                : results.findTop500ByMatchStatusOrderByIdDesc(status)).stream()
                .map(AdminExamResultResponse::from)
                .toList();
    }

    public record SyncStatus(boolean enabled, boolean configured, boolean running, Instant lastRunAt,
                             Instant lastSuccessAt, String lastStatus, String lastError, Integer lastFetched,
                             Instant watermark, Map<MatchStatus, Long> results) {
    }

    /**
     * @param itemCount results on the first page
     * @param mapped    up to 5 of them after applying the mapping
     * @param rawSample the first raw result, or the whole response when no results were found at mapping.items
     */
    public record Preview(int itemCount, List<CodeTantraResult> mapped, JsonNode rawSample) {
    }
}
