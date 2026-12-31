package com.devagent.api;

import com.devagent.webhook.WebhookOutcome;
import com.devagent.webhook.WebhookService;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.util.Locale;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
public final class WebhookController {

    private static final int MAX_BODY_BYTES = 1024 * 1024;
    private final WebhookService service;

    public WebhookController(WebhookService service) {
        this.service = service;
    }

    @PostMapping(value = "/webhook/github", consumes = MediaType.APPLICATION_JSON_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, String>> receive(
            @RequestHeader(value = "X-GitHub-Event", required = false) String event,
            @RequestHeader(value = "X-GitHub-Delivery", required = false) String delivery,
            @RequestHeader(value = "X-Hub-Signature-256", required = false) String signature,
            HttpServletRequest request) throws IOException {

        if (request.getContentLengthLong() > MAX_BODY_BYTES) {
            return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                    .body(Map.of("status", "payload_too_large"));
        }

        // Preserve exact request bytes for HMAC, with a limit even for chunked requests.
        byte[] body = request.getInputStream().readNBytes(MAX_BODY_BYTES + 1);
        if (body.length > MAX_BODY_BYTES) {
            return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE)
                    .body(Map.of("status", "payload_too_large"));
        }

        WebhookOutcome result = service.receive(event, delivery, signature, body);
        HttpStatus status = switch (result) {
            case ACCEPTED -> HttpStatus.ACCEPTED;
            case DUPLICATE, IGNORED -> HttpStatus.OK;
            case INVALID_SIGNATURE -> HttpStatus.UNAUTHORIZED;
            case INVALID_EVENT -> HttpStatus.BAD_REQUEST;
            case REPOSITORY_NOT_ALLOWED -> HttpStatus.FORBIDDEN;
            case NOT_CONFIGURED, CAPACITY_REACHED -> HttpStatus.SERVICE_UNAVAILABLE;
        };
        return ResponseEntity.status(status)
                .body(Map.of("status", result.name().toLowerCase(Locale.ROOT)));
    }
}
