import type { Trial } from '../crypto/resultSet'

/**
 * Greenwald, Nosek & Banaji (2003) improved algorithm.
 * Blocks 3+4 are the first combined pairing, 6+7 the reversed pairing.
 * D = mean of (mean later − mean earlier) / inclusive sample SD.
 * Error trials are recoded to the block's correct-trial mean + 600 ms.
 * Inclusive SDs use correct and error trials after the 10,000 ms cap, before recoding.
 */
export const MAX_LATENCY_MS = 10_000
export const FAST_TRIAL_MS = 300
export const FAST_TRIAL_EXCLUSION_RATE = 0.1
export const ERROR_PENALTY_MS = 600

export interface DScore {
  included: boolean
  d: number | null
  dPractice: number | null
  dTest: number | null
  meanBlock3: number | null
  meanBlock4: number | null
  meanBlock6: number | null
  meanBlock7: number | null
  sd36: number | null
  sd47: number | null
  trialCount: number
  trialsUsed: number
  droppedOver10000: number
  fastUnder300: number
  errorCount: number
  averageRt: number | null
  exclusionReason: string | null
}

export function computeD(trials: Trial[]): DScore {
  const raw = trials
  const afterCap = raw.filter((trial) => trial.responseTime <= MAX_LATENCY_MS)
  const droppedSlow = raw.length - afterCap.length
  const errorCount = raw.filter((trial) => trial.error).length
  const averageRt = afterCap.length
    ? afterCap.reduce((sum, trial) => sum + trial.responseTime, 0) / afterCap.length
    : null

  if (afterCap.length === 0) {
    return excluded('No trials at or under 10,000 ms.', raw.length, 0, droppedSlow, 0, errorCount, averageRt)
  }

  const fast = afterCap.filter((trial) => trial.responseTime < FAST_TRIAL_MS).length
  const fastRate = fast / afterCap.length
  if (fastRate > FAST_TRIAL_EXCLUSION_RATE) {
    return excluded(
      `More than 10% of trials were under 300 ms (${Math.round(fastRate * 1000) / 10}%).`,
      raw.length,
      afterCap.length,
      droppedSlow,
      fast,
      errorCount,
      averageRt,
    )
  }

  const practice = pairD(afterCap, 3, 6)
  const test = pairD(afterCap, 4, 7)
  if (practice.d == null || test.d == null) {
    return {
      ...excluded(
        'A combined block pair was empty or had no variance after recoding.',
        raw.length,
        afterCap.length,
        droppedSlow,
        fast,
        errorCount,
        averageRt,
      ),
      meanBlock3: practice.meanFirst,
      meanBlock6: practice.meanSecond,
      meanBlock4: test.meanFirst,
      meanBlock7: test.meanSecond,
      sd36: practice.sd,
      sd47: test.sd,
    }
  }

  return {
    included: true,
    d: (practice.d + test.d) / 2,
    dPractice: practice.d,
    dTest: test.d,
    meanBlock3: practice.meanFirst,
    meanBlock4: test.meanFirst,
    meanBlock6: practice.meanSecond,
    meanBlock7: test.meanSecond,
    sd36: practice.sd,
    sd47: test.sd,
    trialCount: raw.length,
    trialsUsed: afterCap.length,
    droppedOver10000: droppedSlow,
    fastUnder300: fast,
    errorCount,
    averageRt,
    exclusionReason: null,
  }
}

function pairD(trials: Trial[], firstBlock: number, secondBlock: number) {
  const first = trials.filter((trial) => trial.blockNum === firstBlock)
  const second = trials.filter((trial) => trial.blockNum === secondBlock)
  if (first.length === 0 || second.length === 0) {
    return { d: null, meanFirst: null, meanSecond: null, sd: null }
  }
  const sd = sampleSd([...first, ...second].map((trial) => trial.responseTime))
  const meanFirst = recodedMean(first)
  const meanSecond = recodedMean(second)
  if (sd == null || sd === 0 || meanFirst == null || meanSecond == null) {
    return { d: null, meanFirst, meanSecond, sd }
  }
  return { d: (meanSecond - meanFirst) / sd, meanFirst, meanSecond, sd }
}

function recodedMean(block: Trial[]): number | null {
  const correct = block.filter((trial) => !trial.error).map((trial) => trial.responseTime)
  if (correct.length === 0) return null
  const meanCorrect = correct.reduce((sum, value) => sum + value, 0) / correct.length
  const recoded = block.map((trial) => (trial.error ? meanCorrect + ERROR_PENALTY_MS : trial.responseTime))
  return recoded.reduce((sum, value) => sum + value, 0) / recoded.length
}

function sampleSd(values: number[]): number | null {
  if (values.length < 2) return null
  const mean = values.reduce((sum, value) => sum + value, 0) / values.length
  const sumSq = values.reduce((sum, value) => sum + (value - mean) ** 2, 0)
  return Math.sqrt(sumSq / (values.length - 1))
}

function excluded(
  reason: string,
  trialCount: number,
  trialsUsed: number,
  droppedOver10000: number,
  fastUnder300: number,
  errorCount: number,
  averageRt: number | null,
): DScore {
  return {
    included: false,
    d: null,
    dPractice: null,
    dTest: null,
    meanBlock3: null,
    meanBlock4: null,
    meanBlock6: null,
    meanBlock7: null,
    sd36: null,
    sd47: null,
    trialCount,
    trialsUsed,
    droppedOver10000,
    fastUnder300,
    errorCount,
    averageRt,
    exclusionReason: reason,
  }
}
