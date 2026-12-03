export interface AiSummaryResponse {
  matchId: number
  summaryText: string
  modelVersion: string
  generatedAt: string
}

export interface ChatbotResponse {
  answer: string
}

export interface GameResponse {
  id: number
  name: string
  shortName: string
}

export interface MatchResultResponse {
  scoreTeamA: number
  scoreTeamB: number
  winnerTeamId: number | null
  playedAt: string
  vodUrl: string | null
}

export interface TeamSummary {
  id: number
  name: string
  shortName: string
}

export type MatchStatus = 'SCHEDULED' | 'ONGOING' | 'COMPLETED' | 'CANCELLED'
export type MatchExternalSource = 'MANUAL' | 'PANDASCORE'
export type PlayerStatus = 'ACTIVE' | 'INACTIVE' | 'RETIRED'
export type PlayerExternalSource = 'MANUAL' | 'PANDASCORE'
export type MatchExternalDetailStatus = 'PENDING' | 'SYNCED' | 'PARTIAL_SYNC' | 'FAILED' | 'NEEDS_REVIEW'

export interface MatchExternalDetailSummaryResponse {
  provider: string | null
  status: MatchExternalDetailStatus | null
  sourceUrl: string | null
  confidence: number | null
  expectedGameCount: number | null
  syncedGameCount: number | null
  validationStatus: string | null
  validationMessage: string | null
  teamMatchConfidence: number | null
  dateMatchConfidence: number | null
  lastSyncedAt: string | null
  errorMessage: string | null
  boundBy: 'AUTO' | 'MANUAL' | null
  boundAt: string | null
  boundScore: number | null
}

export interface MatchExternalDetailPublicPick {
  championId: string | null
  playerName: string | null
  position: string | null
  kills: number | null
  deaths: number | null
  assists: number | null
  cs: number | null
  gd15: number | null
  xpd15: number | null
  csd15: number | null
  visionScore: number | null
  wardsPlaced: number | null
  wardsDestroyed: number | null
  controlWardsPurchased: number | null
  detectorWardsPlaced: number | null
  vspm: number | null
  wpm: number | null
  vwpm: number | null
  wcpm: number | null
  summonerSpells: string[]
  items: string[]
}

export interface MatchExternalDetailPublicObjectiveEvent {
  timeSec: number | null
  side: string | null
  type: string | null
  label: string | null
}

export interface MatchExternalDetailPublicDistributionEntry {
  side: string | null
  position: string | null
  percent: number | null
  perMinute: number | null
}

export interface MatchExternalDetailPublicGoldTimelinePoint {
  timeSec: number | null
  blueGold: number | null
  redGold: number | null
  goldDiff: number | null
}

export interface MatchExternalDetailPublicGame {
  gameNo: number | null
  durationSec: number | null
  winnerSide: string | null
  blueTeamName: string | null
  redTeamName: string | null
  blueTeamId: number | null
  redTeamId: number | null
  blueKills: number | null
  redKills: number | null
  blueDragons: number | null
  redDragons: number | null
  blueBarons: number | null
  redBarons: number | null
  blueTowers: number | null
  redTowers: number | null
  blueTeamGold: number | null
  redTeamGold: number | null
  firstBloodSide: string | null
  firstTowerSide: string | null
  blueDragonTypes: string[]
  redDragonTypes: string[]
  blueBans: string[]
  redBans: string[]
  bluePicks: MatchExternalDetailPublicPick[]
  redPicks: MatchExternalDetailPublicPick[]
  objectiveTimeline: MatchExternalDetailPublicObjectiveEvent[]
  bluePlates: number | null
  redPlates: number | null
  goldTimeline: MatchExternalDetailPublicGoldTimelinePoint[]
  goldDistribution: MatchExternalDetailPublicDistributionEntry[]
  damageDistribution: MatchExternalDetailPublicDistributionEntry[]
  errorMessage: string | null
}

// 게임 보정(override) 관련 타입 — Admin 보정 폼/API 용
export interface GameOverrideIntegerField {
  base: number | null
  override: number | null
  effective: number | null
}

export interface GameOverrideView {
  gameNo: number | null
  durationSec: GameOverrideIntegerField
  blueTeamGold: GameOverrideIntegerField
  redTeamGold: GameOverrideIntegerField
  distributionRows: GameOverrideDistributionRow[]
  note: string | null
  updatedBy: string | null
  updatedAt: string | null
}

export type GameOverrideDistributionKind = 'GOLD' | 'DAMAGE'
export type GameOverrideDistributionSide = 'BLUE' | 'RED'
export type GameOverrideDistributionPosition = 'TOP' | 'JUNGLE' | 'MID' | 'ADC' | 'SUPPORT'

export interface GameOverrideDistributionEntry {
  side: GameOverrideDistributionSide
  position: GameOverrideDistributionPosition
  percent: number
  perMinute: number
}

export interface GameOverrideDistributionRow {
  kind: GameOverrideDistributionKind
  side: GameOverrideDistributionSide
  position: GameOverrideDistributionPosition
  percent: number
  perMinute: number
  note: string | null
  updatedBy: string | null
  updatedAt: string | null
}

export interface GameOverrideDistributionRowPayloadEntry {
  position: GameOverrideDistributionPosition
  percent: number
  perMinute: number
}

export interface GameOverrideDistributionRowsPayload {
  rows: GameOverrideDistributionRowPayloadEntry[]
  note?: string | null
}

export interface GameOverrideDistributionRowsResponse {
  gameNo: number | null
  distributionRows: GameOverrideDistributionRow[]
}

export interface LegacyGameOverrideDistributionEntry {
  side: 'BLUE' | 'RED'
  position: 'TOP' | 'JUNGLE' | 'MID' | 'ADC' | 'SUPPORT'
  percent: number
  perMinute: number
}

// null 필드 = 변경하지 않음. 분배 빈 배열 = override 제거.
export interface GameOverridePayload {
  durationSec?: number | null
  blueTeamGold?: number | null
  redTeamGold?: number | null
  note?: string | null
}

export interface MatchExternalDetailPublicResponse {
  available: boolean
  reason: string | null
  provider: string | null
  status: string | null
  sourceUrl: string | null
  patchVersion: string | null
  lastSyncedAt: string | null
  games: MatchExternalDetailPublicGame[]
}

export interface MatchExternalDetailSyncItemResponse {
  matchId: number
  status: MatchExternalDetailStatus | 'FAILED'
  message: string
  detailSummary: MatchExternalDetailSummaryResponse | null
}

export interface MatchExternalDetailCandidateResponse {
  providerGameId: string
  sourceUrl: string
  score: number
  reasons: string[]
  autoSelected: boolean
}

export interface MatchExternalDetailCandidatesResponse {
  matchId: number
  status: MatchExternalDetailStatus | 'FAILED'
  autoSelectedSourceUrl: string | null
  autoSelectedScore: number | null
  candidates: MatchExternalDetailCandidateResponse[]
  detailSummary: MatchExternalDetailSummaryResponse | null
}

export interface MatchExternalDetailValidationResponse {
  valid: boolean
  normalizedSourceUrl: string | null
  providerGameId: string | null
  score: number
  reasons: string[]
  message: string
}

export interface MatchExternalDetailBatchSyncResponse {
  requestedCount: number
  syncedCount: number
  failedCount: number
  items: MatchExternalDetailSyncItemResponse[]
}

export type MatchExternalDetailAutoBindStatus =
  | 'BOUND'
  | 'AMBIGUOUS'
  | 'NO_CANDIDATE'
  | 'ALREADY_BOUND'
  | 'FAILED'

export interface MatchExternalDetailAutoBindItemResponse {
  matchId: number
  status: MatchExternalDetailAutoBindStatus
  message: string
  sourceUrl: string | null
  score: number | null
  detailSummary: MatchExternalDetailSummaryResponse | null
}

export interface MatchExternalDetailAutoBindBatchResponse {
  requestedCount: number
  boundCount: number
  skippedCount: number
  failedCount: number
  items: MatchExternalDetailAutoBindItemResponse[]
}

export interface GolGgTournamentSourceResponse {
  id: number
  sourceUrl: string
  label: string | null
  status: 'PENDING' | 'SYNCED' | 'FAILED'
  candidateCount: number
  lastIndexedAt: string | null
  errorMessage: string | null
}

// 일괄 동기화 응답: 각 소스의 처리 결과와 누락 ID를 함께 반환.
export interface GolGgBulkSyncResponse {
  successCount: number
  failedCount: number
  results: GolGgTournamentSourceResponse[]
  missingIds: number[]
}

// 일괄 삭제 응답: 실제 삭제된 건수와 미존재 ID 목록.
export interface GolGgBulkDeleteResponse {
  deletedCount: number
  missingIds: number[]
}

export interface MatchResponse {
  id: number
  game: GameResponse
  teamA: TeamSummary
  teamB: TeamSummary
  tournamentName: string
  stage: string
  // BO 수 — 미상이면 응답에서 생략
  bestOf?: number | null
  scheduledAt: string
  status: MatchStatus
  externalId: string | null
  externalSource: MatchExternalSource
  lastSyncedAt: string | null
  detailSummary: MatchExternalDetailSummaryResponse | null
  result: MatchResultResponse | null
  // 대진표/스위스 표시가 켜진 단계 id — 표시 안 하면 생략
  stageId?: number | null
}

// 대회 단계 표시 방식
export type StageDisplayType = 'NONE' | 'SWISS' | 'BRACKET'

// 어드민 대회 단계 목록 행
export interface AdminStageResponse {
  id: number
  externalTournamentId: number
  leagueName: string
  seriesName: string | null
  stageName: string
  hasBracket: boolean
  displayType: StageDisplayType
  swissWinTarget: number | null
  swissLossTarget: number | null
  bracketSyncedAt: string | null
  matchCount: number
}

export interface StageUpdateRequest {
  displayType: StageDisplayType
  swissWinTarget?: number
  swissLossTarget?: number
}

// 단계 등록·복구 결과
export type StageRegistrationStatus = 'CREATED' | 'UPDATED' | 'SKIPPED' | 'REJECTED' | 'FAILED'

export interface StageRegisterResponse {
  status: StageRegistrationStatus
  stage: AdminStageResponse
}

export interface StageBackfillResponse {
  createdCount: number
  updatedCount: number
  skippedCount: number
  failedCount: number
  items: {
    externalTournamentId: number
    status: StageRegistrationStatus
    stageId: number | null
    message: string | null
  }[]
}

// 공개 대회 단계 메타
export interface StageResponse {
  id: number
  leagueName: string
  seriesName: string | null
  stageName: string
  displayType: StageDisplayType
}

// 스위스 전적 칸 — 경기 전 전적이 wins-losses 인 경기들
export interface SwissBucketResponse {
  wins: number
  losses: number
  matches: MatchResponse[]
}

// UNKNOWN — 데이터 누락·이상으로 확정 불가 (확인 중)
export type SwissTeamStatus = 'QUALIFIED' | 'ELIMINATED' | 'ALIVE' | 'UNKNOWN'

// 스위스 데이터 완전성 — 원본 스냅샷과 로컬 경기 대조 결과
export type CoverageStatus = 'UNKNOWN' | 'INCOMPLETE' | 'COMPLETE'

export interface SwissTeamStatusResponse {
  team: TeamSummary
  wins: number
  losses: number
  status: SwissTeamStatus
}

// 대진표 — 구역, 진출 유형·출처
export type BracketSection = 'UPPER' | 'LOWER' | 'FINAL'
export type BracketOutcome = 'WINNER' | 'LOSER'
export type EdgeOrigin = 'AUTO' | 'ADMIN'

// 팀 줄 표시 문구 (어드민 입력)
export interface BracketSlotResponse {
  slotIndex: number
  label: string
}

// 진출 간선 — targetSlotIndex 가 null 이면 팀 줄 미확정 (카드 중앙 연결)
export interface BracketEdgeResponse {
  id: number
  sourceNodeId: number
  targetNodeId: number
  outcome: BracketOutcome
  // 어드민 응답에만 값이 있음 (공개 응답은 null)
  origin: EdgeOrigin | null
  targetSlotIndex: number | null
}

export interface BracketNodeResponse {
  id: number
  roundLabel: string
  sequence: number | null
  section: BracketSection
  column: number
  row: number
  bestOf: number | null
  scheduledAt: string | null
  // 가져온 경기가 있을 때만 (미정 TBD 노드는 null)
  match: MatchResponse | null
  // 경기 연결 출처 — 어드민 응답에서 연결 경기가 있을 때만 값이 있음 (공개 응답은 null)
  matchOrigin: MatchLinkOrigin | null
  slots: BracketSlotResponse[]
}

// 노드-경기 연결 출처 — AUTO: 동기화 자동 연결, ADMIN: 어드민 수동 연결 (재동기화로 덮어쓰지 않음)
export type MatchLinkOrigin = 'AUTO' | 'ADMIN'

// 수동 연결 후보 경기 (같은 tournament) — linkedNodeId 가 있으면 이미 그 노드에 연결됨
export interface BracketMatchCandidate {
  id: number
  scheduledAt: string
  teamAName: string
  teamBName: string
  status: MatchStatus
  linkedNodeId: number | null
}

export interface BracketResponse {
  stageId: number
  stageName: string
  syncedAt: string | null
  nodes: BracketNodeResponse[]
  edges: BracketEdgeResponse[]
}

export interface BracketSyncResponse {
  hasBracket: boolean
  created: number
  updated: number
  missingExternalIds: number[]
  rejectedReasons: string[]
}

export interface SwissStandingResponse {
  stageId: number
  leagueName: string
  seriesName: string | null
  stageName: string
  winTarget: number
  lossTarget: number
  buckets: SwissBucketResponse[]
  teams: SwissTeamStatusResponse[]
  warnings: string[]
  coverageStatus: CoverageStatus
}

// 원본 스냅샷 동기화 결과 (어드민) — REJECTED 면 기존 스냅샷 유지
export interface StageSourceSyncResponse {
  status: 'SYNCED' | 'REJECTED'
  totalMatches: number
  tbdMatches: number
  cancelledMatches: number
  syncedAt: string | null
  reasons: string[]
}

export type CoverageIssueType =
  | 'MISSING_LOCAL'
  | 'MISSING_RESULT'
  | 'WINNER_MISMATCH'
  | 'WINNER_UNVERIFIABLE'
  | 'EXTRA_LOCAL'

export interface CoverageIssue {
  type: CoverageIssueType
  externalMatchId: number | null
  localMatchId: number | null
  message: string
}

export interface CoverageExcluded {
  externalMatchId: number
  reason: 'TBD' | 'CANCELLED'
}

// 완전성 상세 (어드민 전용)
export interface StageCoverageResponse {
  stageId: number
  status: CoverageStatus
  sourceSyncedAt: string | null
  sourceMatches: number
  issues: CoverageIssue[]
  excluded: CoverageExcluded[]
}

export type PandaScorePreviewStatus =
  | 'NEW'
  | 'UPDATE'
  | 'TEAM_MATCH_FAILED'
  | 'CONFLICT'
  | 'REJECTED'
export type PandaScoreMatchPreviewType = 'upcoming' | 'completed'

export type PandaScoreImportResultStatus = 'CREATED' | 'UPDATED' | 'SKIPPED'

export type PandaScoreTeamMatchMethod = 'EXTERNAL_ID' | 'NAME_CANDIDATE' | 'NONE'

export interface PandaScoreTeamPreview {
  externalId: string | null
  name: string | null
  matchedTeamId: number | null
  matchedTeamName: string | null
  matchMethod: PandaScoreTeamMatchMethod
  confirmed?: boolean
}

export interface PandaScoreMatchPreviewResponse {
  externalId: string | null
  source: 'PANDASCORE'
  leagueCode: string | null
  leagueName: string | null
  previewStatus: PandaScorePreviewStatus
  tournamentName: string | null
  scheduledAt: string | null
  pandaStatus: string | null
  teamA: PandaScoreTeamPreview
  teamB: PandaScoreTeamPreview
  existingMatchId: number | null
  conflictReasons: string[]
}

export interface PandaScoreMatchImportItemResponse {
  externalId: string
  importStatus: PandaScoreImportResultStatus
  matchId: number | null
  message: string
}

export interface PandaScoreMatchImportResponse {
  requestedCount: number
  createdCount: number
  updatedCount: number
  skippedCount: number
  items: PandaScoreMatchImportItemResponse[]
}

export interface PandaScoreMatchResultSyncItemResponse {
  externalId: string | null
  syncStatus: PandaScoreImportResultStatus
  matchId: number | null
  message: string
}

export interface PandaScoreMatchResultSyncResponse {
  requestedCount: number
  createdCount: number
  updatedCount: number
  skippedCount: number
  items: PandaScoreMatchResultSyncItemResponse[]
}

export type PandaScoreTeamImportResultStatus = 'CREATED' | 'MATCHED' | 'UPDATED' | 'SKIPPED'

export interface PandaScoreTeamImportItemResponse {
  externalId: string | null
  teamName: string | null
  leagueCode: string
  resultStatus: PandaScoreTeamImportResultStatus
  teamId: number | null
  message: string
}

export interface PandaScoreTeamImportResponse {
  fetchedCount: number
  createdCount: number
  matchedCount: number
  updatedCount: number
  skippedCount: number
  items: PandaScoreTeamImportItemResponse[]
}

export interface TeamResponse {
  id: number
  name: string
  shortName: string | null
  league: string | null
  logoUrl: string | null
  instagramUrl: string | null
  xUrl: string | null
  youtubeUrl: string | null
  livePlatform: string | null
  liveUrl: string | null
  externalId: string | null
  gameId: number
  primaryColor: string | null
  secondaryColor: string | null
  players: PlayerResponse[] | null
}

export interface PlayerResponse {
  id: number
  inGameName: string
  realName: string | null
  role: string | null
  nationality: string | null
  birthDate: string | null
  profileImageUrl: string | null
  instagramUrl: string | null
  xUrl: string | null
  youtubeUrl: string | null
  status: PlayerStatus
  externalId: string | null
  externalSource: PlayerExternalSource
  lastSyncedAt: string | null
  teamId: number | null
}

export interface TeamStatsResponse {
  teamId: number
  teamName: string
  games: number
  wins: number
  losses: number
  winRate: number
  avgKills: number
  avgDeaths: number
  avgGold: number
  avgTowers: number
  avgDragons: number
  avgBarons: number
}

export interface StatsFilters {
  recent?: number
  league?: string
  patch?: string
}

export interface PlayerStatsResponse {
  playerId: number
  playerName: string
  games: number
  wins: number
  losses: number
  winRate: number
  kda: number
  avgKills: number
  avgDeaths: number
  avgAssists: number
  avgCs: number
  avgVisionScore: number
  avgGd15: number
  avgXpd15: number
  avgCsd15: number
  avgGoldShare: number
  avgDamageShare: number
}

export interface StatRecalculateResponse {
  requestedMatchCount: number
  recalculatedMatchCount: number
  teamRows: number
  playerRows: number
}

export type StatQualityIssueType =
  | 'NO_TEAM_STATS'
  | 'NO_PLAYER_STATS'
  | 'MISSING_SIDE_TEAM'
  | 'PARTIAL_DETAIL'
  | 'FAILED_DETAIL'
  | 'NEEDS_REVIEW'
  | 'MISSING_LANING'
  | 'MISSING_VISION'
  | 'UNMATCHED_PLAYER'

export interface StatQualitySummaryResponse {
  syncedMatchCount: number
  statReadyMatchCount: number
  missingStatMatchCount: number
  unmatchedPlayerRowCount: number
  missingLaningRowCount: number
  missingVisionRowCount: number
  missingSideTeamGameCount: number
  partialDetailCount: number
  failedDetailCount: number
  needsReviewDetailCount: number
}

export interface StatQualityMatchIssueResponse {
  matchId: number
  league: string | null
  tournamentName: string
  teamAName: string
  teamBName: string
  scheduledAt: string
  detailStatus: MatchExternalDetailStatus | null
  expectedGameCount: number | null
  syncedGameCount: number | null
  teamStatRows: number
  playerStatRows: number
  issueTypes: StatQualityIssueType[]
}

export interface UnmatchedPlayerCandidateResponse {
  playerId: number
  inGameName: string
  teamId: number
  teamName: string
  exactNameMatch: boolean
}

export interface UnmatchedPlayerResponse {
  teamId: number
  teamName: string
  league: string | null
  playerName: string
  normalizedName: string
  matchCount: number
  latestMatchAt: string | null
  candidatePlayers: UnmatchedPlayerCandidateResponse[]
}

export interface PlayerAliasResponse {
  aliasId: number
  playerId: number
  aliasName: string
  normalizedAlias: string
  source: string
  rematchedRows: number
}

export interface PlayerAliasListResponse {
  aliasId: number
  playerId: number
  playerName: string
  teamId: number | null
  teamName: string | null
  aliasName: string
  normalizedAlias: string
  source: string
  active: boolean
}

export interface PlayerAliasDeleteResponse {
  aliasId: number
  unlinkedRows: number
}
