# IAT Results

Encrypted-results stack for Implicit Association Tests. Three modules:

| Module | Role |
| --- | --- |
| `iat-results-service` | REST façade. Stores and returns AES-GCM payloads. Never decrypts. |
| `iat-results-bff` | Browser-facing proxy. Product-key login, HttpOnly session, forwards `/results` with a JWT. |
| `web` | Vite + React SPA. Decrypts and exports Excel entirely in the browser. |

Authors design and deploy tests with the WPF designer. The main IAT-Server administers the test and writes the encrypted result row. This stack is how authors later list, unlock, and export those results. The activation email is not the results password. There is no results-password reset.

Live product host: [https://iatsoftware.net](https://iatsoftware.net)

## What never happens on the server

- Decryption of a result payload
- Receipt of the results password
- Receipt of plaintext survey or latency data
- Reset of a results password

The BFF and the service only see ciphertext, the JWT `client_id`, and (on the BFF) the product key + email used to establish the session.

## Layout

```
iat-results-service/   Spring Boot 4.2 / Java 25  — port 8089
iat-results-bff/       Spring Boot BFF           — port 8090
web/                   Vite + React 18 + TS SPA  — dev server 3000
```

## Quick start

### Service

```bash
cd iat-results-service
# copy application.example.yaml → application.yaml and fill DB password + JWT secret
./mvnw spring-boot:run
```

### BFF

```bash
cd iat-results-bff
./mvnw spring-boot:run
```

The BFF expects the same JWT HMAC secret the service verifies, and a database it can use to look up active clients by product key + email.

### Web

```bash
cd web
npm install
npm run dev
```

Open http://localhost:3000. The browser calls the BFF under `/bff-api`. Vite strips that prefix and proxies the request to `http://localhost:8090`. Sign in with the account product key and email. The BFF sets an HttpOnly session cookie; the browser never holds a JWT. The results password stays in the tab.

`npm run build` writes the static site to `web/dist/`. `npm run preview` serves it at http://localhost:4173 with the same BFF proxy. `npm test` runs the crypto, scoring, and workbook tests.

## API (browser ↔ BFF)

The browser sends the session cookie (`credentials: include`) and no `Authorization` header. A 401 returns the sign-in form.

| Call | Body / query | Success |
| --- | --- | --- |
| `POST /bff-api/login` | `{ productKey, email }` | `204` + session cookie. `productKey` is 20 uppercase letters or digits. |
| `POST /bff-api/logout` | | `204`, session cleared |
| `GET /bff-api/session` | | `204` when signed in, else `401` |
| `POST /bff-api/results` | `Idempotency-Key`, `{ testId, payload }` | `201` `{ resultId, testId, payload, adminTime }` |
| `GET /bff-api/results/{resultId}` | | same object, or `404` |
| `GET /bff-api/results?testId=&page=&size=` | page is 0-based, size defaults to 20 | `{ content, page, size, totalElements }` |

An unknown or unowned test is an empty page, not a 404.

The BFF turns the session into a Bearer JWT (`client_id`, `iat`, `exp`) and forwards the three `/results` calls to the service. The service enforces ownership from the verified `client_id` only.

### Payload format

`payload` is standard base64. Decoded layout (284-byte header):

1. 256-byte RSA-PKCS#1 v1.5 wrap of a 32-byte AES key
2. 16-byte AES-GCM tag
3. 12-byte AES-GCM nonce
4. AES-GCM ciphertext of a `ResultSet` XML document

## Crypto and Excel

Both run only in the browser. See `web/README.md` for the exact unlock steps (Argon2id → AES-GCM of the RSA params → PKCS#1 unwrap → AES-GCM of the result) and the Greenwald, Nosek & Banaji 2003 improved D scoring used by the SheetJS workbook.

Wrong password fails closed at AES-GCM authentication. The password is cleared from the form and is never retried against the server.

## Principles

1. Security is a filter, not a controller concern.
2. The token is proof, not a session. The BFF session exists only so the browser does not have to hold the JWT.
3. Trust only what you verified (`client_id` from claims only).
4. Least privilege by default.
5. Fail closed: 401 for bad/missing tokens or unknown product key/email; 403/404 only when authenticated but not owner.
6. Idempotency is bound to the authenticated identity.
7. Separation of concerns: BFF = browser session + proxy, service = persistence + ownership, web = decrypt + display + export.

## License

See `LICENSE`.
