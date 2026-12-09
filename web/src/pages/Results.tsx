import { useQuery } from '@tanstack/react-query'
import { type FormEvent, useMemo, useState } from 'react'

import { getEncryptionKey, listAllResults, listResults, type ResultResponse } from '../api/results'
import { logout } from '../auth/session'
import { ResultTable } from '../components/ResultTable'
import {
  decryptPayload,
  parseKeyEnvelope,
  unlockPrivateKey,
  type KeyEnvelope,
  type RsaPrivateKey,
} from '../crypto/decrypt'
import { parseResultSetXml } from '../crypto/resultSet'
import { computeD } from '../excel/dscore'
import { buildWorkbook, downloadWorkbook, type DecryptedAdministration } from '../excel/export'

interface DecryptedRow extends DecryptedAdministration {
  error: string | null
}

const PAGE_SIZE = 20

export function Results() {
  const [testIdInput, setTestIdInput] = useState('')
  const [testId, setTestId] = useState<number | null>(null)
  const [loadId, setLoadId] = useState(0)
  const [page, setPage] = useState(0)
  const [selectedId, setSelectedId] = useState<number | null>(null)
  const [envelope, setEnvelope] = useState<KeyEnvelope | null>(null)
  const [password, setPassword] = useState('')
  const [privateKey, setPrivateKey] = useState<RsaPrivateKey | null>(null)
  const [decrypted, setDecrypted] = useState<DecryptedRow[]>([])
  const [busy, setBusy] = useState<string | null>(null)
  const [formError, setFormError] = useState<string | null>(null)
  const [showUnlock, setShowUnlock] = useState(false)
  const [pendingIds, setPendingIds] = useState<number[] | 'all' | null>(null)

  const query = useQuery({
    queryKey: ['results', testId, page, PAGE_SIZE, loadId],
    queryFn: () => listResults(testId ?? 0, page, PAGE_SIZE),
    enabled: testId != null,
  })

  const decryptedIds = useMemo(
    () => new Set(decrypted.filter((row) => row.error == null).map((row) => row.resultId)),
    [decrypted],
  )
  const selected = decrypted.find((row) => row.resultId === selectedId && row.error == null) ?? null

  const loadTest = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault()
    const field = event.currentTarget.elements.namedItem('testId')
    const raw = (field instanceof HTMLInputElement ? field.value : testIdInput).trim()
    if (!/^[1-9][0-9]*$/.test(raw)) {
      setFormError('Enter a positive whole test id.')
      return
    }
    const parsed = Number(raw)
    if (!Number.isSafeInteger(parsed)) {
      setFormError('Enter a positive whole test id.')
      return
    }
    setTestIdInput(raw)
    setFormError(null)
    setTestId(parsed)
    setLoadId((current) => current + 1)
    setPage(0)
    setSelectedId(null)
    setDecrypted([])
    setEnvelope(null)
    setPrivateKey(null)
  }

  const requestDecrypt = (target: number[] | 'all') => {
    setFormError(null)
    if (!privateKey) {
      setPendingIds(target)
      setShowUnlock(true)
      return
    }
    void runDecrypt(target, privateKey)
  }

  const loadEnvelope = async (id: number | null): Promise<KeyEnvelope> => {
    if (id == null) throw new Error('Load a test first.')
    return parseKeyEnvelope(JSON.stringify(await getEncryptionKey(id)))
  }

  const unlock = async (event: FormEvent) => {
    event.preventDefault()
    const token = password
    setPassword('')
    setFormError(null)
    setBusy('Unlocking the results key…')
    try {
      const nextEnvelope = envelope ?? (await loadEnvelope(testId))
      const key = await unlockPrivateKey(token, nextEnvelope)
      setEnvelope(nextEnvelope)
      setPrivateKey(key)
      setShowUnlock(false)
      const target = pendingIds
      setPendingIds(null)
      if (target) await runDecrypt(target, key)
    } catch (caught) {
      setFormError(caught instanceof Error ? caught.message : 'Could not unlock the results key')
    } finally {
      setBusy(null)
    }
  }

  const runDecrypt = async (target: number[] | 'all', key: RsaPrivateKey) => {
    if (testId == null) return
    setBusy(target === 'all' ? 'Loading results…' : 'Decrypting…')
    try {
      const source =
        target === 'all' ? await listAllResults(testId) : rowsOnPage(query.data?.content ?? [], target)
      const next: DecryptedRow[] = []
      for (let index = 0; index < source.length; index++) {
        const row = source[index]
        if (!row) continue
        setBusy(`Decrypting ${index + 1} of ${source.length}…`)
        next.push(await decryptRow(row, key))
      }
      setDecrypted((current) => mergeRows(current, next))
      const first = next.find((row) => row.error == null)
      if (first) setSelectedId(first.resultId)
    } catch (caught) {
      setFormError(caught instanceof Error ? caught.message : 'Could not load results')
    } finally {
      setBusy(null)
    }
  }

  const exportExcel = () => {
    const rows = decrypted.filter((row) => row.error == null)
    if (rows.length === 0 || testId == null) return
    downloadWorkbook(buildWorkbook(rows), `iat-results-${testId}.xlsx`)
  }

  const lock = () => {
    setPrivateKey(null)
    setDecrypted([])
    setSelectedId(null)
    setPassword('')
  }

  return (
    <main className="mx-auto max-w-5xl px-6 py-8">
      <header className="flex items-start justify-between gap-4">
        <div>
          <p className="text-sm font-semibold tracking-wide text-[#1f4e79]">IAT Results</p>
          <h1 className="text-2xl font-semibold">Encrypted administrations</h1>
          <p className="mt-2 max-w-2xl text-sm leading-6 text-stone-700">
            Ciphertext comes from the BFF. The results password and the decrypted survey answers stay in this
            tab. Reloading the page drops them. The session cookie keeps you signed in.
          </p>
        </div>
        <button className="rounded border border-stone-400 px-3 py-1 text-sm" type="button" onClick={() => void logout()}>
          Sign out
        </button>
      </header>

      <form className="mt-6 flex flex-wrap items-end gap-3" onSubmit={loadTest}>
        <label className="text-sm font-medium" htmlFor="testId">
          Test ID
          <input
            id="testId"
            name="testId"
            className="mt-1 block w-40 rounded border border-stone-400 bg-white px-3 py-2"
            inputMode="numeric"
            autoComplete="off"
            placeholder="Test id"
            value={testIdInput}
            onChange={(event) => {
              setTestIdInput(event.target.value)
              setFormError(null)
            }}
          />
        </label>
        <button className="rounded bg-[#1f4e79] px-4 py-2 text-white" type="submit">
          Load results
        </button>
      </form>
      {formError ? <p className="mt-3 text-sm text-red-800">{formError}</p> : null}

      {testId != null ? (
        <section className="mt-6 space-y-4">
          {query.isFetching ? <p className="text-sm">Loading…</p> : null}
          {query.isError ? (
            <p className="text-sm text-red-800">{query.error instanceof Error ? query.error.message : 'Could not load results'}</p>
          ) : null}
          {query.data ? (
            <ResultTable
              page={query.data}
              selectedId={selectedId}
              decryptedIds={decryptedIds}
              onSelect={(resultId) => {
                setSelectedId(resultId)
                if (!decryptedIds.has(resultId)) requestDecrypt([resultId])
              }}
              onPage={setPage}
            />
          ) : null}
          <div className="flex flex-wrap gap-3">
            <button
              className="rounded border border-stone-400 px-3 py-2 text-sm disabled:opacity-40"
              type="button"
              disabled={!query.data || query.data.totalElements === 0 || busy != null}
              onClick={() => requestDecrypt('all')}
            >
              Decrypt all
            </button>
            <button
              className="rounded border border-stone-400 px-3 py-2 text-sm disabled:opacity-40"
              type="button"
              disabled={decryptedIds.size === 0}
              onClick={exportExcel}
            >
              Export Excel
            </button>
            <button
              className="rounded border border-stone-400 px-3 py-2 text-sm disabled:opacity-40"
              type="button"
              disabled={privateKey == null && decrypted.length === 0}
              onClick={lock}
            >
              Lock
            </button>
            {busy ? <p className="self-center text-sm">{busy}</p> : null}
          </div>
          {decrypted
            .filter((row) => row.error)
            .map((row) => (
              <p key={row.resultId} className="text-sm text-red-800">
                Result {row.resultId}: {row.error}
              </p>
            ))}
          {selected ? <DecryptedView row={selected} /> : null}
        </section>
      ) : null}

      {showUnlock ? (
        <form
          className="fixed inset-0 flex items-center justify-center bg-stone-900/40 p-4"
          onSubmit={(event) => void unlock(event)}
        >
          <div className="w-full max-w-lg rounded bg-[#f3f0e8] p-5 shadow-lg">
            <h2 className="text-lg font-semibold">Unlock results</h2>
            <p className="mt-2 text-sm leading-6 text-stone-700">
              The password decrypts this test&apos;s encryption key in the browser. The password is not sent to
              the server.
            </p>
            {formError ? <p className="mt-3 text-sm text-red-800">{formError}</p> : null}
            <label className="mt-4 block text-sm font-medium" htmlFor="password">
              Results password
              <input
                id="password"
                className="mt-1 w-full rounded border border-stone-400 bg-white px-3 py-2"
                type="password"
                autoComplete="off"
                value={password}
                onChange={(event) => setPassword(event.target.value)}
              />
            </label>
            <div className="mt-4 flex gap-3">
              <button className="rounded bg-[#1f4e79] px-4 py-2 text-white" type="submit" disabled={busy != null}>
                Unlock
              </button>
              <button
                className="rounded border border-stone-400 px-4 py-2"
                type="button"
                onClick={() => {
                  setPassword('')
                  setShowUnlock(false)
                  setPendingIds(null)
                }}
              >
                Cancel
              </button>
            </div>
          </div>
        </form>
      ) : null}
    </main>
  )
}

function DecryptedView({ row }: { row: DecryptedAdministration }) {
  const score = computeD(row.resultSet.trials)
  return (
    <section className="rounded border border-stone-300 bg-white p-4">
      <h2 className="text-lg font-semibold">Result {row.resultId}</h2>
      <p className="mt-1 text-sm text-stone-700">
        {score.included && score.d != null
          ? `D = ${score.d.toFixed(3)} · avg RT ${Math.round(score.averageRt ?? 0)} ms · ${score.errorCount} errors`
          : `Not scored${score.exclusionReason ? `: ${score.exclusionReason}` : ''} · ${score.errorCount} errors`}
      </p>
      <div className="mt-4 space-y-3">
        {row.resultSet.surveys.map((survey) => (
          <div key={survey.surveyName}>
            <h3 className="font-medium">{survey.surveyName}</h3>
            <ol className="list-decimal pl-5 text-sm">
              {survey.answers.map((answer, index) => (
                <li key={`${survey.surveyName}-${index}`}>{answer}</li>
              ))}
            </ol>
          </div>
        ))}
      </div>
      <div className="mt-4 overflow-x-auto">
        <table className="w-full border-collapse text-left text-sm">
          <thead>
            <tr className="border-b border-stone-300">
              <th className="py-1 pr-3">#</th>
              <th className="py-1 pr-3">Block</th>
              <th className="py-1 pr-3">Item</th>
              <th className="py-1 pr-3">Latency (ms)</th>
              <th className="py-1">Error</th>
            </tr>
          </thead>
          <tbody>
            {[...row.resultSet.trials]
              .sort((a, b) => a.presentationNum - b.presentationNum)
              .map((trial) => (
                <tr key={trial.presentationNum} className="border-b border-stone-100">
                  <td className="py-1 pr-3">{trial.presentationNum}</td>
                  <td className="py-1 pr-3">{trial.blockNum}</td>
                  <td className="py-1 pr-3">{trial.itemNum}</td>
                  <td className="py-1 pr-3">{trial.responseTime}</td>
                  <td className="py-1">{trial.error ? 'yes' : 'no'}</td>
                </tr>
              ))}
          </tbody>
        </table>
      </div>
    </section>
  )
}

async function decryptRow(row: ResultResponse, key: RsaPrivateKey): Promise<DecryptedRow> {
  try {
    const plain = await decryptPayload(row.payload, key)
    return {
      resultId: row.resultId,
      adminTime: row.adminTime,
      resultSet: parseResultSetXml(new TextDecoder().decode(plain)),
      error: null,
    }
  } catch (caught) {
    return {
      resultId: row.resultId,
      adminTime: row.adminTime,
      resultSet: { surveys: [], trials: [], numElements: null },
      error: caught instanceof Error ? caught.message : 'Could not decrypt this result',
    }
  }
}

function rowsOnPage(content: ResultResponse[], ids: number[]): ResultResponse[] {
  const wanted = new Set(ids)
  return content.filter((row) => wanted.has(row.resultId))
}

function mergeRows(current: DecryptedRow[], next: DecryptedRow[]): DecryptedRow[] {
  const byId = new Map(current.map((row) => [row.resultId, row]))
  for (const row of next) byId.set(row.resultId, row)
  return [...byId.values()]
}
