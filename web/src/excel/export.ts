/**
 * Decrypted administrations → .xlsx Blob. Built entirely in memory.
 *
 * Input rows:
 *   { resultId, adminTime, resultSet }
 *   resultSet.surveys[]: { surveyName, answers[] }
 *   resultSet.trials[]: { blockNum, itemNum, responseTime, presentationNum, error }
 *
 * Sheets follow the designer export:
 *   Summary     — per administration D (Greenwald 2003 improved), avg RT, error counts, survey answers
 *   Survey      — one row per answer
 *   Latencies   — every trial
 *   Block 1..7  — latencies for that block
 *   Block means — N, mean ms, and errors per block
 *   Notes       — scoring rules
 *
 * No network call. The password and plaintext are not arguments beyond the already-decrypted rows.
 */

import * as XLSX from 'xlsx'

import type { ResultSet, SurveyAnswers, Trial } from '../crypto/resultSet'
import { computeD, type DScore } from './dscore'

export interface DecryptedAdministration {
  resultId: number
  adminTime: string
  resultSet: ResultSet
}

const SURVEY_TEXT = new Set(['Unanswered', 'Unaswered', 'NULL'])

export function buildWorkbook(rows: DecryptedAdministration[]): Blob {
  const scored = rows.map((row) => ({ row, score: computeD(row.resultSet.trials) }))
  const surveyColumns = discoverSurveyColumns(rows.map((row) => row.resultSet.surveys))
  const workbook = XLSX.utils.book_new()
  XLSX.utils.book_append_sheet(workbook, summarySheet(scored, surveyColumns), 'Summary')
  XLSX.utils.book_append_sheet(workbook, surveySheet(rows), 'Survey')
  XLSX.utils.book_append_sheet(workbook, latencySheet(rows), 'Latencies')
  for (let block = 1; block <= 7; block++) {
    XLSX.utils.book_append_sheet(workbook, blockSheet(rows, block), `Block ${block}`)
  }
  XLSX.utils.book_append_sheet(workbook, blockMeansSheet(scored), 'Block means')
  XLSX.utils.book_append_sheet(workbook, notesSheet(), 'Notes')
  const bytes = XLSX.write(workbook, { bookType: 'xlsx', type: 'array' }) as ArrayBuffer
  return new Blob([bytes], {
    type: 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
  })
}

export function downloadWorkbook(blob: Blob, filename: string): void {
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  link.click()
  URL.revokeObjectURL(url)
}

interface SurveyColumn {
  surveyName: string
  itemIndex: number
  header: string
}

function discoverSurveyColumns(surveys: SurveyAnswers[][]): SurveyColumn[] {
  const seen = new Set<string>()
  const columns: SurveyColumn[] = []
  for (const row of surveys) {
    row.forEach((survey, surveyIndex) => {
      const name = survey.surveyName.trim() || `Survey ${surveyIndex + 1}`
      survey.answers.forEach((_, itemIndex) => {
        const header = `${name} Q${itemIndex + 1}`
        if (seen.has(header)) return
        seen.add(header)
        columns.push({ surveyName: name, itemIndex, header })
      })
    })
  }
  return columns
}

function summarySheet(
  scored: { row: DecryptedAdministration; score: DScore }[],
  columns: SurveyColumn[],
): XLSX.WorkSheet {
  const headers = [
    'Result ID',
    'Admin time',
    ...columns.map((column) => column.header),
    'IAT D',
    'D practice (B6−B3)',
    'D test (B7−B4)',
    'Included',
    'Exclusion reason',
    'Error count',
    'Avg RT (ms)',
    'Trials',
    'Trials used',
    'Dropped >10s',
    'Trials <300ms',
  ]
  const body = scored.map(({ row, score }) => {
    const answers = flattenAnswers(row.resultSet.surveys)
    return [
      row.resultId,
      formatAdminTime(row.adminTime),
      ...columns.map((column) => answerCell(answers.get(`${column.surveyName}\0${column.itemIndex}`))),
      score.d,
      score.dPractice,
      score.dTest,
      score.included,
      score.exclusionReason ?? '',
      score.errorCount,
      score.averageRt,
      score.trialCount,
      score.trialsUsed,
      score.droppedOver10000,
      score.fastUnder300,
    ]
  })
  const included = scored.map((item) => item.score).filter((score) => score.included && score.d != null)
  if (included.length > 0) {
    const mean = included.reduce((sum, score) => sum + (score.d ?? 0), 0) / included.length
    const meanRow: (string | number | boolean | null)[] = Array(headers.length).fill('')
    meanRow[0] = 'Mean D (included)'
    meanRow[2 + columns.length] = mean
    body.push(meanRow)
  }
  return XLSX.utils.aoa_to_sheet([headers, ...body])
}

function surveySheet(rows: DecryptedAdministration[]): XLSX.WorkSheet {
  const body: (string | number)[][] = [['Result ID', 'Admin time', 'Survey', 'Question', 'Answer']]
  for (const row of rows) {
    row.resultSet.surveys.forEach((survey, surveyIndex) => {
      const name = survey.surveyName.trim() || `Survey ${surveyIndex + 1}`
      survey.answers.forEach((answer, index) => {
        body.push([row.resultId, formatAdminTime(row.adminTime), name, index + 1, answer])
      })
    })
  }
  return XLSX.utils.aoa_to_sheet(body)
}

function latencySheet(rows: DecryptedAdministration[]): XLSX.WorkSheet {
  return XLSX.utils.aoa_to_sheet([
    ['Result ID', 'Presentation #', 'Block', 'Item #', 'Latency (ms)', 'Error'],
    ...rows.flatMap((row) =>
      [...row.resultSet.trials]
        .sort((a, b) => a.presentationNum - b.presentationNum)
        .map((trial) => trialRow(row.resultId, trial)),
    ),
  ])
}

function blockSheet(rows: DecryptedAdministration[], block: number): XLSX.WorkSheet {
  return XLSX.utils.aoa_to_sheet([
    ['Result ID', 'Presentation #', 'Item #', 'Latency (ms)', 'Error'],
    ...rows.flatMap((row) =>
      row.resultSet.trials
        .filter((trial) => trial.blockNum === block)
        .sort((a, b) => a.presentationNum - b.presentationNum)
        .map((trial) => [row.resultId, trial.presentationNum, trial.itemNum, trial.responseTime, trial.error]),
    ),
  ])
}

function blockMeansSheet(scored: { row: DecryptedAdministration; score: DScore }[]): XLSX.WorkSheet {
  const headers = ['Result ID', 'Included', 'D']
  for (let block = 1; block <= 7; block++) {
    headers.push(`B${block} N`, `B${block} mean ms`, `B${block} errors`)
  }
  headers.push('SD B3+B6', 'SD B4+B7')
  const body = scored.map(({ row, score }) => {
    const cells: (string | number | boolean | null)[] = [row.resultId, score.included, score.d]
    for (let block = 1; block <= 7; block++) {
      const trials = row.resultSet.trials.filter((trial) => trial.blockNum === block)
      cells.push(trials.length)
      cells.push(trials.length ? mean(trials.map((trial) => trial.responseTime)) : null)
      cells.push(trials.filter((trial) => trial.error).length)
    }
    cells.push(score.sd36, score.sd47)
    return cells
  })
  return XLSX.utils.aoa_to_sheet([headers, ...body])
}

function notesSheet(): XLSX.WorkSheet {
  return XLSX.utils.aoa_to_sheet([
    ['IAT results workbook'],
    ['Scoring: Greenwald, Nosek & Banaji (2003), improved algorithm (D).'],
    ['Blocks 3 and 4 are the first combined pairing. Blocks 6 and 7 are the reversed pairing.'],
    ['D practice = (mean B6 − mean B3) / inclusive SD of B3+B6.'],
    ['D test = (mean B7 − mean B4) / inclusive SD of B4+B7.'],
    ['IAT D is the average of those two quotients.'],
    ['Trials slower than 10,000 ms are dropped before scoring.'],
    ['If more than 10% of remaining trials are faster than 300 ms, the row is excluded.'],
    ["Error trials are recoded to that block's correct-trial mean + 600 ms."],
    ['Inclusive SDs use correct and error trials after the 10,000 ms cap, before recoding.'],
    ['The sign of D depends on the order of keys in the deployed test.'],
    ['This workbook was built in the browser. The results password was not sent to the server.'],
  ])
}

function trialRow(resultId: number, trial: Trial): (string | number | boolean)[] {
  return [resultId, trial.presentationNum, trial.blockNum, trial.itemNum, trial.responseTime, trial.error]
}

function flattenAnswers(surveys: SurveyAnswers[]): Map<string, string> {
  const map = new Map<string, string>()
  surveys.forEach((survey, surveyIndex) => {
    const name = survey.surveyName.trim() || `Survey ${surveyIndex + 1}`
    survey.answers.forEach((answer, index) => map.set(`${name}\0${index}`, answer))
  })
  return map
}

function answerCell(value: string | undefined): string | number {
  if (value == null || value === '' || SURVEY_TEXT.has(value)) return value ?? ''
  if (/^[+-]?(?:\d+\.?\d*|\.\d+)(?:[eE][+-]?\d+)?$/.test(value)) return Number(value)
  return value
}

function formatAdminTime(value: string): string {
  return value.replace('T', ' ').replace(/\.\d+$/, '')
}

function mean(values: number[]): number {
  return values.reduce((sum, value) => sum + value, 0) / values.length
}
