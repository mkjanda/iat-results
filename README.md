# IAT Results Service

Standalone Spring Boot service that owns the results REST façade for Implicit Association Tests.

Authors design and deploy tests with the WPF designer. The main IAT-Server stores the package, generates the administration pages, and accepts administrations. This service stores and returns the encrypted result payloads. It never decrypts them.

Live host for the product: [https://iatsoftware.net](https://iatsoftware.net)

## What it does

- Accepts encrypted result payloads over `POST /results`.
- Returns individual results or paged lists of results for a test.
- Enforces ownership: the `client_id` claim in the verified JWT must own the test.
- Provides idempotent creates via the `Idempotency-Key` header (bound to the authenticated client).
- Persists into the existing `results` table (AES-GCM ciphertext + RSA-wrapped AES key + tag + nonce).

The service does not:

- Decrypt results for the author.
- Reset a results password.
- Deploy or administer tests (that remains the main IAT-Server).
- Serve the public marketing site.

## Stack

| Piece | Version / detail |
| --- | --- |
| Language | Java 21 |
| Framework | Spring Boot 4.2 |
| Persistence | JPA / Hibernate, MariaDB / MySQL (`iatserver_db`) |
| Schema | Flyway migrations + existing `results` table |
| Security | Spring Security OAuth2 Resource Server, HS256 JWT |
| Port (local) | 8089 |

## API

All endpoints require `Authorization: Bearer <jwt>`.

Minimum JWT claims (verified by the resource server):

- `client_id` (integer)
- `iat`, `exp`

### Create a result

```
POST /results
Idempotency-Key: <uuid>
Content-Type: application/json

{
  "testId": 1357,
  "payload": "<base64>"
}
```

`payload` is the Base64 encoding of:

- 256-byte RSA-wrapped AES key
- 16-byte GCM tag
- 12-byte nonce
- ciphertext

Success: `201 Created` with body:

```json
{
  "resultId": 42,
  "testId": 1357,
  "adminTime": "2026-12-06T16:16:00"
}
```

Same `(Idempotency-Key, client_id)` pair returns the existing result. A key already used for a different `testId` is a conflict.

### Retrieve one result

```
GET /results/{resultId}
```

Returns the same shape as the create response, or `404` if the result does not exist or is not owned by the caller.

### List results for a test

```
GET /results?testId=1357&page=0&size=20
```

Returns a page:

```json
{
  "content": [ { "resultId": ..., "testId": ..., "adminTime": ... } ],
  "page": 0,
  "size": 20,
  "totalElements": 150
}
```

Empty page (not 404) when the test does not exist or is not owned by the caller.

## Configuration

Copy `src/main/resources/application.example.yaml` to `application.yaml` (gitignored) and fill in the placeholders:

- Database password
- JWT HMAC secret (`spring.security.oauth2.secret`)

The example points at `localhost:3306/iatserver_db` and enables Flyway. Hibernate DDL is disabled; schema is managed by migrations and the existing tables.

Never commit real secrets.

## Build and run

```bash
./mvnw package
java -jar target/iat-results-service-0.0.1-SNAPSHOT.jar
```

Or with the Maven wrapper and a local `application.yaml`:

```bash
./mvnw spring-boot:run
```

## Principles

1. Security is a filter, not a controller concern.
2. The token is proof, not a session.
3. Trust only what you verified (`client_id` from claims only).
4. Least privilege by default.
5. Fail closed: 401 for bad/missing tokens, 403 only when authenticated but forbidden.
6. Idempotency is bound to the authenticated identity.
7. Separation of concerns: filter = identity, controller = action, service/repository = persistence.

## License

See `LICENSE`.
