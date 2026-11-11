export interface ApiResult<T> {
  code: number
  message: string
  data: T
  traceId?: string
}

export interface PageResult<T> {
  total: number
  page: number
  size: number
  list: T[]
}

export interface TokenResponse {
  accessToken: string
  refreshToken: string
  userId: number
  username: string
  role: string
}

export interface FilingVO {
  id: number
  userId: number
  username?: string
  routeId?: number
  routeName?: string
  planStartAt: string
  planEndAt: string
  status: string
  receiptNo?: string
  remark?: string
  checkInIntervalMin: number
  nextCheckInAt?: string
  lastCheckInAt?: string
  companions?: CompanionVO[]
  createdAt?: string
}

export interface CompanionVO {
  userId: number
  username: string
  status: string
  invitedAt?: string
  confirmedAt?: string
}

export interface RouteVO {
  id: number
  name: string
  difficulty: string
  description?: string
  distanceM?: number
  status: string
  line: number[][]
}

export interface RiskPointVO {
  id: number
  routeId?: number
  type: string
  level: string
  lng: number
  lat: number
  description?: string
  imageUrl?: string
  source: string
  status: string
  validFrom?: string
  validTo?: string
  distanceM?: number
}

export interface WarningVO {
  id: number
  type: string
  level: string
  title: string
  content?: string
  status: string
  routeId?: number
  validFrom?: string
  validTo?: string
  publishedAt?: string
  acked?: boolean
}

export interface AnomalyVO {
  id: number
  filingId: number
  userId: number
  type: string
  severity: string
  status: string
  detail?: string
  triggeredAt: string
  disposedAt?: string
  disposeNote?: string
}

export interface TrackPlaybackVO {
  filingId: number
  line: number[][]
  points: { lng: number; lat: number; capturedAt: string; accuracy?: number }[]
  startAt?: string
  endAt?: string
  pointCount: number
}