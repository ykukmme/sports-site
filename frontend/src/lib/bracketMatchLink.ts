import type { BracketMatchCandidate } from '../types/domain'

// 어드민 대진표 수동 경기 연결 — 후보 표시·입력 판정 (설계 §14.5.1)

export interface CandidateOption {
  id: number
  label: string
  // 다른 노드에 이미 연결된 경기는 선택 불가 (서버도 409 로 거절)
  disabled: boolean
}

// 후보 경기 → 선택 옵션. 현재 노드에 연결된 경기는 선택 가능(재연결 = 어드민 연결로 전환)
export function candidateOptions(candidates: BracketMatchCandidate[], nodeId: number): CandidateOption[] {
  return candidates.map((candidate) => {
    const linkedElsewhere = candidate.linkedNodeId != null && candidate.linkedNodeId !== nodeId
    const date = new Date(candidate.scheduledAt).toLocaleDateString('ko-KR', { month: 'numeric', day: 'numeric' })
    const suffix = linkedElsewhere ? ' (다른 경기에 연결됨)' : candidate.linkedNodeId === nodeId ? ' (현재 연결)' : ''
    return {
      id: candidate.id,
      label: `${date} ${candidate.teamAName} vs ${candidate.teamBName}${suffix}`,
      disabled: linkedElsewhere,
    }
  })
}

// 직접 입력 경기 ID — 양의 안전 정수만, 아니면 null
export function parseMatchId(text: string): number | null {
  const trimmed = text.trim()
  if (!/^\d+$/.test(trimmed)) return null
  const id = Number(trimmed)
  return id > 0 && Number.isSafeInteger(id) ? id : null
}
