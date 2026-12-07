# Changelog

All notable changes to the IAT Results Service will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- Initial results REST façade.
  - `POST /results` accepts an encrypted payload (Base64 of 256-byte RSA-wrapped AES key + 16-byte GCM tag + 12-byte nonce + ciphertext) with an `Idempotency-Key` header.
  - `GET /results/{resultId}` returns a single result owned by the caller.
  - `GET /results?testId=&page=&size=` returns a page of results for a test owned by the caller.
- JWT authentication (HS256) as an OAuth2 resource server. Only the verified `client_id` claim is trusted.
- Ownership checks: every operation verifies the test belongs to the JWT’s `client_id`.
- Idempotency table (`result_idempotency`) keyed on `(idempotency_key, client_id)`, storing `result_id` and `test_id`. Same key+client returns the existing result; mismatched `testId` conflicts.
- Flyway migrations for the idempotency table and `ResultID` auto-increment on the existing `results` table.
- JPA entities (`TestResults`, `IAT`, `ResultIdempotency`) and repositories.
- Global exception handling and validation on the create request.
- `application.example.yaml` with placeholders for database password and JWT secret. Real `application.yaml` is gitignored.

### Security

- Stateless session, CSRF disabled for the API.
- Fail closed: missing or invalid token → 401; authenticated but not owner → 403/404 as appropriate.
- Server never decrypts result payloads.
