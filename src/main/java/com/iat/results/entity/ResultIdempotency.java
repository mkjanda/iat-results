package com.iat.results.entity;

import java.io.Serializable;
import java.time.Instant;
import java.util.Objects;
import java.time.temporal.ChronoUnit;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;

@Entity
@Table(name = "result_idempotency")
@IdClass(ResultIdempotency.Key.class)
public class ResultIdempotency implements Serializable {

	@Id
	@Column(name = "idempotency_key", nullable = false, length = 36, columnDefinition = "CHAR(36)")
	private String idempotencyKey;

	@Id
	@Column(name = "client_id", nullable = false, columnDefinition = "BIGINT UNSIGNED")
	private Long clientId;

	@Column(name = "result_id", nullable = false, columnDefinition = "BIGINT UNSIGNED")
	private Long resultId;

	@Column(name = "test_id", nullable = false, columnDefinition = "BIGINT UNSIGNED")
	private Long testId;


	@Column(name = "created_at", nullable = false, columnDefinition = "TIMESTAMP")
	private Instant createdAt = Instant.now();

	@Column(name = "expires_at", nullable = false, columnDefinition = "TIMESTAMP")
	private Instant expiresAt = Instant.now().plus(1, ChronoUnit.HOURS);	

	public String getIdempotencyKey() {
		return idempotencyKey;
	}

	public ResultIdempotency() {
	}

	public ResultIdempotency(String idempotencyKey, Long clientId, Long resultId, Long testId) {
		this.idempotencyKey = idempotencyKey;
		this.clientId = clientId;
		this.resultId = resultId;
		this.testId = testId;
	}


	public void setIdempotencyKey(String idempotencyKey) {
		this.idempotencyKey = idempotencyKey;
	}

	public Long getClientId() {
		return clientId;
	}

	public void setClientId(Long clientId) {
		this.clientId = clientId;
	}

	public Long getResultId() {
		return resultId;
	}

	public void setResultId(Long resultId) {
		this.resultId = resultId;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(Instant createdAt) {
		this.createdAt = createdAt;
	}

	public Long getTestId() {
		return testId;
	}

	public void setTestId(Long testId) {
		this.testId = testId;
	}

	public Instant getExpiresAt() {
		return expiresAt;
	}

	public void setExpiresAt(Instant expiresAt) {
		this.expiresAt = expiresAt;
	}

	public static class Key implements Serializable {

		private String idempotencyKey;

		private Long clientId;

		public Key() {
		}

		public Key(String idempotencyKey, Long clientId) {
			this.idempotencyKey = idempotencyKey;
			this.clientId = clientId;
		}

		public String getIdempotencyKey() {
			return idempotencyKey;
		}

		public void setIdempotencyKey(String idempotencyKey) {
			this.idempotencyKey = idempotencyKey;
		}

		public Long getClientId() {
			return clientId;
		}

		public void setClientId(Long clientId) {
			this.clientId = clientId;
		}

		@Override
		public boolean equals(Object other) {
			if (this == other) {
				return true;
			}
			if (!(other instanceof Key key)) {
				return false;
			}
			return Objects.equals(idempotencyKey, key.idempotencyKey) && Objects.equals(clientId, key.clientId);
		}

		@Override
		public int hashCode() {
			return Objects.hash(idempotencyKey, clientId);
		}

	}

}
