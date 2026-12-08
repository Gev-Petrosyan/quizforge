// Mirrors the backend DTOs. Decimal values arrive as JSON numbers; timestamps as ISO-8601 strings.

export type Difficulty = 'EASY' | 'MEDIUM' | 'HARD'
export type ProviderType = 'DEMO' | 'ANTHROPIC'
export type AttemptStatus = 'IN_PROGRESS' | 'COMPLETED'
export type AdaptationEventType = 'ATTEMPT_COMPLETED' | 'SETTINGS_UPDATED' | 'RESET'
export type DifficultyDecision = 'INCREASED' | 'DECREASED' | 'UNCHANGED' | 'HELD_BY_MARGIN' | 'STEP_LIMITED'

export interface TopicRef {
  id: number
  slug: string
  name: string
}

export interface Topic extends TopicRef {
  description: string
  category: string
  popularity: number
}

export interface Page<T> {
  content: T[]
  page: number
  size: number
  totalElements: number
  totalPages: number
}

export interface Profile {
  id: number
  /** Lower-case sign-in name; null only for the credential-less prototype profile. */
  username: string | null
  displayName: string
  preferredQuestionCount: number
  timerEnabled: boolean
}

export interface RegisterRequest {
  username: string
  password: string
  displayName: string
}

export interface LoginRequest {
  username: string
  password: string
}

export interface AuthResponse {
  /** Send as `Authorization: Bearer <token>`. */
  token: string
  expiresAt: string
  profile: Profile
}

export interface UpdateProfileRequest {
  displayName: string
  preferredQuestionCount: number
  timerEnabled: boolean
}

export interface GeneratorInfo {
  provider: ProviderType
  minQuestions: number
  maxQuestions: number
  maxSourceContextLength: number
}

export interface GenerateQuizRequest {
  topicId: number
  difficulty: Difficulty
  questionCount: number
  sourceContext?: string
}

export interface OptionView {
  id: number
  position: number
  text: string
}

export interface QuestionView {
  id: number
  position: number
  text: string
  options: OptionView[]
}

export interface Quiz {
  id: number
  topic: TopicRef
  difficulty: Difficulty
  questionCount: number
  provider: ProviderType
  createdAt: string
  questions: QuestionView[]
}

export interface Parameters {
  previousMasteryWeight: number
  latestAttemptWeight: number
  accuracyWeight: number
  streakWeight: number
  easyUpperThreshold: number
  hardLowerThreshold: number
  hysteresisMargin: number
  initialMastery: number
}

export interface AdaptationChange {
  accuracy: number
  streakScore: number
  /** Performance before the difficulty credit; null (with the next two) for attempts from before the credit. */
  performanceScore: number | null
  quizDifficulty: Difficulty | null
  difficultyCredit: number | null
  /** performanceScore × difficultyCredit: the value that entered the mastery update. */
  attemptScore: number
  previousMastery: number
  newMastery: number
  previousDifficulty: Difficulty
  newDifficulty: Difficulty
  decision: DifficultyDecision
  reason: string
  parameters: Parameters
}

export interface ReviewOption {
  id: number
  position: number
  text: string
  /** Only present once the attempt is completed. */
  correct: boolean | null
}

export interface ReviewQuestion {
  id: number
  position: number
  text: string
  options: ReviewOption[]
  selectedOptionId: number | null
  correct: boolean | null
  explanation: string | null
  sourceTitle: string | null
  sourceUrl: string | null
}

export interface AttemptResult {
  correctCount: number
  incorrectCount: number
  unansweredCount: number
  totalQuestions: number
  accuracy: number
  longestStreak: number
  attemptScore: number
}

export interface AttemptDetail {
  id: number
  status: AttemptStatus
  quizId: number
  topic: TopicRef
  difficulty: Difficulty
  provider: ProviderType
  startedAt: string
  submittedAt: string | null
  durationSeconds: number | null
  questions: ReviewQuestion[]
  result: AttemptResult | null
  adaptation: AdaptationChange | null
}

export interface AttemptSummary {
  id: number
  status: AttemptStatus
  quizId: number
  topic: TopicRef
  difficulty: Difficulty
  totalQuestions: number
  correctCount: number | null
  accuracy: number | null
  startedAt: string
  submittedAt: string | null
  durationSeconds: number | null
}

export interface SubmittedAnswer {
  questionId: number
  optionId: number
}

export interface TopicMastery {
  topic: TopicRef
  category: string
  mastery: number
  currentDifficulty: Difficulty
  band: Difficulty
  attemptsCount: number
  lastAttemptAt: string | null
  practiced: boolean
}

export interface Recommendation {
  topic: TopicRef
  difficulty: Difficulty
  mastery: number | null
  reason: string
}

export interface AdaptationOverview {
  parameters: Parameters
  defaults: Parameters
  initialDifficulty: Difficulty
  epoch: number
  lastResetAt: string | null
  updatedAt: string
}

export interface AdaptationEvent {
  id: number
  type: AdaptationEventType
  epoch: number
  topic: TopicRef | null
  attemptId: number | null
  previousMastery: number | null
  newMastery: number | null
  accuracy: number | null
  streakScore: number | null
  performanceScore: number | null
  quizDifficulty: Difficulty | null
  difficultyCredit: number | null
  attemptScore: number | null
  previousDifficulty: Difficulty | null
  newDifficulty: Difficulty | null
  decision: DifficultyDecision | null
  reason: string
  parameters: Parameters
  createdAt: string
}

export interface ResetResponse {
  topicsReset: number
  epoch: number
  parameters: Parameters
  message: string
}

export interface DashboardStatistics {
  completedQuizzes: number
  averageAccuracy: number | null
  overallMastery: number | null
  topicsPracticed: number
  totalTopics: number
  totalStudySeconds: number
}

export interface Dashboard {
  statistics: DashboardStatistics
  recentAttempts: AttemptSummary[]
  topicMastery: TopicMastery[]
  weakAreas: TopicMastery[]
  /** Practised topics below this mastery are weak areas: the learner's current initial mastery. */
  weakAreaThreshold: number
  /** The learner's current difficulty bands, for threshold ticks on mastery bars. */
  bandThresholds: { easyUpperThreshold: number; hardLowerThreshold: number }
  recommendation: Recommendation | null
  popularTopics: { topic: Topic; completedAttempts: number }[]
}
