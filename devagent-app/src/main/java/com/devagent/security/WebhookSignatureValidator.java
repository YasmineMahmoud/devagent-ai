package com.devagent.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Component;

@Component
public final class WebhookSignatureValidator {

    public boolean isValid(byte[] payload, String header, String secret) {
        if (header == null || !header.matches("sha256=[0-9a-fA-F]{64}")
                || secret == null || secret.isBlank()) {
            return false;
        }

        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] expected = mac.doFinal(payload);
            byte[] received = HexFormat.of().parseHex(header.substring(7));
            return MessageDigest.isEqual(expected, received);
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Webhook signature verification unavailable", ex);
        }
    }
}
