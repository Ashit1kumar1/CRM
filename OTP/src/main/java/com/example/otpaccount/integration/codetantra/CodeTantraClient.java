package com.example.otpaccount.integration.codetantra;

import com.example.otpaccount.config.CodeTantraProperties;
import java.net.URI;
import java.net.http.HttpClient;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/** Reads proctored exam results from the CodeTantra API configured under {@code app.codetantra}. */
@Component
public class CodeTantraClient {

    private static final Logger log = LogManager.getLogger(CodeTantraClient.class);

    private final CodeTantraProperties properties;
    private final CodeTantraResultMapper mapper;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;

    public CodeTantraClient(RestClient.Builder builder, CodeTantraProperties properties,
                            CodeTantraResultMapper mapper, ObjectMapper objectMapper) {
        this.properties = properties;
        this.mapper = mapper;
        this.objectMapper = objectMapper;
        HttpClient httpClient = HttpClient.newBuilder().connectTimeout(properties.timeout()).build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.timeout());
        this.restClient = builder.clone().requestFactory(requestFactory).build();
        if (properties.enabled() && !isConfigured()) {
            throw new IllegalStateException("app.codetantra.enabled=true needs app.codetantra.base-url "
                    + "(CODETANTRA_BASE_URL) and app.codetantra.auth.api-key (CODETANTRA_API_KEY)");
        }
    }

    private boolean isConfigured() {
        return StringUtils.hasText(properties.baseUrl()) && StringUtils.hasText(properties.auth().apiKey());
    }

    /**
     * Fetches every page of results changed since {@code since} and hands each page to {@code pageConsumer}.
     *
     * @return number of results fetched
     */
    public int fetchAll(Instant since, Consumer<List<CodeTantraResult>> pageConsumer) {
        requireConfigured();
        CodeTantraProperties.Paging paging = properties.paging();
        boolean paged = StringUtils.hasText(paging.pageParam());
        int total = 0;
        for (int i = 0; i < paging.maxPages(); i++) {
            int page = paging.firstPage() + i;
            List<JsonNode> items = mapper.items(get(since, paged ? page : null));
            List<CodeTantraResult> results = new ArrayList<>(items.size());
            for (JsonNode item : items) {
                mapper.map(item).ifPresent(results::add);
            }
            if (!results.isEmpty()) {
                pageConsumer.accept(results);
            }
            total += items.size();
            if (!paged || items.size() < paging.pageSize()) {
                return total;
            }
        }
        log.warn("Stopped CodeTantra sync after app.codetantra.paging.max-pages={} pages", paging.maxPages());
        return total;
    }

    /** The first page as CodeTantra sent it, to check {@code app.codetantra.mapping}. */
    public JsonNode firstPage(Instant since) {
        requireConfigured();
        boolean paged = StringUtils.hasText(properties.paging().pageParam());
        return get(since, paged ? properties.paging().firstPage() : null);
    }

    private JsonNode get(Instant since, Integer page) {
        URI uri = uri(since, page);
        try {
            String body = restClient.get()
                    .uri(uri)
                    .accept(MediaType.APPLICATION_JSON)
                    .headers(headers -> {
                        CodeTantraProperties.Auth auth = properties.auth();
                        String scheme = StringUtils.hasText(auth.scheme()) ? auth.scheme().trim() + " " : "";
                        headers.set(auth.header(), scheme + auth.apiKey());
                    })
                    .retrieve()
                    .body(String.class);
            if (!StringUtils.hasText(body)) {
                throw new CodeTantraException("CodeTantra returned an empty response for " + uri.getPath());
            }
            return objectMapper.readTree(body);
        } catch (RestClientResponseException e) {
            throw new CodeTantraException("CodeTantra returned HTTP " + e.getStatusCode().value() + " for "
                    + uri.getPath(), e);
        } catch (RestClientException e) {
            throw new CodeTantraException("Could not reach CodeTantra: " + e.getMessage(), e);
        } catch (JacksonException e) {
            throw new CodeTantraException("CodeTantra response is not JSON", e);
        }
    }

    private URI uri(Instant since, Integer page) {
        UriComponentsBuilder uri = UriComponentsBuilder.fromUriString(properties.baseUrl())
                .path(properties.resultsPath());
        properties.queryParams().forEach(uri::queryParam);
        if (StringUtils.hasText(properties.sinceParam()) && since != null) {
            uri.queryParam(properties.sinceParam(), since.toString());
        }
        if (page != null) {
            uri.queryParam(properties.paging().pageParam(), page);
            if (StringUtils.hasText(properties.paging().sizeParam())) {
                uri.queryParam(properties.paging().sizeParam(), properties.paging().pageSize());
            }
        }
        return uri.encode().build().toUri();
    }

    private void requireConfigured() {
        if (!isConfigured()) {
            throw new CodeTantraException(
                    "Set app.codetantra.base-url (CODETANTRA_BASE_URL) and app.codetantra.auth.api-key "
                            + "(CODETANTRA_API_KEY)");
        }
    }
}
