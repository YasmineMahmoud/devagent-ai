package com.devagent.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.nio.charset.StandardCharsets;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1",
        "devagent.github.webhook-secret=local-test-secret",
        "devagent.github.repository-owner=test-owner",
        "devagent.github.repository-name=test-repo"
})
class WebhookEndpointTest {

    private static final String SECRET = "local-test-secret";
    @Autowired private TestRestTemplate client;

    @Test void acceptsLabeledIssueAndRejectsDuplicateDeliveryAndIssue() throws Exception {
        String id = UUID.randomUUID().toString();
        String body = issue(10, "ai-ready", "test-owner/test-repo");
        check(post(body, "issues", id, sign(body)), HttpStatus.ACCEPTED, "accepted");
        check(post(body, "issues", id, sign(body)), HttpStatus.OK, "duplicate");
        check(post(body, "issues", UUID.randomUUID().toString(), sign(body)), HttpStatus.OK, "duplicate");
    }

    @Test void rejectsWrongSignature() throws Exception {
        String body = issue(11, "ai-ready", "test-owner/test-repo");
        check(post(body, "issues", UUID.randomUUID().toString(), sign(body + " ")),
                HttpStatus.UNAUTHORIZED, "invalid_signature");
        check(post(body, "issues", UUID.randomUUID().toString(), null),
                HttpStatus.UNAUTHORIZED, "invalid_signature");
    }

    @Test void ignoresUnrelatedLabelActionAndPing() throws Exception {
        check(postSigned(issue(12, "documentation", "test-owner/test-repo"), "issues"),
                HttpStatus.OK, "ignored");
        check(postSigned(issue(12, "ai-ready", "test-owner/test-repo").replace("labeled", "opened"), "issues"),
                HttpStatus.OK, "ignored");
        check(postSigned("{}", "ping"), HttpStatus.OK, "ignored");
    }

    @Test void rejectsUnapprovedRepository() throws Exception {
        check(postSigned(issue(13, "ai-ready", "other-owner/test-repo"), "issues"),
                HttpStatus.FORBIDDEN, "repository_not_allowed");
    }

    @Test void rejectsMalformedPayloadAndDelivery() throws Exception {
        check(postSigned("{", "issues"), HttpStatus.BAD_REQUEST, "invalid_event");
        check(postSigned("{} {}", "issues"), HttpStatus.BAD_REQUEST, "invalid_event");
        check(postSigned(issue(0, "ai-ready", "test-owner/test-repo"), "issues"),
                HttpStatus.BAD_REQUEST, "invalid_event");
        String body = issue(14, "ai-ready", "test-owner/test-repo");
        check(post(body, "issues", "not-a-uuid", sign(body)), HttpStatus.BAD_REQUEST, "invalid_event");
        check(postSigned(body.replace("\"action\":\"labeled\"", "\"action\":\"opened\",\"action\":\"labeled\""),
                "issues"), HttpStatus.BAD_REQUEST, "invalid_event");
    }

    @Test void ignoresClosedIssuesAndPullRequests() throws Exception {
        String body = issue(15, "ai-ready", "test-owner/test-repo");
        check(postSigned(body.replace("\"open\"", "\"closed\""), "issues"), HttpStatus.OK, "ignored");
        check(postSigned(body.replace("\"number\":15", "\"pull_request\":{},\"number\":15"), "issues"),
                HttpStatus.OK, "ignored");
    }

    @Test void rejectsOversizedBody() throws Exception {
        String body = "x".repeat(1024 * 1024 + 1);
        check(postSigned(body, "issues"), HttpStatus.PAYLOAD_TOO_LARGE, "payload_too_large");
    }

    private static String issue(long number, String label, String repo) {
        return """
                {"action":"labeled","repository":{"full_name":"%s"},"label":{"name":"%s"},"issue":{"number":%d,"state":"open"}}
                """.formatted(repo, label, number);
    }

    private ResponseEntity<Map> postSigned(String body, String event) throws Exception {
        return post(body, event, UUID.randomUUID().toString(), sign(body));
    }

    private ResponseEntity<Map> post(String body, String event, String delivery, String signature) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-GitHub-Event", event);
        headers.set("X-GitHub-Delivery", delivery);
        if (signature != null) headers.set("X-Hub-Signature-256", signature);
        return client.postForEntity("/webhook/github",
                new HttpEntity<>(body.getBytes(StandardCharsets.UTF_8), headers), Map.class);
    }

    private static String sign(String body) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return "sha256=" + HexFormat.of().formatHex(mac.doFinal(body.getBytes(StandardCharsets.UTF_8)));
    }

    private static void check(ResponseEntity<Map> response, HttpStatus status, String result) {
        assertEquals(status, response.getStatusCode());
        assertEquals(Map.of("status", result), response.getBody());
    }
}
