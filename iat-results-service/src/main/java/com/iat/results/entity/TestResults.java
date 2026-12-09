package com.iat.results.entity;

import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Base64;

import com.iat.results.crypto.StoredBinary;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

@Entity
@Table(name = "results")
public class TestResults implements Serializable {

	static final int ENCRYPTED_CIPHER_LENGTH = 256;

	static final int TAG_LENGTH = 16;

	static final int NONCE_LENGTH = 12;

	public static final int HEADER_LENGTH = ENCRYPTED_CIPHER_LENGTH + TAG_LENGTH + NONCE_LENGTH;

	private Long resultId;

	private Long testId = -1L;

	@Column(name = "admin_time", nullable = false)
	private LocalDateTime adminTime = LocalDateTime.now();

	@Lob
	@Column(name = "results", nullable = false, columnDefinition = "MEDIUMBLOB")
	private byte[] results;

	@Column(name = "encrypted_cipher", length = 512)
	private byte[] encryptedCipher;

	@Column(name = "tag", length = 512)
	private byte[] tag;

	@Column(name = "nonce", length = 512)
	private byte[] nonce;

	public void setFromBase64(long testId, String base64) {
		byte[] decoded = Base64.getDecoder().decode(base64);
		if (decoded.length < HEADER_LENGTH) {
			throw new IllegalArgumentException(
					"Decoded payload must be at least " + HEADER_LENGTH + " bytes, but was " + decoded.length);
		}
		this.testId = testId;
		this.encryptedCipher = Arrays.copyOfRange(decoded, 0, ENCRYPTED_CIPHER_LENGTH);
		this.tag = Arrays.copyOfRange(decoded, ENCRYPTED_CIPHER_LENGTH, ENCRYPTED_CIPHER_LENGTH + TAG_LENGTH);
		this.nonce = Arrays.copyOfRange(decoded, ENCRYPTED_CIPHER_LENGTH + TAG_LENGTH, HEADER_LENGTH);
		this.results = Arrays.copyOfRange(decoded, HEADER_LENGTH, decoded.length);
	}

	public String toBase64() {
		boolean expanded = encryptedCipher != null && encryptedCipher.length != ENCRYPTED_CIPHER_LENGTH;
		byte[] cipher = StoredBinary.originalBytes(encryptedCipher, ENCRYPTED_CIPHER_LENGTH);
		byte[] tagBytes = StoredBinary.originalBytes(tag, TAG_LENGTH);
		byte[] nonceBytes = StoredBinary.originalBytes(nonce, NONCE_LENGTH);
		byte[] resultsBytes = results == null ? new byte[0] : results;
		if (expanded) {
			resultsBytes = StoredBinary.originalBytes(resultsBytes, -1);
		}
		requireLength(cipher, ENCRYPTED_CIPHER_LENGTH, "encryptedCipher");
		requireLength(tagBytes, TAG_LENGTH, "tag");
		requireLength(nonceBytes, NONCE_LENGTH, "nonce");
		byte[] combined = new byte[HEADER_LENGTH + resultsBytes.length];
		System.arraycopy(cipher, 0, combined, 0, ENCRYPTED_CIPHER_LENGTH);
		System.arraycopy(tagBytes, 0, combined, ENCRYPTED_CIPHER_LENGTH, TAG_LENGTH);
		System.arraycopy(nonceBytes, 0, combined, ENCRYPTED_CIPHER_LENGTH + TAG_LENGTH, NONCE_LENGTH);
		System.arraycopy(resultsBytes, 0, combined, HEADER_LENGTH, resultsBytes.length);
		return Base64.getEncoder().encodeToString(combined);
	}

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	@Column(name = "ResultID", nullable = false, columnDefinition = "BIGINT UNSIGNED")
	public Long getResultId() {
		return resultId;
	}

	public void setResultId(Long resultId) {
		this.resultId = resultId;
	}

	@Column(name = "TestID", nullable = false, columnDefinition = "BIGINT UNSIGNED")
	public Long getTestId() {
		return testId;
	}

	public void setTestId(Long testId) {
		this.testId = testId;
	}

	public LocalDateTime getAdminTime() {
		return adminTime;
	}

	public void setAdminTime(LocalDateTime adminTime) {
		this.adminTime = adminTime;
	}

	public byte[] getResults() {
		return results;
	}

	public void setResults(byte[] results) {
		this.results = results;
	}

	public byte[] getEncryptedCipher() {
		return encryptedCipher;
	}

	public void setEncryptedCipher(byte[] encryptedCipher) {
		this.encryptedCipher = encryptedCipher;
	}

	public byte[] getTag() {
		return tag;
	}

	public void setTag(byte[] tag) {
		this.tag = tag;
	}

	public byte[] getNonce() {
		return nonce;
	}

	public void setNonce(byte[] nonce) {
		this.nonce = nonce;
	}

	private static void requireLength(byte[] value, int expected, String name) {
		if (value == null || value.length != expected) {
			int actual = value == null ? 0 : value.length;
			throw new IllegalStateException(name + " must be " + expected + " bytes, but was " + actual);
		}
	}

}
