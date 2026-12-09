package com.iat.results.dto;

import com.fasterxml.jackson.annotation.JsonGetter;

public class EncryptionKeyResponse {
	private final long testId;
	private final String salt;
	private final String nonce;
	private final String tag;
	private final String encRsaParams;

	public EncryptionKeyResponse(long testId, String salt, String nonce, String tag, String encRsaParams) {
		this.testId = testId;
		this.salt = salt;
		this.nonce = nonce;
		this.tag = tag;
		this.encRsaParams = encRsaParams;
	}

	@JsonGetter("testId")
	public long getTestId() {
		return testId;
	}

	@JsonGetter("salt")
	public String getSalt() {
		return salt;
	}

	@JsonGetter("nonce")
	public String getNonce() {
		return nonce;
	}

	@JsonGetter("tag")
	public String getTag() {
		return tag;
	}

	@JsonGetter("encRsaParams")
	public String getEncRsaParams() {
		return encRsaParams;
	}
}
