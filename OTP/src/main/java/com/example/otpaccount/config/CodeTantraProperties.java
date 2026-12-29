package com.example.otpaccount.config;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Connection to the CodeTantra proctored-exam results API. CodeTantra does not publish its API, so the endpoint,
 * authentication, paging and the JSON field locations are all configurable: fill them in from the API documentation
 * CodeTantra gives your institution. Field locations are JSON Pointers (RFC 6901), e.g. {@code /student/email}.
 *
 * @param enabled         turn the integration (scheduled sync, admin sync/preview) on
 * @param baseUrl         e.g. https://yourcollege.codetantra.com
 * @param resultsPath     path of the results endpoint, appended to the base URL
 * @param sinceParam      query parameter for "results changed since" (ISO-8601 instant); blank = always fetch all
 * @param initialSince    value sent on the very first sync
 * @param sinceOverlap    each sync asks for results since the previous sync start minus this, so none are missed
 * @param queryParams     extra fixed query parameters, e.g. an institute or exam-type id
 * @param timeout         connect and read timeout per request
 * @param defaultCountryCode added to 10-digit mobile numbers from CodeTantra before matching students
 * @param timeZone        zone for date-times that CodeTantra sends without an offset
 */
@ConfigurationProperties(prefix = "app.codetantra")
public record CodeTantraProperties(
        @DefaultValue("false") boolean enabled,
        String baseUrl,
        @DefaultValue("/api/v1/proctored-exams/results") String resultsPath,
        @DefaultValue Auth auth,
        @DefaultValue Paging paging,
        @DefaultValue("updatedSince") String sinceParam,
        @DefaultValue("2020-01-01T00:00:00Z") Instant initialSince,
        @DefaultValue("5m") Duration sinceOverlap,
        Map<String, String> queryParams,
        @DefaultValue("30s") Duration timeout,
        @DefaultValue("+91") String defaultCountryCode,
        @DefaultValue("Asia/Kolkata") ZoneId timeZone,
        @DefaultValue Mapping mapping) {

    public CodeTantraProperties {
        queryParams = queryParams == null ? Map.of() : Map.copyOf(queryParams);
    }

    /**
     * Sent as {@code header: scheme apiKey}, e.g. {@code Authorization: Bearer xyz}; leave the scheme blank for
     * headers such as {@code X-API-Key: xyz}.
     */
    public record Auth(@DefaultValue("Authorization") String header, @DefaultValue("Bearer") String scheme,
                       String apiKey) {

        @Override
        public String toString() {
            return "Auth[header=" + header + ", scheme=" + scheme + ", apiKey=" + (apiKey == null ? null : "***") + "]";
        }
    }

    /**
     * Page-number paging. Fetching stops at the first page with fewer than {@code pageSize} items. A blank
     * {@code pageParam} means the endpoint is not paged (one request).
     */
    public record Paging(@DefaultValue("page") String pageParam, @DefaultValue("size") String sizeParam,
                         @DefaultValue("1") int firstPage, @DefaultValue("100") int pageSize,
                         @DefaultValue("1000") int maxPages) {
    }

    /**
     * JSON Pointers into the response. {@code items} points at the array of results ("" when the response itself
     * is the array); the others are relative to one result.
     */
    public record Mapping(
            @DefaultValue("/data") String items,
            @DefaultValue("/attemptId") String externalId,
            @DefaultValue("/student/email") String email,
            @DefaultValue("/student/mobile") String mobile,
            @DefaultValue("/exam/id") String examId,
            @DefaultValue("/exam/name") String examName,
            @DefaultValue("/score") String score,
            @DefaultValue("/maxScore") String maxScore,
            @DefaultValue("/result") String result,
            @DefaultValue("/proctoring/status") String proctoringStatus,
            @DefaultValue("/proctoring/violationCount") String violations,
            @DefaultValue("/submittedAt") String attemptedAt) {
    }
}
