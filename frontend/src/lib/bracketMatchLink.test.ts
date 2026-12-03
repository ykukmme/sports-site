import { describe, expect, it } from 'vitest'
import { candidateOptions, parseMatchId } from './bracketMatchLink'
import type { BracketMatchCandidate } from '../types/domain'

function candidate(overrides: Partial<BracketMatchCandidate>): BracketMatchCandidate {
  return {
    id: 1,
    scheduledAt: '2026-12-01T10:00:00Z',
    teamAName: 'T1',
    teamBName: 'Gen.G',
    status: 'SCHEDULED',
    linkedNodeId: null,
    ...overrides,
  }
}

describe('candidateOptions', () => {
  it('다른 노드에 연결된 경기만 비활성화한다', () => {
    const options = candidateOptions(
      [candidate({ id: 1 }), candidate({ id: 2, linkedNodeId: 7 }), candidate({ id: 3, linkedNodeId: 9 })],
      9,
    )

    expect(options.map((o) => o.disabled)).toEqual([false, true, false])
    expect(options[1].label).toContain('다른 경기에 연결됨')
    expect(options[2].label).toContain('현재 연결')
    expect(options[0].label).toContain('T1 vs Gen.G')
  })
})

describe('parseMatchId', () => {
  it('양의 정수만 허용한다', () => {
    expect(parseMatchId(' 42 ')).toBe(42)
    expect(parseMatchId('0')).toBeNull()
    expect(parseMatchId('-1')).toBeNull()
    expect(parseMatchId('1.5')).toBeNull()
    expect(parseMatchId('abc')).toBeNull()
    expect(parseMatchId('')).toBeNull()
    expect(parseMatchId('99999999999999999999')).toBeNull()
  })
})
