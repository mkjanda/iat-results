# IAT Results web

Browser UI for encrypted Implicit Association Test results. This is a static Vite + React 18 + TypeScript SPA. It calls the Spring Boot BFF and decrypts in the tab. The results password and the plaintext never leave the browser.

## Run

From `web`, with the BFF listening on port 8090:

```bash
npm install
npm run dev
```

Open http://localhost:3000. The browser calls `/bff-api/login`, `/bff-api/logout`, `/bff-api/session`, and `/bff-api/results`. Vite strips `/bff-api` and forwards those requests to `http://localhost:8090`. Sign in with the account product key and email. The BFF sets an HttpOnly session cookie. The browser does not send a JWT, and the results password is not sent.

`npm test` runs the crypto, scoring, and workbook tests.

## Static site

```bash
npm run build
npm run preview
```

`npm run build` writes the static site to `dist/`: `index.html` plus the hashed CSS and JavaScript. `npm run preview` serves that folder at http://localhost:4173 and forwards `/bff-api` to the BFF, same as the dev server. Leave `VITE_BFF_URL` unset for that setup so the session cookie stays on the preview origin.

A host that serves `dist/` itself should forward `/bff-api` to the BFF and strip that prefix. Set `VITE_BFF_URL` before `npm run build` only when the files are hosted on a different origin from the BFF. Decrypted results stay in memory for the tab. A reload keeps the session and drops the plaintext.

## API

The browser sends the session cookie (`credentials: include`) and no `Authorization` header. A 401 returns you to the sign-in form.

| Call | Body / query | Success |
| --- | --- | --- |
| `POST /bff-api/login` | `{ productKey, email }` | `204` and a session cookie. `productKey` is 20 uppercase letters or digits. |
| `POST /bff-api/logout` | | `204`, session cleared |
| `GET /bff-api/session` | | `204` when the cookie is signed in, otherwise `401` |
| `POST /bff-api/results` | `Idempotency-Key`, `{ testId, payload }` | `201` `{ resultId, testId, payload, adminTime }` |
| `GET /bff-api/results/{resultId}` | | same object, or `404` |
| `GET /bff-api/results?testId=&page=&size=` | page is 0-based, size defaults to 20 | `{ content, page, size, totalElements }` |

An unknown or unowned test is an empty page, not a 404.

`payload` is standard base64. Decoded layout, 284-byte header:

1. 256-byte RSA-PKCS#1 v1.5 wrap of a 32-byte AES key
2. 16-byte AES-GCM tag
3. 12-byte AES-GCM nonce
4. AES-GCM ciphertext of a `ResultSet` XML document

## Crypto assumptions

These match `IAT.Core.Services.CryptoService` and the server's `EncryptedResultSet.encryptResults`.

The result row does not contain the RSA private key. Unlock asks the results service for that test's `Crypt` envelope: base64 `Salt` (16 bytes), `Nonce` (12), `Tag` (16), and `EncRsaParams`. The service returns that ciphertext only for a test owned by the signed-in client. It stays in memory with the unlocked key.

Unlock:

1. Argon2id over the UTF-8 password and salt. Time cost 3, memory 65536 KiB, parallelism 4, 32-byte output.
2. AES-GCM decrypt `EncRsaParams` with that key, nonce, and tag.
3. Read eight length-prefixed fields (int32 little-endian length, then bytes): `n`, `e`, `d`, `p`, `q`, `dp`, `dq`, `inverseQ`. That is the .NET `BinaryWriter` layout from `CryptoService.Generate`.

Each result:

1. RSAES-PKCS1-v1_5 decrypt the 256-byte wrapped AES key. Web Crypto does not implement this padding, so the modular exponentiation is local. It is the same padding as Java `RSA/ECB/PKCS1Padding`.
2. AES-GCM decrypt the ciphertext with SubtleCrypto. The tag is appended to the ciphertext for Web Crypto; the stored payload keeps it in the header.

Wrong password fails closed at AES-GCM authentication. The password is cleared from the form and is not retried against the server.

The plaintext is a `ResultSet` document: `SurveyResult` elements (`SurveyName`, `Answer` children) and one `IATResult` of `Fragment` elements (`BlockNum`, `ItemNum`, `ResponseTime`, `PresentationNum`, `Error`).

## Excel

Export runs after a successful decrypt. SheetJS builds the workbook in memory and the browser downloads it. Sheets: Summary (Greenwald, Nosek & Banaji 2003 improved D, average RT, error counts, survey columns), Survey, Latencies, Block 1–7, Block means, and Notes.

Scoring drops trials over 10,000 ms, excludes the administration when more than 10% of the rest are under 300 ms, recodes errors to the block's correct-trial mean plus 600 ms, and divides (later block mean − earlier block mean) by the inclusive sample SD of the pair. D is the mean of the block 3/6 quotient and the block 4/7 quotient. The sign depends on the deployed key order.
