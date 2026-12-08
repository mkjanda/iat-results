package com.iat.results.bff.auth;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class JwtIssuer {

	private static final long LIFETIME_SECONDS = 12 * 60 * 60;

	private final String secret;

	public JwtIssuer(@Value("${spring.security.oauth2.secret}") String secret) {
		this.secret = secret;
	}

	public String issue(long clientId) {
		long issuedAt = Instant.now().getEpochSecond();
		long expiresAt = issuedAt + LIFETIME_SECONDS;
		String header = base64Url("{\"alg\":\"HS256\",\"typ\":\"JWT\"}");
		String payload = base64Url("{\"client_id\":" + clientId + ",\"sub\":\"client\",\"iat\":" + issuedAt
				+ ",\"exp\":" + expiresAt + "}");
		String input = header + "." + payload;
		return input + "." + sign(input);
	}

	private String sign(String input) {
		try {
			Mac mac = Mac.getInstance("HmacSHA256");
			mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
			return Base64.getUrlEncoder().withoutPadding()
					.encodeToString(mac.doFinal(input.getBytes(StandardCharsets.UTF_8)));
		} catch (Exception ex) {
			throw new IllegalStateException("Could not sign session token", ex);
		}
	}

	private static String base64Url(String value) {
		return Base64.getUrlEncoder().withoutPadding().encodeToString(value.getBytes(StandardCharsets.UTF_8));
	}

}
