import * as XLSX from 'xlsx'
import { describe, expect, it } from 'vitest'

import type { ResultSet } from '../crypto/resultSet'
import { buildWorkbook } from './export'

describe('buildWorkbook', () => {
  it('builds the designer sheets in memory', async () => {
    const resultSet: ResultSet = {
      numElements: 1,
      surveys: [{ surveyName: 'Before', answers: ['yes', '4'] }],
      trials: [
        { blockNum: 3, itemNum: 1, responseTime: 400, presentationNum: 1, error: false },
        { blockNum: 3, itemNum: 1, responseTime: 600, presentationNum: 2, error: false },
        { blockNum: 6, itemNum: 1, responseTime: 800, presentationNum: 3, error: false },
        { blockNum: 6, itemNum: 1, responseTime: 1000, presentationNum: 4, error: false },
        { blockNum: 4, itemNum: 1, responseTime: 500, presentationNum: 5, error: false },
        { blockNum: 4, itemNum: 1, responseTime: 700, presentationNum: 6, error: false },
        { blockNum: 7, itemNum: 1, responseTime: 900, presentationNum: 7, error: false },
        { blockNum: 7, itemNum: 1, responseTime: 1100, presentationNum: 8, error: false },
      ],
    }
    const blob = buildWorkbook([{ resultId: 42, adminTime: '2026-12-06T16:16:00', resultSet }])
    const workbook = XLSX.read(new Uint8Array(await blob.arrayBuffer()), { type: 'array' })
    expect(workbook.SheetNames).toEqual([
      'Summary',
      'Survey',
      'Latencies',
      'Block 1',
      'Block 2',
      'Block 3',
      'Block 4',
      'Block 5',
      'Block 6',
      'Block 7',
      'Block means',
      'Notes',
    ])
    const summary = XLSX.utils.sheet_to_json<(string | number)[]>(workbook.Sheets.Summary!, { header: 1 })
    expect(summary[0]).toContain('Before Q1')
    expect(summary[0]).toContain('IAT D')
    expect(summary[1]?.[0]).toBe(42)
  })
})
