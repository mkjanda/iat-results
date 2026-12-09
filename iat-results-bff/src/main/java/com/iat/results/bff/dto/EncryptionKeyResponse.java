package com.iat.results.bff.dto;

public record EncryptionKeyResponse(long testId, String salt, String nonce, String tag, String encRsaParams) {
}
