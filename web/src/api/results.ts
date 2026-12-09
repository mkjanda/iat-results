import { markSignedOut } from '../auth/session'
import { apiBase, problemMessage } from './http'

export class AuthError extends Error {
  constructor(message = 'The session is not authorized.') {
    super(message)
    this.name = 'AuthError'
  }
}

export interface CreateResultRequest {
  testId: number
  payload: string
}

export interface ResultResponse {
  resultId: number
  testId: number
  payload: string
  adminTime: string
}

export interface ResultPage {
  content: ResultResponse[]
  page: number
  size: number
  totalElements: number
}

export interface EncryptionKeyResponse {
  testId: number
  salt: string
  nonce: string
  tag: string
  encRsaParams: string
}

export async function createResult(
  idempotencyKey: string,
  body: CreateResultRequest,
): Promise<ResultResponse> {
  return request<ResultResponse>('/results', {
    method: 'POST',
    headers: {
      'Content-Type': 'application/json',
      'Idempotency-Key': idempotencyKey,
    },
    body: JSON.stringify(body),
  })
}

export async function getResult(resultId: number): Promise<ResultResponse> {
  return request<ResultResponse>(`/results/${resultId}`)
}

export async function getEncryptionKey(testId: number): Promise<EncryptionKeyResponse> {
  const params = new URLSearchParams({ testId: String(testId) })
  return request<EncryptionKeyResponse>(`/results/encryption-key?${params.toString()}`)
}

export async function listResults(testId: number, page = 0, size = 20): Promise<ResultPage> {
  const params = new URLSearchParams({
    testId: String(testId),
    page: String(page),
    size: String(size),
  })
  return request<ResultPage>(`/results?${params.toString()}`)
}

export async function listAllResults(testId: number): Promise<ResultResponse[]> {
  const size = 100
  const first = await listResults(testId, 0, size)
  const rows = [...first.content]
  const pages = Math.ceil(first.totalElements / size)
  for (let page = 1; page < pages; page++) {
    const next = await listResults(testId, page, size)
    rows.push(...next.content)
  }
  return rows
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const response = await fetch(`${apiBase()}${path}`, {
    ...init,
    credentials: 'include',
    headers: {
      Accept: 'application/json',
      ...init.headers,
    },
  })
  if (response.status === 401) {
    markSignedOut('Sign in again.')
    throw new AuthError('The session was rejected.')
  }
  if (!response.ok) {
    throw new Error(await problemMessage(response))
  }
  if (response.status === 204) return undefined as T
  return (await response.json()) as T
}
