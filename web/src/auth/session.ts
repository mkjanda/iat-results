import { useSyncExternalStore } from 'react'

import { apiBase, problemMessage } from '../api/http'

export type SessionStatus = 'checking' | 'signed-in' | 'signed-out'

interface SessionSnapshot {
  status: SessionStatus
  message: string | null
}

let status: SessionStatus = 'checking'
let message: string | null = null
let snapshot: SessionSnapshot = { status, message }
const listeners = new Set<() => void>()

function publish(): void {
  snapshot = { status, message }
  for (const listener of listeners) listener()
}

function subscribe(listener: () => void): () => void {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

function getSnapshot(): SessionSnapshot {
  return snapshot
}

export function markSignedOut(nextMessage: string | null = null): void {
  status = 'signed-out'
  message = nextMessage
  publish()
}

export async function login(productKey: string, email: string): Promise<void> {
  const response = await fetch(`${apiBase()}/login`, {
    method: 'POST',
    credentials: 'include',
    headers: { Accept: 'application/json', 'Content-Type': 'application/json' },
    body: JSON.stringify({ productKey, email }),
  })
  if (!response.ok) throw new Error(await problemMessage(response))
  status = 'signed-in'
  message = null
  publish()
}

export async function logout(): Promise<void> {
  await fetch(`${apiBase()}/logout`, { method: 'POST', credentials: 'include' }).catch(() => undefined)
  markSignedOut(null)
}

export function useSession(): SessionSnapshot {
  return useSyncExternalStore(subscribe, getSnapshot, getSnapshot)
}

void fetch(`${apiBase()}/session`, { credentials: 'include' })
  .then((response) => {
    status = response.ok ? 'signed-in' : 'signed-out'
    publish()
  })
  .catch(() => {
    status = 'signed-out'
    publish()
  })
