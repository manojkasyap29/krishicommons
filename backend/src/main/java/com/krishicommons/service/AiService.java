package com.krishicommons.service;

import com.krishicommons.common.ApiException;
import com.krishicommons.domain.Profile;
import com.krishicommons.dto.Dtos;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.net.http.HttpClient;
import java.time.Duration;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Thin proxy to the Python AI service.
 *
 * The browser never calls the AI service directly, for three reasons: it keeps one
 * origin and one auth story, it lets the asker's own district and language be filled
 * in from their profile rather than trusted from the client, and it means the AI
 * service does not need to be reachable from the internet at all.
 *
 * Deliberately a proxy and not a reimplementation. The region filter, the common key
 * and the ranking live in one place — duplicating any of that here would eventually
 * mean the API and the evaluation harness disagree about what the system does.
 */
@Service
public class AiService {

    private static final Logger log = LoggerFactory.getLogger(AiService.class);

    private final AuthService auth;
    private final RestClient.Builder builder;
    private final String baseUrl;
    private final boolean enabled;

    /**
     * Built on first use, not in the constructor. Creating the client opens resources,
     * and doing that while the context is still starting makes every test that loads
     * the application context depend on the AI service being reachable — which it is
     * not, in CI or on a machine that has not started it.
     */
    private volatile RestClient client;

    /**
     * Takes Spring Boot's own builder rather than calling {@code RestClient.builder()},
     * so this client serialises with the same converters as the rest of the API instead
     * of a separately-configured mapper that can drift from it.
     */
    public AiService(AuthService auth, RestClient.Builder builder,
                     @Value("${krishi.ai.base-url:http://localhost:8100}") String baseUrl,
                     @Value("${krishi.ai.enabled:true}") boolean enabled) {
        this.auth = auth;
        this.builder = builder;
        this.baseUrl = baseUrl;
        this.enabled = enabled;
    }

    private RestClient client() {
        RestClient existing = client;
        if (existing != null) return existing;
        synchronized (this) {
            if (client == null) {
                client = builder.clone()
                        .baseUrl(baseUrl)
                        .requestFactory(httpRequestFactory())
                        .build();
            }
            return client;
        }
    }

    /**
     * Pinned to HTTP/1.1.
     *
     * The JDK client negotiates HTTP/2 by default, which means every request carries an
     * upgrade header. Uvicorn does not speak h2c, so it declined each one and logged a
     * warning — harmless, but it filled the service's log with noise that looked like a
     * fault and hid anything that was one. There is nothing to gain from HTTP/2 over a
     * loopback connection to a single local service.
     */
    private static ClientHttpRequestFactory httpRequestFactory() {
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(
                HttpClient.newBuilder()
                        .version(HttpClient.Version.HTTP_1_1)
                        .connectTimeout(Duration.ofSeconds(5))
                        .build());
        factory.setReadTimeout(Duration.ofSeconds(120));
        return factory;
    }

    /**
     * Ask a question. Location and language default to the signed-in profile's own,
     * which is both better data and one less thing for the client to get wrong.
     */
    public Map<String, Object> ask(Dtos.AskRequest request) {
        if (!enabled) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "ai_disabled",
                    "The answering service is turned off on this deployment.");
        }

        Profile profile = auth.currentProfileOrNull();

        /*
         * Every optional field is blanked to null before it leaves here.
         *
         * An empty string is not a missing value to the answering service: "" is a
         * string it will try to parse, and for a date that is a validation error, not
         * an absent sowing date. A form field the asker touched and cleared, or any
         * caller that sends "" rather than omitting the key, produced a failed question
         * where the correct behaviour is simply to answer without that detail. The
         * asker gave less information; that is not an error.
         */
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("question", request.question());
        body.put("state", firstNonBlank(request.state(),
                profile == null ? null : profile.state));
        body.put("district", firstNonBlank(request.district(),
                profile == null ? null : profile.district));
        body.put("crop", blankToNull(request.crop()));
        body.put("sown_on", blankToNull(request.sownOn()));
        body.put("language", firstNonBlank(request.language(),
                profile == null ? null : profile.primaryLanguage));
        body.put("limit", request.limit() == null ? 6 : Math.min(20, Math.max(1, request.limit())));
        body.put("generate_answer", request.generateAnswer() == null || request.generateAnswer());
        // The variant is fixed for ordinary callers: the ablation variants exist for the
        // evaluation harness and would otherwise be a way to ask the system to skip the
        // regional filter, which is the one thing it must not do for a real farmer.
        body.put("variant", "hybrid_filtered");

        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = client().post()
                    .uri("/ask")
                    .body(body)
                    .retrieve()
                    .body(Map.class);
            return response == null ? Map.of() : response;
        } catch (RestClientResponseException exc) {
            /*
             * The service answered, and said no. Reporting that as "not reachable" sent
             * anyone debugging it to check a service that was running perfectly well,
             * which is worse than no message at all.
             */
            log.warn("Answering service rejected a question: {} {}",
                    exc.getStatusCode(), exc.getResponseBodyAsString());
            throw new ApiException(HttpStatus.BAD_GATEWAY, "ai_rejected",
                    "The answering service could not use that question. "
                            + "Check the crop name and the sowing date, then try again.");
        } catch (Exception exc) {
            log.warn("Answering service unreachable at {}: {}", baseUrl, exc.toString());
            throw new ApiException(HttpStatus.BAD_GATEWAY, "ai_unavailable",
                    "The answering service is not reachable. Start it with: "
                            + "uvicorn ai_service.main:app --port 8100");
        }
    }

    /** Health of the answering service, so the UI can say so rather than just failing. */
    public Map<String, Object> health() {
        if (!enabled) {
            return Map.of("status", "disabled");
        }
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = client().get()
                    .uri("/health")
                    .retrieve()
                    .body(Map.class);
            return response == null ? Map.of("status", "unknown") : response;
        } catch (Exception exc) {
            return Map.of("status", "unreachable", "detail", exc.getMessage());
        }
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private static String firstNonBlank(String preferred, String fallback) {
        if (preferred != null && !preferred.isBlank()) return preferred.trim();
        return (fallback == null || fallback.isBlank()) ? null : fallback;
    }

    /** Unused but kept explicit: the proxy has no business holding a long timeout. */
    static final Duration TIMEOUT = Duration.ofSeconds(60);
}
