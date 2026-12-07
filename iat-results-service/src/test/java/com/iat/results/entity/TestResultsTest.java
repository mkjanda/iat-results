package com.iat.results.entity;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
@Transactional
class TestResultsTest {

    @Test
    void rejectsPayloadShorterThanHeader() {
        byte[] shortBytes = new byte[TestResults.HEADER_LENGTH - 1];
        String b64 = Base64.getEncoder().encodeToString(shortBytes);

        var results = new TestResults();
        assertThrows(IllegalArgumentException.class,
            () -> results.setFromBase64(1L, b64));
    }

    @Test
    void acceptsExactHeader() {
        byte[] exact = new byte[TestResults.HEADER_LENGTH];
        String b64 = Base64.getEncoder().encodeToString(exact);

        var results = new TestResults();
        results.setFromBase64(1, b64);

        assertEquals(TestResults.ENCRYPTED_CIPHER_LENGTH, results.getEncryptedCipher().length);
        assertEquals(TestResults.TAG_LENGTH, results.getTag().length);
        assertEquals(TestResults.NONCE_LENGTH, results.getNonce().length);
        assertEquals(0, results.getResults().length);
    }
}
