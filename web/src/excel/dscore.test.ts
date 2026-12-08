import { describe, expect, it } from 'vitest'

import type { Trial } from '../crypto/resultSet'
import { computeD } from './dscore'

describe('computeD', () => {
  it('averages the practice and test quotients', () => {
    const score = computeD([
      trial(3, 400),
      trial(3, 600),
      trial(6, 800),
      trial(6, 1000),
      trial(4, 500),
      trial(4, 700),
      trial(7, 900),
      trial(7, 1100),
    ])
    expect(score.included).toBe(true)
    expect(score.dPractice).toBeCloseTo(400 / Math.sqrt(200000 / 3), 10)
    expect(score.d).toBeCloseTo(score.dPractice ?? 0, 10)
    expect(score.errorCount).toBe(0)
    expect(score.averageRt).toBe(750)
  })

  it('excludes a session with too many sub-300 ms trials', () => {
    const fast = [trial(3, 100), trial(3, 100), trial(6, 100)]
    const rest = [trial(4, 500), trial(4, 600), trial(7, 700), trial(7, 800), trial(6, 500), trial(3, 500)]
    const score = computeD([...fast, ...rest])
    expect(score.included).toBe(false)
    expect(score.d).toBeNull()
  })

  it('drops trials over 10 seconds and recodes errors', () => {
    const score = computeD([
      trial(3, 400),
      { ...trial(3, 500), error: true },
      trial(6, 800),
      trial(6, 800),
      trial(4, 500),
      trial(4, 500),
      trial(7, 900),
      trial(7, 900),
      trial(3, 20_000),
    ])
    expect(score.droppedOver10000).toBe(1)
    expect(score.trialsUsed).toBe(8)
    expect(score.errorCount).toBe(1)
    expect(score.included).toBe(true)
    expect(score.meanBlock3).toBeGreaterThan(400)
  })
})

function trial(blockNum: number, responseTime: number): Trial {
  return { blockNum, itemNum: 1, responseTime, presentationNum: blockNum, error: false }
}
