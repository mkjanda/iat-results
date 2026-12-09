package com.iat.results.crypto;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CharsetDecoder;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

/**
 * {@code test_encryption_keys} stores each original byte as a Unicode code point and writes that
 * string as UTF-8 into the varbinary column. Bytes at or above 0x80 therefore occupy two stored
 * bytes. A column that already has the expected length is left unchanged.
 */
public final class StoredBinary {

	private StoredBinary() {
	}

	public static byte[] originalBytes(byte[] stored, int expectedLength) {
		if (stored == null) {
			return new byte[0];
		}
		if (expectedLength > 0 && stored.length == expectedLength) {
			return stored;
		}
		byte[] restored = utf8CodePoints(stored);
		if (restored == null) {
			return stored;
		}
		if (expectedLength > 0) {
			return restored.length == expectedLength ? restored : stored;
		}
		return restored.length < stored.length ? restored : stored;
	}

	private static byte[] utf8CodePoints(byte[] stored) {
		CharsetDecoder decoder = StandardCharsets.UTF_8.newDecoder()
				.onMalformedInput(CodingErrorAction.REPORT)
				.onUnmappableCharacter(CodingErrorAction.REPORT);
		String text;
		try {
			text = decoder.decode(ByteBuffer.wrap(stored)).toString();
		} catch (CharacterCodingException ex) {
			return null;
		}
		byte[] out = new byte[text.length()];
		for (int i = 0; i < text.length(); i++) {
			char codePoint = text.charAt(i);
			if (codePoint > 0xFF) {
				return null;
			}
			out[i] = (byte) codePoint;
		}
		return out;
	}
}
