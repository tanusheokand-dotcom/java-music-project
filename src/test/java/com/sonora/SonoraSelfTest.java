package com.sonora;

import com.sonora.model.Song;
import com.sonora.util.JsonUtil;
import com.sonora.util.PasswordUtil;
import com.sonora.util.ValidationUtil;

import java.util.List;
import java.util.Map;

public class SonoraSelfTest {
    public static void main(String[] args) {
        // 1. JSON round-trip test
        Song s = new Song();
        s.setExternalTrackId("12345");
        s.setTitle("Midnight \"Violet\" Echo");
        s.setArtistName("SONORA Band");
        s.setPreviewUrl("https://audio-ssl.itunes.apple.com/sample.m4a");
        s.setDurationMs(210000);
        String json = JsonUtil.stringify(Map.of("ok", true, "songs", List.of(s)));
        Map<String, Object> parsed = JsonUtil.parseObject(json);
        if (!Boolean.TRUE.equals(parsed.get("ok"))) throw new AssertionError("JSON ok failed");

        // 2. Password hashing & verification test
        String salt = PasswordUtil.generateSalt();
        String hash = PasswordUtil.hashPassword("SecretPass123", salt);
        if (!PasswordUtil.verifyPassword("SecretPass123", salt, hash)) {
            throw new AssertionError("Valid password failed verification");
        }
        if (PasswordUtil.verifyPassword("WrongPass", salt, hash)) {
            throw new AssertionError("Invalid password passed verification");
        }

        // 3. Validation checks
        String email = ValidationUtil.requireEmail("User@Example.COM");
        if (!"user@example.com".equals(email)) throw new AssertionError("Email normalization failed");

        System.out.println("ALL UNIT TESTS PASSED.");
    }
}
