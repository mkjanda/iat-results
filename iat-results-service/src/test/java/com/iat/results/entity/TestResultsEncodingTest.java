package com.iat.results.entity;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Base64;

import org.junit.jupiter.api.Test;

class TestResultsEncodingTest {

	@Test
	void utf8StoredColumnsRestoreBeforeThePayloadIsBuilt() {
		byte[] cipher = new byte[TestResults.ENCRYPTED_CIPHER_LENGTH];
		cipher[0] = (byte) 0x8C;
		cipher[255] = 0x01;
		byte[] tag = new byte[TestResults.TAG_LENGTH];
		tag[0] = (byte) 0xFF;
		byte[] nonce = new byte[TestResults.NONCE_LENGTH];
		nonce[1] = (byte) 0x80;
		byte[] body = new byte[] { 0x3C, (byte) 0x80 };

		TestResults results = new TestResults();
		results.setEncryptedCipher(asStored(cipher));
		results.setTag(asStored(tag));
		results.setNonce(asStored(nonce));
		results.setResults(asStored(body));

		byte[] decoded = Base64.getDecoder().decode(results.toBase64());
		assertArrayEquals(cipher, Arrays.copyOfRange(decoded, 0, cipher.length));
		assertArrayEquals(tag, Arrays.copyOfRange(decoded, cipher.length, cipher.length + tag.length));
		assertArrayEquals(nonce, Arrays.copyOfRange(decoded, cipher.length + tag.length, TestResults.HEADER_LENGTH));
		assertArrayEquals(body, Arrays.copyOfRange(decoded, TestResults.HEADER_LENGTH, decoded.length));
	}

	private static byte[] asStored(byte[] original) {
		return new String(original, StandardCharsets.ISO_8859_1).getBytes(StandardCharsets.UTF_8);
	}
}
