ALTER TABLE result_idempotency
	ADD COLUMN test_id BIGINT UNSIGNED NOT NULL AFTER result_id,
	ADD COLUMN expires_at TIMESTAMP NOT NULL,
	ADD INDEX idx_expires(expires_at),
	ADD INDEX idx_result(result_id);
