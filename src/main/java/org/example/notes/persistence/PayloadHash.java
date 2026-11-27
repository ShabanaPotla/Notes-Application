package org.example.notes.persistence;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.example.notes.model.NoteInput;

/**
 * SHA-256 over {@code len(title) ":" title len(description) ":" description} (UTF-8 byte lengths),
 * as lowercase hex. The length prefixes make ("a\nb","c") and ("a","b\nc") differ.
 */
final class PayloadHash {

    private PayloadHash() {
    }

    static String of(NoteInput input) {
        byte[] title = input.title().getBytes(StandardCharsets.UTF_8);
        byte[] description = input.description().getBytes(StandardCharsets.UTF_8);
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            digest.update((title.length + ":").getBytes(StandardCharsets.US_ASCII));
            digest.update(title);
            digest.update((description.length + ":").getBytes(StandardCharsets.US_ASCII));
            digest.update(description);
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }
}
