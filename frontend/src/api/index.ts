import { GENERATION_TIMEOUT_MS, request } from './client'
import type {
  AdaptationEvent,
  AdaptationOverview,
  AttemptDetail,
  AttemptStatus,
  AttemptSummary,
  AuthResponse,
  Dashboard,
  GenerateQuizRequest,
  GeneratorInfo,
  LoginRequest,
  Page,
  Parameters,
  Profile,
  Quiz,
  RegisterRequest,
  ResetResponse,
  SubmittedAnswer,
  Topic,
  TopicMastery,
  UpdateProfileRequest,
} from './types'

function query(params: Record<string, string | number | boolean | undefined | null>): string {
  const search = new URLSearchParams()
  for (const [key, value] of Object.entries(params)) {
    if (value !== undefined && value !== null && value !== '') search.set(key, String(value))
  }
  const text = search.toString()
  return text ? `?${text}` : ''
}

export const api = {
  register: (body: RegisterRequest) => request<AuthResponse>('/auth/register', { method: 'POST', body }),
  login: (body: LoginRequest) => request<AuthResponse>('/auth/login', { method: 'POST', body }),
  logout: () => request<void>('/auth/logout', { method: 'POST' }),

  dashboard: () => request<Dashboard>('/dashboard'),

  profile: () => request<Profile>('/profile'),
  updateProfile: (body: UpdateProfileRequest) => request<Profile>('/profile', { method: 'PUT', body }),

  topics: () => request<Topic[]>('/topics'),

  generatorInfo: () => request<GeneratorInfo>('/quizzes/generator'),
  generateQuiz: (body: GenerateQuizRequest) =>
    request<Quiz>('/quizzes/generate', { method: 'POST', body, timeoutMs: GENERATION_TIMEOUT_MS }),

  startAttempt: (quizId: number) => request<AttemptDetail>('/attempts', { method: 'POST', body: { quizId } }),
  attempt: (id: number) => request<AttemptDetail>(`/attempts/${id}`),
  submitAttempt: (id: number, answers: SubmittedAnswer[]) =>
    request<AttemptDetail>(`/attempts/${id}/submit`, { method: 'POST', body: { answers } }),
  attempts: (params: { status?: AttemptStatus; page?: number; size?: number }) =>
    request<Page<AttemptSummary>>(`/attempts${query(params)}`),

  adaptationOverview: () => request<AdaptationOverview>('/adaptation'),
  topicMastery: () => request<TopicMastery[]>('/adaptation/topics'),
  adaptationEvents: (params: { topicId?: number; currentEpochOnly?: boolean; page?: number; size?: number }) =>
    request<Page<AdaptationEvent>>(`/adaptation/events${query(params)}`),
  updateSettings: (body: Parameters) => request<AdaptationOverview>('/adaptation/settings', { method: 'PUT', body }),
  restoreDefaultSettings: () =>
    request<AdaptationOverview>('/adaptation/settings/restore-defaults', { method: 'POST' }),
  resetAdaptation: () => request<ResetResponse>('/adaptation/reset', { method: 'POST' }),
}
