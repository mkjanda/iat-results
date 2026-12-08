import { type FormEvent, useState } from 'react'

import { login, useSession } from '../auth/session'

const PRODUCT_KEY = /^[A-Z0-9]{20}$/

export function Login() {
  const { message } = useSession()
  const [productKey, setProductKey] = useState('')
  const [email, setEmail] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const submit = async (event: FormEvent) => {
    event.preventDefault()
    const key = productKey.trim().toUpperCase()
    const address = email.trim()
    if (!PRODUCT_KEY.test(key)) {
      setError('Product key must be 20 letters or digits.')
      return
    }
    if (!address.includes('@')) {
      setError('Enter the email on the account.')
      return
    }
    setError(null)
    setBusy(true)
    try {
      await login(key, address)
    } catch (caught) {
      setError(caught instanceof Error ? caught.message : 'Could not sign in')
    } finally {
      setBusy(false)
    }
  }

  return (
    <main className="mx-auto flex min-h-screen max-w-lg flex-col justify-center px-6 py-12">
      <p className="text-sm font-semibold tracking-wide text-[#1f4e79]">IAT Results</p>
      <h1 className="mt-2 text-3xl font-semibold">Sign in</h1>
      <p className="mt-3 text-sm leading-6 text-stone-700">
        Use the product key and email for the account. The browser keeps a session cookie. The results password
        is never entered on this screen.
      </p>
      <div className="mt-4 rounded border border-stone-300 bg-white/70 px-4 py-3 text-sm leading-6 text-stone-700">
        <p className="font-medium text-stone-900">Where to find the product key</p>
        <p className="mt-1">
          Open IAT Design and go to the Deploy tab. The key is on the account bar. Use Copy to put it on the
          clipboard.
        </p>
        <p className="mt-2">
          The same key is the <span className="font-mono text-xs">IATProductCode</span> value in{' '}
          <span className="font-mono text-xs">LocalStorage.xml</span> or{' '}
          <span className="font-mono text-xs">IATDesign.xml</span>, in this folder:
        </p>
        <code className="mt-1 block break-all font-mono text-xs">%USERPROFILE%\AppData\Local\IATSoftware</code>
      </div>
      <form className="mt-6 space-y-3" onSubmit={(event) => void submit(event)}>
        <label className="block text-sm font-medium" htmlFor="productKey">
          Product key
          <input
            id="productKey"
            className="mt-1 w-full rounded border border-stone-400 bg-white px-3 py-2 font-mono tracking-wide uppercase"
            autoComplete="off"
            spellCheck={false}
            maxLength={20}
            value={productKey}
            onChange={(event) => setProductKey(event.target.value.toUpperCase().replace(/[^A-Z0-9]/g, ''))}
          />
        </label>
        <label className="block text-sm font-medium" htmlFor="email">
          Email
          <input
            id="email"
            className="mt-1 w-full rounded border border-stone-400 bg-white px-3 py-2"
            type="email"
            autoComplete="username"
            value={email}
            onChange={(event) => setEmail(event.target.value)}
          />
        </label>
        {error ? <p className="text-sm text-red-800">{error}</p> : null}
        {message ? <p className="text-sm text-red-800">{message}</p> : null}
        <button className="rounded bg-[#1f4e79] px-4 py-2 text-white disabled:opacity-60" type="submit" disabled={busy}>
          {busy ? 'Signing in…' : 'Sign in'}
        </button>
      </form>
    </main>
  )
}
