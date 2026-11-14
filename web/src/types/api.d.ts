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
  ownerName?: string
  ownerRealName?: string
  ownerPhoneMasked?: string
  routeId?: number
  routeName?: string
  customLine?: number[][]
  viewerIsOwner?: boolean
  lastLng?: number
  lastLat?: number
  lastAccuracy?: number
  lastReportedAt?: string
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
  source?: string
  routeId?: number
  validFrom?: string
  validTo?: string
  publishedAt?: string
  acked?: boolean
  expired?: boolean
  correctedFrom?: number
  correctedAt?: string
}

export interface WarningStatVO {
  total: number
  sent: number
  acked: number
  failed: number
  ackRate: number
}

export interface CheckInVO {
  id: number
  filingId: number
  userId: number
  lng?: number
  lat?: number
  accuracy?: number
  createdAt: string
  nextCheckInAt?: string
}

export interface ChangeLogVO {
  id: number
  filingId: number
  userId: number
  action: string
  field?: string
  oldValue?: string
  newValue?: string
  createdAt: string
}

export interface NotificationVO {
  id: number
  type: string
  title: string
  content?: string
  refType?: string
  refId?: number
  read: boolean
  createdAt: string
}

export interface AdminUserVO {
  userId: number
  username: string
  nickname?: string
  realName?: string
  phoneMasked?: string
  /** 完整手机号：仅超管查看管理员列表时返回 */
  phone?: string
  /** 完整身份证号：仅超管查看管理员列表时返回 */
  idCard?: string
  role: string
  superAdmin: boolean
  contactName?: string
  emergencyContactName?: string
  emergencyContactPhone?: string
  /** 完整紧急联系人手机号：仅超管可见 */
  emergencyContactPhoneFull?: string
}

/** 管理端「用户人员管理」：App 注册用户 */
export interface AppUserVO {
  id: number
  username: string
  nickname?: string
  realName?: string
  phoneMasked?: string
  idCardMasked?: string
  role: string
  privacyScope?: string
  enabled: boolean
  emergencyContactName?: string
  emergencyContactPhone?: string
  createdAt?: string
  lastLoginAt?: string
  filingCount: number
}

export interface AppUserDetailVO extends AppUserVO {
  phone?: string
  /** 完整身份证号：仅超管可见，副管理员拿不到 */
  idCard?: string
  filings?: FilingVO[]
  filingTotal: number
}

export interface FeedbackVO {
  id: number
  userId: number
  username?: string
  filingId?: number
  type: string
  lng?: number
  lat?: number
  content?: string
  imageUrl?: string
  status: string
  reviewNote?: string
  resultPointId?: number
  mergedPointId?: number
  createdAt: string
  reviewedAt?: string
}

export interface ImportError {
  index: number
  message: string
}

export interface ImportResult {
  created: number
  skipped: number
  errors: ImportError[]
}

export interface AnomalyVO {
  id: number
  filingId: number
  userId: number
  username?: string
  realName?: string
  maskedPhone?: string
  routeName?: string
  type: string
  severity: string
  severityRank?: number
  status: string
  detail?: string
  triggeredAt: string
  disposedAt?: string
  disposeNote?: string
  lastLng?: number
  lastLat?: number
  lastAccuracy?: number
  lastReportedAt?: string
  emergencyContacts?: string[]
  hasTrack?: boolean
}

export interface TrackPlaybackVO {
  filingId: number
  line: number[][]
  points: { lng: number; lat: number; capturedAt: string; accuracy?: number }[]
  startAt?: string
  endAt?: string
  pointCount: number
}