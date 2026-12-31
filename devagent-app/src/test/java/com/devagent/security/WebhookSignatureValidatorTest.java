package com.devagent.security;

import static org.junit.jupiter.api.Assertions.*;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class WebhookSignatureValidatorTest {

    private final WebhookSignatureValidator validator = new WebhookSignatureValidator();

    @Test
    void acceptsGitHubPublishedExample() {
        assertTrue(validator.isValid("Hello, World!".getBytes(StandardCharsets.UTF_8),
                "sha256=757107ea0eb2509fc211221cce984b8a37570b6d7586c22c46f4379c8b043e17",
                "It's a Secret to Everybody"));
    }

    @Test
    void rejectsModifiedBody() {
        assertFalse(validator.isValid("Hello, World! ".getBytes(StandardCharsets.UTF_8),
                "sha256=757107ea0eb2509fc211221cce984b8a37570b6d7586c22c46f4379c8b043e17",
                "It's a Secret to Everybody"));
    }

    @Test
    void rejectsMissingAndMalformedSignatures() {
        byte[] body = new byte[0];
        assertFalse(validator.isValid(body, null, "test"));
        assertFalse(validator.isValid(body, "sha1=abcd", "test"));
        assertFalse(validator.isValid(body, "sha256=abcd", "test"));
        assertFalse(validator.isValid(body, "sha256=" + "a".repeat(64), ""));
    }
}
