import { constants, generateKeyPairSync, publicEncrypt, randomBytes } from 'node:crypto'

import { describe, expect, it } from 'vitest'

import { decodeBase64, encodeBase64, toArrayBuffer } from './bytes'
import {
  PAYLOAD_HEADER_LENGTH,
  decodeRsaParameters,
  decryptPayload,
  encodePayload,
  encodeRsaParameters,
  parseKeyEnvelope,
  rsaPkcs1Decrypt,
  splitPayload,
  unlockPrivateKey,
  type RsaPrivateKey,
} from './decrypt'

describe('payload envelope', () => {
  it('splits the 284-byte header the service stores', () => {
    const parts = {
      wrappedKey: new Uint8Array(256).fill(7),
      tag: new Uint8Array(16).fill(1),
      nonce: new Uint8Array(12).fill(2),
      ciphertext: Uint8Array.of(9, 8, 7),
    }
    const split = splitPayload(encodePayload(parts))
    expect(PAYLOAD_HEADER_LENGTH).toBe(284)
    expect(split.wrappedKey).toEqual(parts.wrappedKey)
    expect(split.tag).toEqual(parts.tag)
    expect(split.nonce).toEqual(parts.nonce)
    expect(split.ciphertext).toEqual(parts.ciphertext)
  })

  it('rejects a short payload', () => {
    expect(() => splitPayload(encodeBase64(new Uint8Array(283)))).toThrow(/at least 284/)
  })
})

describe('RSA parameter block', () => {
  it('round-trips the .NET BinaryWriter layout', () => {
    const key = fakeKey()
    const decoded = decodeRsaParameters(encodeRsaParameters(key))
    expect(decoded.n).toEqual(key.n)
    expect(decoded.d).toEqual(key.d)
    expect(decoded.inverseQ).toEqual(key.inverseQ)
    expect(encodeRsaParameters(key).slice(0, 4)).toEqual(Uint8Array.of(key.n.length, 0, 0, 0))
  })
})

describe('PKCS#1 v1.5 unwrap', () => {
  it('recovers a 32-byte AES key wrapped the way the server wraps it', () => {
    const { publicKey, privateKey } = generateKeyPairSync('rsa', { modulusLength: 2048 })
    const aesKey = randomBytes(32)
    const wrapped = publicEncrypt({ key: publicKey, padding: constants.RSA_PKCS1_PADDING }, aesKey)
    const jwk = privateKey.export({ format: 'jwk' }) as Record<string, string>
    const recovered = rsaPkcs1Decrypt(keyFromJwk(jwk), new Uint8Array(wrapped))
    expect(recovered).toEqual(new Uint8Array(aesKey))
  })
})

describe('results key unlock', () => {
  it('derives the AES key with Argon2id and unwraps RSAParameters', async () => {
    const password = 'correct horse'
    const key = fakeKey()
    const plain = encodeRsaParameters(key)
    const salt = randomBytes(16)
    const nonce = randomBytes(12)
    const derived = new Uint8Array(
      await (await import('hash-wasm')).argon2id({
        password,
        salt,
        parallelism: 4,
        iterations: 3,
        memorySize: 64 * 1024,
        hashLength: 32,
        outputType: 'binary',
      }),
    )
    const sealed = await aesGcmEncrypt(derived, nonce, plain)
    const envelope = {
      salt: new Uint8Array(salt),
      nonce: new Uint8Array(nonce),
      tag: sealed.tag,
      encRsaParams: sealed.ciphertext,
    }

    const unlocked = await unlockPrivateKey(password, envelope)
    expect(unlocked.n).toEqual(key.n)
    expect(unlocked.d).toEqual(key.d)
    await expect(unlockPrivateKey('wrong password', envelope)).rejects.toThrow(/did not unlock/)
  })

  it('reads a Crypt XML envelope', () => {
    const envelope = parseKeyEnvelope(`
      <Crypt>
        <Salt>${encodeBase64(Uint8Array.of(1, 2))}</Salt>
        <Nonce>${encodeBase64(Uint8Array.of(3))}</Nonce>
        <Tag>${encodeBase64(Uint8Array.of(4))}</Tag>
        <EncRsaParams>${encodeBase64(Uint8Array.of(5, 6))}</EncRsaParams>
      </Crypt>
    `)
    expect(envelope.salt).toEqual(Uint8Array.of(1, 2))
    expect(envelope.encRsaParams).toEqual(Uint8Array.of(5, 6))
  })
})

describe('result payload', () => {
  it('RSA-unwraps the AES key and AES-GCM decrypts the ResultSet bytes', async () => {
    const { publicKey, privateKey } = generateKeyPairSync('rsa', { modulusLength: 2048 })
    const jwk = privateKey.export({ format: 'jwk' }) as Record<string, string>
    const aesKey = randomBytes(32)
    const nonce = randomBytes(12)
    const xml = utf8('<ResultSet></ResultSet>')
    const sealed = await aesGcmEncrypt(aesKey, nonce, xml)
    const wrapped = publicEncrypt({ key: publicKey, padding: constants.RSA_PKCS1_PADDING }, aesKey)
    const payload = encodePayload({
      wrappedKey: new Uint8Array(wrapped),
      tag: sealed.tag,
      nonce: new Uint8Array(nonce),
      ciphertext: sealed.ciphertext,
    })

    const plain = await decryptPayload(payload, keyFromJwk(jwk))
    expect(new TextDecoder().decode(plain)).toBe('<ResultSet></ResultSet>')
  })
})

function fakeKey(): RsaPrivateKey {
  return {
    n: Uint8Array.of(9, 8, 7),
    e: Uint8Array.of(1, 0, 1),
    d: Uint8Array.of(4, 5),
    p: Uint8Array.of(2),
    q: Uint8Array.of(3),
    dp: Uint8Array.of(6),
    dq: Uint8Array.of(7),
    inverseQ: Uint8Array.of(8, 8),
  }
}

function keyFromJwk(jwk: Record<string, string>): RsaPrivateKey {
  const part = (name: string) => b64url(jwk[name] ?? '')
  return {
    n: part('n'),
    e: part('e'),
    d: part('d'),
    p: part('p'),
    q: part('q'),
    dp: part('dp'),
    dq: part('dq'),
    inverseQ: part('qi'),
  }
}

function b64url(value: string): Uint8Array {
  const pad = value.length % 4 === 0 ? '' : '='.repeat(4 - (value.length % 4))
  return decodeBase64(value.replace(/-/g, '+').replace(/_/g, '/') + pad)
}

function utf8(value: string): Uint8Array {
  return new TextEncoder().encode(value)
}

async function aesGcmEncrypt(keyBytes: Uint8Array, nonce: Uint8Array, plain: Uint8Array) {
  const key = await crypto.subtle.importKey('raw', toArrayBuffer(keyBytes), 'AES-GCM', false, ['encrypt'])
  const combined = new Uint8Array(
    await crypto.subtle.encrypt({ name: 'AES-GCM', iv: toArrayBuffer(nonce) }, key, toArrayBuffer(plain)),
  )
  return { ciphertext: combined.slice(0, -16), tag: combined.slice(-16) }
}
