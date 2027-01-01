/** DTOs mirrored from the API (`/v1`). Keep in sync with com.prova.*Dtos. */

export type TokenPair = {
  accessToken: string;
  expiresInSeconds: number;
  refreshToken: string;
  userId: string;
  guest: boolean;
};

export type ConsentType = 'AUDIO_PROCESSING' | 'JOB_POSTING' | 'CV' | 'FOLLOW_UP';

export type ConsentView = {
  type: ConsentType;
  textVersion: string;
  grantedAt: string;
  revokedAt: string | null;
};

export type ConsentRequirement = {
  type: ConsentType;
  currentVersion: string;
  processors: string[];
};

export const ROLES = ['GENERAL_HR', 'SOFTWARE', 'SALES', 'CUSTOMER_SERVICE', 'TEACHING', 'INTERN_GRAD'] as const;
export type Role = (typeof ROLES)[number];

export const EXPERIENCE_LEVELS = ['NEW_GRAD', 'JUNIOR', 'MID', 'SENIOR'] as const;
export type ExperienceLevel = (typeof EXPERIENCE_LEVELS)[number];

/** PATCH /v1/me/profile replaces the whole profile; send every field. */
export type Profile = {
  targetRole: Role | null;
  experienceLevel: ExperienceLevel | null;
  /** ISO date (YYYY-MM-DD). */
  interviewDate: string | null;
  /** HH:mm:ss, local time. */
  dailyReminder: string | null;
};

export type Me = {
  id: string;
  guest: boolean;
  email: string | null;
  appleLinked: boolean;
  profile: Profile | null;
  consents: ConsentView[];
};

export type Question = {
  id: string;
  role: Role;
  difficulty: number;
  text: string;
  expectedPoints: string[];
  prepSeconds: number;
  reviewStatus: string;
};

export type ReadingText = {
  id: string;
  level: number;
  title: string;
  text: string;
  wordCount: number;
  reviewStatus: string;
};

export type AttemptType = 'READING' | 'INTERVIEW' | 'LESSON';

export type AttemptStatus =
  | 'CREATED'
  | 'UPLOADED'
  | 'PROCESSING'
  | 'COMPLETED'
  | 'INSUFFICIENT_AUDIO'
  | 'FAILED';

export const FINAL_STATUSES: readonly AttemptStatus[] = ['COMPLETED', 'INSUFFICIENT_AUDIO', 'FAILED'];

export type AttemptSummary = {
  id: string;
  type: AttemptType;
  status: AttemptStatus;
  readingTextId: string | null;
  questionId: string | null;
  lessonId: string | null;
  sessionId: string | null;
  durationMs: number | null;
  cameraEnabled: boolean;
  failureReason: string | null;
  createdAt: string;
  completedAt: string | null;
  total: number | null;
};

export type Upload = {
  url: string;
  method: 'PUT';
  headers: Record<string, string>;
  expiresAt: string;
};

export type AttemptCreated = { attempt: AttemptSummary; upload: Upload | null };

export type Criterion = 'ACCURACY' | 'CONTENT' | 'CLARITY' | 'FLUENCY' | 'TEMPO' | 'CAMERA' | 'VOICE';

export type CriterionScore = {
  criterion: Criterion;
  /** null = not measured in this attempt. */
  score: number | null;
  weight: number;
  label: string | null;
};

export type PriorityFix = {
  criterion: Criterion;
  code: string;
  params: Record<string, unknown>;
};

export type AlignmentStep = {
  op: 'MATCH' | 'WRONG' | 'SKIPPED' | 'INSERTED';
  expected: string | null;
  recognized: string | null;
};

export type AttemptMetrics = {
  syllablesPerSecond: number | null;
  alignment: AlignmentStep[] | null;
  /** Filler word → how often it was said (from the scoring config's list). */
  fillerWords?: Record<string, number> | null;
  /** On-device ratios when the camera was on. */
  camera?: { gazeRatio: number; headStability: number; framingRatio: number; smileRatio: number | null } | null;
};

export type ContentScores = {
  relevance: number;
  example: number;
  structure: number;
  roleFit: number;
  concision: number;
  total?: number;
};

export type EvaluationItem = { text: string; evidence: string };

export type Evaluation = {
  scores: ContentScores;
  strengths: EvaluationItem[];
  improvements: EvaluationItem[];
  improvedAnswer: string | null;
};

export type AttemptResult = {
  total: number | null;
  beta: boolean;
  scoringVersion: string | null;
  criteria: CriterionScore[] | null;
  priorityFix: PriorityFix | null;
  transcript: string | null;
  metrics: AttemptMetrics | null;
  /** Only for interview answers. */
  evaluation?: Evaluation | null;
};

export type AttemptDetail = {
  attempt: AttemptSummary;
  stage: string | null;
  result: AttemptResult | null;
  audioUrl: string | null;
};

export type Comparison = {
  questionId: string;
  completedCount: number;
  first: AttemptDetail | null;
  latest: AttemptDetail | null;
};

export type AttemptPage = { items: AttemptSummary[]; nextCursor: string | null };

export type LessonKind = 'SUSTAINED_VOICE' | 'READ_TEXT' | 'FREE_SPEECH' | 'ANSWER';
export type LessonStatus = 'LOCKED' | 'OPEN' | 'COMPLETED';

export type Lesson = {
  id: string;
  unitId: string;
  position: number;
  title: string;
  kind: LessonKind;
  instructions: string;
  /** Text to read, topic or question; null for sustained-voice lessons. */
  content: string | null;
  maxSeconds: number;
  reviewStatus: string;
  status: LessonStatus;
  bestScore: number | null;
  /** ISO date; the lesson is suggested again from this day. */
  reviewAt: string | null;
};

export type Unit = {
  id: string;
  position: number;
  title: string;
  description: string;
  focus: string;
  reviewStatus: string;
  completedCount: number;
  lessons: Lesson[];
};

export type RecommendationReason = 'REVIEW_DUE' | 'WEAK_CRITERION' | 'NEXT_IN_PATH';

export type Recommendation = {
  lessonId: string;
  unitId: string;
  title: string;
  reason: RecommendationReason;
  criterion: Criterion | null;
};

export type TrendPoint = {
  attemptId: string;
  type: AttemptType;
  completedAt: string;
  total: number | null;
  criteria: Partial<Record<Criterion, number>>;
};

export type Progress = {
  streak: number;
  practicedToday: boolean;
  recommendation: Recommendation | null;
  reviewDue: string[];
  trend: TrendPoint[];
};

export type SessionAnswer = {
  attemptId: string;
  questionId: string;
  questionText: string;
  followUp: boolean;
  status: AttemptStatus;
  failureReason: string | null;
  total: number | null;
};

export type SessionWeakness = {
  criterion: Criterion;
  average: number;
  belowPass: number;
  measured: number;
  lowestAttemptId: string;
  /** Advice from the lowest answer; null when that answer's own advice is about something else. */
  fix: PriorityFix | null;
};

/** All answers of one prova together. */
export type SessionReport = {
  sessionId: string;
  startedAt: string;
  beta: boolean;
  /** Answers still being analysed; the rest of the report may change until this is 0. */
  pendingCount: number;
  averageTotal: number | null;
  answers: SessionAnswer[];
  weakness: SessionWeakness | null;
  lesson: { lessonId: string; title: string } | null;
  bestAttemptId: string | null;
  retryQuestionId: string | null;
};

/** The newest scored answer to one question of the bank. */
export type QuestionHistoryItem = { questionId: string; lastTotal: number; lastAnsweredAt: string };
