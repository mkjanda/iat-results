/**
 * Browser decrypt for an IAT result. Nothing in this file sends bytes anywhere.
 *
 * Result payload (standard base64), after decode — same layout as
 * `TestResults.setFromBase64` / `HEADER_LENGTH` 284:
 *   [0, 256)    RSA-PKCS#1 v1.5 wrap of a 32-byte AES key (`encrypted_cipher`)
 *   [256, 272)  AES-GCM tag
 *   [272, 284)  AES-GCM nonce (12 bytes)
 *   [284, …)    AES-GCM ciphertext of a `ResultSet` XML document
 *
 * Results-key envelope (designer `RSACryptoParams` / server `GCrypt`), not part of
 * the result row. Password → Argon2id → AES-GCM cipher → RSAParameters:
 *   salt: 16 bytes, nonce: 12 bytes, tag: 16 bytes, encRsaParams: ciphertext
 *   Argon2id: UTF-8 password, t=3, m=65536 KiB, p=4, 32-byte output
 *   Plaintext is a .NET BinaryWriter block, eight times: int32 LE length, then bytes,
 *   in order n, e, d, p, q, dp, dq, inverseQ.
 *
 * The 256-byte cipher is unwrapped with RSAES-PKCS1-v1_5 (what the server's
 * `RSA/ECB/PKCS1Padding` writes). Web Crypto does not implement that decrypt,
 * so the unwrap is done locally. AES-GCM itself uses SubtleCrypto. The GCM tag
 * is appended to the ciphertext, which is the Web Crypto layout; .NET and Java
 * keep the tag in a separate field.
 */

import { concatBytes, decodeBase64, encodeBase64, toArrayBuffer } from './bytes'

export const WRAPPED_KEY_LENGTH = 256
export const TAG_LENGTH = 16
export const NONCE_LENGTH = 12
export const PAYLOAD_HEADER_LENGTH = WRAPPED_KEY_LENGTH + TAG_LENGTH + NONCE_LENGTH

const ARGON2_MEMORY_KIB = 64 * 1024
const ARGON2_ITERATIONS = 3
const ARGON2_PARALLELISM = 4
const AES_KEY_BYTES = 32

export interface KeyEnvelope {
  salt: Uint8Array
  nonce: Uint8Array
  tag: Uint8Array
  encRsaParams: Uint8Array
}

export interface RsaPrivateKey {
  n: Uint8Array
  e: Uint8Array
  d: Uint8Array
  p: Uint8Array
  q: Uint8Array
  dp: Uint8Array
  dq: Uint8Array
  inverseQ: Uint8Array
}

export interface SplitPayload {
  wrappedKey: Uint8Array
  tag: Uint8Array
  nonce: Uint8Array
  ciphertext: Uint8Array
}

export function splitPayload(payloadBase64: string): SplitPayload {
  const decoded = decodeBase64(payloadBase64)
  if (decoded.length < PAYLOAD_HEADER_LENGTH) {
    throw new Error(
      `Decoded payload must be at least ${PAYLOAD_HEADER_LENGTH} bytes, but was ${decoded.length}`,
    )
  }
  return {
    wrappedKey: decoded.slice(0, WRAPPED_KEY_LENGTH),
    tag: decoded.slice(WRAPPED_KEY_LENGTH, WRAPPED_KEY_LENGTH + TAG_LENGTH),
    nonce: decoded.slice(WRAPPED_KEY_LENGTH + TAG_LENGTH, PAYLOAD_HEADER_LENGTH),
    ciphertext: decoded.slice(PAYLOAD_HEADER_LENGTH),
  }
}

export function encodePayload(parts: SplitPayload): string {
  return encodeBase64(concatBytes([parts.wrappedKey, parts.tag, parts.nonce, parts.ciphertext]))
}

/** Inverse of `CryptoService.DecryptKey`'s BinaryReader. Used by tests and the unlock path. */
export function encodeRsaParameters(key: RsaPrivateKey): Uint8Array {
  const fields = [key.n, key.e, key.d, key.p, key.q, key.dp, key.dq, key.inverseQ]
  const length = fields.reduce((sum, field) => sum + 4 + field.length, 0)
  const out = new Uint8Array(length)
  const view = new DataView(out.buffer)
  let offset = 0
  for (const field of fields) {
    view.setInt32(offset, field.length, true)
    offset += 4
    out.set(field, offset)
    offset += field.length
  }
  return out
}

export function decodeRsaParameters(bytes: Uint8Array): RsaPrivateKey {
  const view = new DataView(bytes.buffer, bytes.byteOffset, bytes.byteLength)
  let offset = 0
  const read = (): Uint8Array => {
    if (offset + 4 > bytes.length) throw new Error('RSA parameter block is truncated')
    const length = view.getInt32(offset, true)
    offset += 4
    if (length < 0 || offset + length > bytes.length) {
      throw new Error('RSA parameter block is truncated')
    }
    const slice = bytes.slice(offset, offset + length)
    offset += length
    return slice
  }
  const key = {
    n: read(),
    e: read(),
    d: read(),
    p: read(),
    q: read(),
    dp: read(),
    dq: read(),
    inverseQ: read(),
  }
  if (key.n.length === 0 || key.d.length === 0) {
    throw new Error('RSA parameter block is missing the private key')
  }
  return key
}

export function parseKeyEnvelope(source: string): KeyEnvelope {
  const trimmed = source.trim()
  if (!trimmed) throw new Error('Paste the test Crypt key (XML or JSON)')
  if (trimmed.startsWith('{')) return envelopeFromJson(trimmed)
  if (trimmed.startsWith('<')) return envelopeFromXml(trimmed)
  throw new Error('Key envelope must be Crypt XML or JSON with salt, nonce, tag, and encRsaParams')
}

export async function unlockPrivateKey(password: string, envelope: KeyEnvelope): Promise<RsaPrivateKey> {
  if (!password) throw new Error('Enter the results password')
  if (envelope.salt.length !== 16) throw new Error('Key salt must be 16 bytes')
  if (envelope.nonce.length !== NONCE_LENGTH) throw new Error('Key nonce must be 12 bytes')
  if (envelope.tag.length !== TAG_LENGTH) throw new Error('Key tag must be 16 bytes')

  const { argon2id } = await import('hash-wasm')
  const aesKey = new Uint8Array(
    await argon2id({
      password,
      salt: envelope.salt,
      parallelism: ARGON2_PARALLELISM,
      iterations: ARGON2_ITERATIONS,
      memorySize: ARGON2_MEMORY_KIB,
      hashLength: AES_KEY_BYTES,
      outputType: 'binary',
    }),
  )
  try {
    const plain = await aesGcmDecrypt(aesKey, envelope.nonce, envelope.tag, envelope.encRsaParams)
    try {
      return decodeRsaParameters(plain)
    } catch {
      throw new Error('Password did not unlock the results key')
    }
  } catch (error) {
    if (error instanceof Error && error.message === 'Password did not unlock the results key') throw error
    throw new Error('Password did not unlock the results key')
  } finally {
    aesKey.fill(0)
  }
}

export async function decryptPayload(payloadBase64: string, privateKey: RsaPrivateKey): Promise<Uint8Array> {
  const parts = splitPayload(payloadBase64)
  const aesKey = rsaPkcs1Decrypt(privateKey, parts.wrappedKey)
  if (aesKey.length !== 16 && aesKey.length !== 24 && aesKey.length !== 32) {
    throw new Error(`Unwrapped AES key must be 16, 24, or 32 bytes, but was ${aesKey.length}`)
  }
  try {
    return await aesGcmDecrypt(aesKey, parts.nonce, parts.tag, parts.ciphertext)
  } finally {
    aesKey.fill(0)
  }
}

export async function aesGcmDecrypt(
  keyBytes: Uint8Array,
  nonce: Uint8Array,
  tag: Uint8Array,
  ciphertext: Uint8Array,
): Promise<Uint8Array> {
  const key = await crypto.subtle.importKey('raw', toArrayBuffer(keyBytes), { name: 'AES-GCM' }, false, ['decrypt'])
  try {
    const plain = await crypto.subtle.decrypt(
      { name: 'AES-GCM', iv: toArrayBuffer(nonce), tagLength: 128 },
      key,
      toArrayBuffer(concatBytes([ciphertext, tag])),
    )
    return new Uint8Array(plain)
  } catch {
    throw new Error('AES-GCM authentication failed')
  }
}

/** RSAES-PKCS1-v1_5 decrypt. `k` is the wrapped-key length (256 for a 2048-bit modulus). */
export function rsaPkcs1Decrypt(privateKey: RsaPrivateKey, wrapped: Uint8Array): Uint8Array {
  const modulus = os2ip(privateKey.n)
  const exponent = os2ip(privateKey.d)
  const c = os2ip(wrapped)
  if (c >= modulus) throw new Error('Wrapped AES key is not a valid RSA ciphertext')
  const em = i2osp(modPow(c, exponent, modulus), wrapped.length)
  if (em[0] !== 0x00 || em[1] !== 0x02) throw new Error('Wrapped AES key is not PKCS#1 v1.5')
  let separator = 2
  while (separator < em.length && em[separator] !== 0x00) separator++
  if (separator < 10 || separator >= em.length - 1) throw new Error('Wrapped AES key is not PKCS#1 v1.5')
  return em.slice(separator + 1)
}

function envelopeFromJson(source: string): KeyEnvelope {
  const parsed: unknown = JSON.parse(source)
  if (!parsed || typeof parsed !== 'object') throw new Error('Key envelope JSON must be an object')
  const record = parsed as Record<string, unknown>
  return {
    salt: decodeBase64(requiredString(record, ['salt', 'Salt'])),
    nonce: decodeBase64(requiredString(record, ['nonce', 'Nonce'])),
    tag: decodeBase64(requiredString(record, ['tag', 'Tag'])),
    encRsaParams: decodeBase64(requiredString(record, ['encRsaParams', 'EncRsaParams', 'encRSAParams'])),
  }
}

function envelopeFromXml(source: string): KeyEnvelope {
  const read = (name: string) => {
    const match = new RegExp(`<${name}\\b[^>]*>([\\s\\S]*?)</${name}>`, 'i').exec(source)
    if (!match?.[1]) throw new Error(`Key envelope is missing ${name}`)
    return decodeBase64(decodeXml(match[1].trim()))
  }
  return {
    salt: read('Salt'),
    nonce: read('Nonce'),
    tag: read('Tag'),
    encRsaParams: read('EncRsaParams'),
  }
}

function requiredString(record: Record<string, unknown>, names: string[]): string {
  for (const name of names) {
    const value = record[name]
    if (typeof value === 'string' && value.trim()) return value.trim()
  }
  throw new Error(`Key envelope is missing ${names[0]}`)
}

function decodeXml(value: string): string {
  return value
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&apos;/g, "'")
    .replace(/&amp;/g, '&')
}

function os2ip(bytes: Uint8Array): bigint {
  let value = 0n
  for (const byte of bytes) value = (value << 8n) + BigInt(byte)
  return value
}

function i2osp(value: bigint, length: number): Uint8Array {
  if (value < 0n) throw new Error('RSA integer is negative')
  const out = new Uint8Array(length)
  let remaining = value
  for (let i = length - 1; i >= 0; i--) {
    out[i] = Number(remaining & 0xffn)
    remaining >>= 8n
  }
  if (remaining !== 0n) throw new Error('RSA integer does not fit the modulus')
  return out
}

function modPow(base: bigint, exponent: bigint, modulus: bigint): bigint {
  if (modulus <= 0n) throw new Error('RSA modulus is invalid')
  let result = 1n
  let factor = base % modulus
  let exp = exponent
  while (exp > 0n) {
    if (exp & 1n) result = (result * factor) % modulus
    exp >>= 1n
    factor = (factor * factor) % modulus
  }
  return result
}
