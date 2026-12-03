CREATE TABLE result_idempotency (
    idempotency_key CHAR(36) NOT NULL,
    client_id       BIGINT UNSIGNED NOT NULL,
    result_id       BIGINT UNSIGNED NOT NULL,
    created_at      TIMESTAMP  NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (idempotency_key, client_id)
);