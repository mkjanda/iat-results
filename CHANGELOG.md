# Changelog

All notable changes to the IAT Results stack will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.0.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- `iat-results-bff` browser-facing proxy.
  - `POST /login` accepts product key + email, looks up an active client, issues an HS256 JWT (`client_id`, 12-hour lifetime), and stores it in an HttpOnly session cookie.
  - `POST /logout` invalidates the session.
  - `GET /session` returns 204 when the cookie is present, 401 otherwise.
  - `/results` endpoints require the session, turn it into a Bearer token, and forward to the service. The browser never sees the JWT.
- `web` Vite + React 18 + TypeScript SPA.
  - Sign-in against the BFF; session cookie only.
  - List and page results for a test.
  - Client-side unlock: Argon2id (time 3, memory 65536 KiB, parallelism 4) over the results password and the test’s salt, AES-GCM of the RSA params, length-prefixed .NET `BinaryWriter` layout of the RSA key, PKCS#1 v1.5 unwrap of the AES key, AES-GCM of the `ResultSet` XML. Password and plaintext never leave the tab.
  - SheetJS workbook export after decrypt: Summary (Greenwald, Nosek & Banaji 2003 improved D), Survey, Latencies, Block 1–7, Block means, Notes.
  - Vitest coverage for crypto, scoring, and workbook construction.
- Root README rewritten for the three-module layout (service, BFF, web).

### Changed

- BFF no longer accepts an `Authorization` header from the browser. It only forwards a JWT it issued itself from the session.
- Results password is no longer accepted by any server endpoint.

### Security

- Fail closed: unknown product key/email or missing session → 401.
- Service still trusts only the verified `client_id` claim.
- Server (service and BFF) never decrypts result payloads and never receives the results password or plaintext.
