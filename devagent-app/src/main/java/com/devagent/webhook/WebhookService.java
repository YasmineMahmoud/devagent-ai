package com.devagent.webhook;

import com.devagent.config.WebhookSettings;
import com.devagent.security.WebhookSignatureValidator;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import java.io.IOException;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public final class WebhookService {

    private static final Logger log = LoggerFactory.getLogger(WebhookService.class);
    private static final String READY_LABEL = "ai-ready";

    private final WebhookSettings settings;
    private final WebhookSignatureValidator validator;
    private final WebhookRegistry registry;
    private final ObjectReader reader;

    public WebhookService(WebhookSettings settings, WebhookSignatureValidator validator,
                          WebhookRegistry registry, ObjectMapper mapper) {
        this.settings = settings;
        this.validator = validator;
        this.registry = registry;
        this.reader = mapper.reader()
                .with(JsonParser.Feature.STRICT_DUPLICATE_DETECTION)
                .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
    }

    public WebhookOutcome receive(String event, String delivery, String signature, byte[] body) {
        if (!settings.isConfigured()) {
            return WebhookOutcome.NOT_CONFIGURED;
        }
        if (!validator.isValid(body, signature, settings.secret())) {
            return WebhookOutcome.INVALID_SIGNATURE;
        }

        UUID id;
        try {
            id = UUID.fromString(delivery == null ? "" : delivery);
            if (!id.toString().equalsIgnoreCase(delivery)) {
                return WebhookOutcome.INVALID_EVENT;
            }
        } catch (IllegalArgumentException ex) {
            return WebhookOutcome.INVALID_EVENT;
        }

        if (event == null || event.isBlank()) {
            return WebhookOutcome.INVALID_EVENT;
        }
        if (!"issues".equals(event)) {
            return WebhookOutcome.IGNORED;
        }

        JsonNode payload;
        try {
            payload = reader.readTree(body);
        } catch (IOException ex) {
            return WebhookOutcome.INVALID_EVENT;
        }
        if (payload == null || !payload.isObject() || !payload.path("action").isTextual()) {
            return WebhookOutcome.INVALID_EVENT;
        }
        if (!"labeled".equals(payload.path("action").asText())) {
            return WebhookOutcome.IGNORED;
        }

        JsonNode name = payload.path("repository").path("full_name");
        if (!name.isTextual() || name.asText().isBlank()) {
            return WebhookOutcome.INVALID_EVENT;
        }
        if (!settings.fullName().equalsIgnoreCase(name.asText())) {
            return WebhookOutcome.REPOSITORY_NOT_ALLOWED;
        }

        JsonNode label = payload.path("label").path("name");
        if (!label.isTextual()) {
            return WebhookOutcome.INVALID_EVENT;
        }
        if (!READY_LABEL.equals(label.asText())) {
            return WebhookOutcome.IGNORED;
        }

        JsonNode issue = payload.path("issue");
        JsonNode number = issue.path("number");
        JsonNode state = issue.path("state");
        if (!number.isIntegralNumber() || !number.canConvertToLong() || number.longValue() <= 0
                || !state.isTextual()) {
            return WebhookOutcome.INVALID_EVENT;
        }
        if (!"open".equals(state.asText()) || issue.has("pull_request")) {
            return WebhookOutcome.IGNORED;
        }

        // Only register the trigger. Phase 3 will fetch the issue from GitHub.
        WebhookOutcome result = registry.register(id, number.longValue());
        if (result == WebhookOutcome.ACCEPTED) {
            log.info("GitHub issue trigger accepted: repository={}, issue={}, delivery={}",
                    settings.fullName(), number.longValue(), id);
        }
        return result;
    }
}
