import type { ResultPage } from '../api/results'

interface ResultTableProps {
  page: ResultPage
  selectedId: number | null
  decryptedIds: ReadonlySet<number>
  onSelect: (resultId: number) => void
  onPage: (page: number) => void
}

export function ResultTable({ page, selectedId, decryptedIds, onSelect, onPage }: ResultTableProps) {
  const lastPage = Math.max(0, Math.ceil(page.totalElements / page.size) - 1)
  return (
    <div className="space-y-3">
      <div className="overflow-x-auto rounded border border-stone-300 bg-white">
        <table className="w-full border-collapse text-left text-sm">
          <thead className="bg-[#1f4e79] text-white">
            <tr>
              <th className="px-3 py-2 font-medium">Result ID</th>
              <th className="px-3 py-2 font-medium">Admin time</th>
              <th className="px-3 py-2 font-medium">Status</th>
            </tr>
          </thead>
          <tbody>
            {page.content.length === 0 ? (
              <tr>
                <td className="px-3 py-4 text-stone-600" colSpan={3}>
                  No results for this test, or it is not owned by this account.
                </td>
              </tr>
            ) : (
              page.content.map((row) => (
                <tr
                  key={row.resultId}
                  className={row.resultId === selectedId ? 'bg-amber-50' : 'odd:bg-stone-50'}
                >
                  <td className="px-3 py-2">
                    <button className="underline" type="button" onClick={() => onSelect(row.resultId)}>
                      {row.resultId}
                    </button>
                  </td>
                  <td className="px-3 py-2">{row.adminTime.replace('T', ' ')}</td>
                  <td className="px-3 py-2">{decryptedIds.has(row.resultId) ? 'Decrypted' : 'Encrypted'}</td>
                </tr>
              ))
            )}
          </tbody>
        </table>
      </div>
      <div className="flex items-center gap-3 text-sm">
        <button
          className="rounded border border-stone-400 px-3 py-1 disabled:opacity-40"
          type="button"
          disabled={page.page <= 0}
          onClick={() => onPage(page.page - 1)}
        >
          Previous
        </button>
        <span>
          Page {page.page + 1} of {lastPage + 1} · {page.totalElements} results
        </span>
        <button
          className="rounded border border-stone-400 px-3 py-1 disabled:opacity-40"
          type="button"
          disabled={page.page >= lastPage || page.totalElements === 0}
          onClick={() => onPage(page.page + 1)}
        >
          Next
        </button>
      </div>
    </div>
  )
}
