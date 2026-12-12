export function apiBase(): string {
  const origin = (import.meta.env.VITE_BFF_URL ?? '').replace(/\/$/, '')
  return `${origin}/bff-api`
}

export async function problemMessage(response: Response): Promise<string> {
  try {
    const body = (await response.json()) as { title?: string; detail?: string }
    return body.detail || body.title || `Request failed (${response.status})`
  } catch {
    return `Request failed (${response.status})`
  }
}
