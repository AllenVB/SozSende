/** DTOs mirrored from the API (`/v1`). Keep in sync with com.prova.*Dtos. */

export type TokenPair = {
  accessToken: string;
  expiresInSeconds: number;
  refreshToken: string;
  userId: string;
  guest: boolean;
};

export type ConsentType = 'AUDIO_PROCESSING';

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

export type Me = {
  id: string;
  guest: boolean;
  email: string | null;
  appleLinked: boolean;
  consents: ConsentView[];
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

export type Criterion = 'ACCURACY' | 'CONTENT' | 'CLARITY' | 'FLUENCY' | 'TEMPO' | 'CAMERA';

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
};

export type AttemptResult = {
  total: number | null;
  beta: boolean;
  scoringVersion: string | null;
  criteria: CriterionScore[] | null;
  priorityFix: PriorityFix | null;
  transcript: string | null;
  metrics: AttemptMetrics | null;
};

export type AttemptDetail = {
  attempt: AttemptSummary;
  stage: string | null;
  result: AttemptResult | null;
  audioUrl: string | null;
};

export type AttemptPage = { items: AttemptSummary[]; nextCursor: string | null };
