package com.iat.results.crypto;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;

class StoredBinaryTest {

	@Test
	void utf8StoredBytesRestoreToTheOriginalLength() {
		byte[] original = new byte[] { 0x22, (byte) 0x8C, 0x01, 0x7F, (byte) 0xC3 };
		byte[] stored = new String(original, StandardCharsets.ISO_8859_1).getBytes(StandardCharsets.UTF_8);

		assertArrayEquals(original, StoredBinary.originalBytes(stored, original.length));
	}

	@Test
	void rawBytesOfTheExpectedLengthStayAsStored() {
		byte[] stored = new byte[] { (byte) 0xC2, (byte) 0x8C, 0x01 };

		assertSame(stored, StoredBinary.originalBytes(stored, stored.length));
	}

	@Test
	void ciphertextRestoresWhenNoFixedLengthIsKnown() {
		byte[] original = new byte[] { 0x01, (byte) 0x80, 0x02, (byte) 0xFF };
		byte[] stored = new String(original, StandardCharsets.ISO_8859_1).getBytes(StandardCharsets.UTF_8);

		assertArrayEquals(original, StoredBinary.originalBytes(stored, -1));
	}
}
