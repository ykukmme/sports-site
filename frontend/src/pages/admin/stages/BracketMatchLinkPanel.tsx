import { useState } from 'react'
import { useMutation, useQuery } from '@tanstack/react-query'
import { ApiError } from '../../../api/client'
import { fetchBracketLinkCandidates, linkBracketMatch, unlinkBracketMatch } from '../../../api/admin/adminStages'
import { Button } from '../../../components/ui/button'
import { Input } from '../../../components/ui/input'
import { candidateOptions, parseMatchId } from '../../../lib/bracketMatchLink'
import type { BracketNodeResponse } from '../../../types/domain'

const SELECT_CLASS = 'h-9 w-full rounded-md border border-input bg-card px-2 text-sm text-foreground'

function errorText(error: unknown): string | undefined {
  if (!error) return undefined
  return error instanceof ApiError ? error.message : (error as Error).message
}

// 노드 경기 연결 — 같은 tournament 후보 선택 / tournament 없는 경기 ID 직접 입력 (확인 필수) / 어드민 연결 해제
export function BracketMatchLinkPanel({
  stageId,
  node,
  onSaved,
}: {
  stageId: number
  node: BracketNodeResponse
  onSaved: () => void
}) {
  const [selectedId, setSelectedId] = useState('')
  const [manualId, setManualId] = useState('')
  const [confirmNoTournament, setConfirmNoTournament] = useState(false)

  const candidatesQuery = useQuery({
    queryKey: ['admin', 'bracket', stageId, 'link-candidates'],
    queryFn: () => fetchBracketLinkCandidates(stageId),
  })
  const options = candidateOptions(candidatesQuery.data ?? [], node.id)

  const linkMutation = useMutation({
    mutationFn: (args: { matchId: number; confirm: boolean }) => linkBracketMatch(node.id, args.matchId, args.confirm),
    onSuccess: () => {
      setSelectedId('')
      setManualId('')
      setConfirmNoTournament(false)
      onSaved()
    },
  })
  const unlinkMutation = useMutation({
    mutationFn: () => unlinkBracketMatch(node.id),
    onSuccess: onSaved,
  })

  const parsedManualId = parseMatchId(manualId)
  const isAdminLinked = node.matchOrigin === 'ADMIN'

  return (
    <section className="flex flex-col gap-2 border-t border-border pt-4">
      <h3 className="text-xs font-semibold text-muted-foreground">경기 연결</h3>
      <div className="flex items-center justify-between gap-2 text-sm">
        <span className="truncate text-foreground">
          {node.match ? `${node.match.teamA.shortName} vs ${node.match.teamB.shortName}` : '연결된 경기 없음'}
        </span>
        {node.match && node.matchOrigin && (
          <span
            className={
              isAdminLinked
                ? 'shrink-0 rounded-full bg-primary/10 px-2 py-0.5 text-xs text-primary'
                : 'shrink-0 rounded-full bg-muted px-2 py-0.5 text-xs text-muted-foreground'
            }
          >
            {isAdminLinked ? '어드민 연결' : '자동 연결'}
          </span>
        )}
      </div>

      <select
        aria-label="연결할 경기"
        value={selectedId}
        onChange={(e) => setSelectedId(e.target.value)}
        className={SELECT_CLASS}
        disabled={candidatesQuery.isLoading}
      >
        <option value="">
          {candidatesQuery.isLoading ? '후보 불러오는 중...' : options.length === 0 ? '같은 대회 경기 없음' : '같은 대회 경기 선택'}
        </option>
        {options.map((option) => (
          <option key={option.id} value={option.id} disabled={option.disabled}>
            {option.label}
          </option>
        ))}
      </select>
      {candidatesQuery.isError && <p className="text-xs text-destructive">후보 경기를 불러오지 못했습니다.</p>}
      <Button
        size="sm"
        onClick={() => linkMutation.mutate({ matchId: Number(selectedId), confirm: false })}
        disabled={!selectedId || linkMutation.isPending}
      >
        선택 경기 연결
      </Button>

      <div className="flex flex-col gap-2 rounded-md border border-border p-2">
        <p className="text-xs text-muted-foreground">tournament 정보가 없는 경기는 경기 ID로 직접 연결합니다.</p>
        <Input
          aria-label="경기 ID 직접 입력"
          inputMode="numeric"
          value={manualId}
          onChange={(e) => setManualId(e.target.value)}
          placeholder="경기 ID"
        />
        <label className="flex items-start gap-2 text-xs text-foreground">
          <input
            type="checkbox"
            checked={confirmNoTournament}
            onChange={(e) => setConfirmNoTournament(e.target.checked)}
            className="mt-0.5"
          />
          같은 대회 경기임을 확인했습니다 (감사 로그에 기록됩니다)
        </label>
        <Button
          size="sm"
          variant="outline"
          onClick={() => parsedManualId && linkMutation.mutate({ matchId: parsedManualId, confirm: confirmNoTournament })}
          disabled={parsedManualId == null || !confirmNoTournament || linkMutation.isPending}
        >
          ID로 연결
        </Button>
      </div>

      {isAdminLinked && (
        <Button size="sm" variant="ghost" onClick={() => unlinkMutation.mutate()} disabled={unlinkMutation.isPending}>
          어드민 연결 해제
        </Button>
      )}
      {(linkMutation.error || unlinkMutation.error) && (
        <p className="text-xs text-destructive">{errorText(linkMutation.error ?? unlinkMutation.error)}</p>
      )}
    </section>
  )
}
