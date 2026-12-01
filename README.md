# IAT-Server

Server counterpart to **[IAT Design](https://github.com/mkjanda/IAT-Design-WPF)**.

Authors build a test in the WPF designer and deploy it here. The server stores the package, turns the configuration into the HTML/JavaScript that administers the test, accepts administrations, and hands encrypted results back to the designer.

Live host: [https://iatsoftware.net](https://iatsoftware.net)

This repository is the Java administration app (`/IAT`, WebSocket deploy/retrieve, product-key and verification forms). The public marketing pages on the same apex are a separate front end. Do not treat this tree as the product site.

## What it does

- **Activate a designer** — product key plus a verified email. Activation exists because authors upload images to the host.
- **Deploy a test** — designer uploads the package over a WebSocket session at `/IAT/DataTransaction`. Name collisions for that client are a hard stop (`IATExists`). There is no “deploy on top of an existing test and keep results.”
- **Administer** — optional survey, then the IAT. Pages and scripts are generated from the uploaded `ConfigFile` via XSLT (`IATPage`, `IATScript`, `SurveyPage`, `SurveyScript`).
- **Store results encrypted** — each administration is an AES-GCM payload. The AES key is RSA-wrapped with the test data-key. The designer’s results password reconstructs the decryptor (`GEncryptedRSAKey`) on the client. The activation email is not the results password. There is no results-password reset.
- **Retrieve** — the designer pulls the envelope, unwraps locally, and can export Excel from the plaintext. The server does not decrypt for the author.

Public sample administrations (same host, `ClientID=1`):

- [gender](https://iatsoftware.net/IAT?IATName=gender&ClientID=1)
- [supernatural](https://iatsoftware.net/IAT?IATName=supernatural&ClientID=1)

## Stack

| Piece | What is in this tree |
| --- | --- |
| Language | Java 21 |
| Framework | Spring Boot 4.1 (parent `iat-parent`) |
| Modules | `iat-webcontent` (static resources), `iat-webapp` (the runnable app) |
| Persistence | MariaDB / MySQL, schema dump `iat.sql`, database `iatserver_db` |
| Admin wire protocol | WebSocket, JAXB `Message` subclasses as document root (no envelope wrapper) |
| Test pages | XSLT in `iat-webapp/src/main/resources/XSLT` |
| Mail | Local SMTP inject to Postfix on `127.0.0.1:25` |
| Results REST | `POST /results` façade (JWT + idempotency) over the existing encrypted-result path |

## Layout

```
iat.sql                         MariaDB dump — creates iatserver_db
pom.xml                         Parent POM
iat-webcontent/                 Static / packaged web assets
iat-webapp/
  pom.xml                       Spring Boot module (executable jar)
  src/main/java/net/iatsoftware/iat/
    admin/  communication/  config/  configfile/
    controllers/  dataservices/  deployment/  entities/
    events/  messaging/  repositories/  resultdata/
    services/  validation/
  src/main/resources/
    application.properties
    datasource.properties       JDBC URL / user — do not commit real passwords
    iat.webapp.properties       Host, file roots, admin version
    handshake.properties        Server handshake material
    schema.xsd                  Wire + config + results schema
    XSLT/                       Live administration transforms
    scripts/                    SurveyValidate.js and related
    thymeleaf/                  Verification and completion pages
    email/                      Transactional templates
```

On-disk roots expected by `iat.webapp.properties` on a typical host:

```
/var/www/iat/deployment
/var/www/iat/tests
/var/www/iat/itemslides
/var/www/iat/test-results
/var/www/iat/ClientSoftware
/var/log/iat                  iat.log, transactions.log, debug.log
```

Create those directories and give the service user write access before the first deploy.

## Requirements

- JDK 21
- Apache Maven 3.9+
- MariaDB 10.6+ (or current MySQL 8) on `localhost:3306`
- nginx in front of `127.0.0.1:8081` if you want the public `/IAT` URLs
- Postfix (or another MTA) accepting local inject on `127.0.0.1:25` for activation mail

Mail that never leaves the box is a product bug, not a designer bug. If verification links do not arrive, fix SMTP before touching the WPF client.

## Database

```bash
sudo mysql -u root -p < iat.sql
```

That creates `iatserver_db`. Create an application user with rights only on that database and put the credentials in `iat-webapp/src/main/resources/datasource.properties`. The checked-in file is a local template. **Do not publish production passwords.** Rotate anything that has ever lived in a zip, a workspace file, or a public gist.

Minimal `datasource.properties`:

```properties
datasource.jdbc-url=jdbc:mysql://localhost:3306/iatserver_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC
datasource.username=iat
datasource.password=<local-only>
```

## Build and run

```bash
mvn -pl iat-webapp -am package
java -jar iat-webapp/target/iat-webapp-*.jar
```

Default port is `8081`. The designer and the public `/IAT` URLs expect nginx (or equivalent) in front.

## Results REST façade

`POST /results` accepts an encrypted result payload and persists it. It is a façade; the storage path remains the existing encrypted-result code.

### Contract

```
POST /results
Authorization: Bearer <jwt>
Idempotency-Key: <uuid>
Content-Type: application/json

{
  "testId": <long>,
  "payload": "<opaque encrypted string>"
}
```

Success: `201 Created` + `Location: /results/{resultId}` + body `{ "resultId", "testId", "adminTime" }`.

### JWT

The server reads the integer `client_id` only from the verified JWT claims.  
Minimum claims: `client_id` (integer), `iat`, `exp`.

Validation (signature, expiry, presence of integer `client_id`) happens in the Spring Security filter chain before the controller runs.

### Idempotency

Uniqueness key: `(Idempotency-Key, client_id from JWT)`.  
Same pair → identical `201` response. Different key or different client → new result.

### Security configuration

Declared as a `SecurityFilterChain` bean scoped to `/results/**`:

- Stateless session
- CSRF disabled
- `POST /results` requires authentication
- JWT decoded by `NimbusJwtDecoder` (Spring Security OAuth2 resource server)

Maven:

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-oauth2-resource-server</artifactId>
</dependency>
```

HMAC secret is externalized (`JWT_SECRET` environment variable or a git-ignored properties file). Never hard-coded.

## Principles (results façade)

1. Security is a filter, not a controller concern.
2. The token is proof, not a session.
3. Trust only what you verified (`client_id` from claims only).
4. Least privilege by default.
5. Fail closed: 401 for bad/missing tokens, 403 only when authenticated but forbidden.
6. Idempotency is bound to the authenticated identity.
7. Separation of concerns: filter = identity, controller = action, service/repository = persistence.

## What this server does not do

- Decrypt results for the author.
- Reset a results password.
- Deploy a new package on top of an existing test while preserving results.
- Serve the public marketing site (that is a separate front end).

## License

See `LICENSE`.
