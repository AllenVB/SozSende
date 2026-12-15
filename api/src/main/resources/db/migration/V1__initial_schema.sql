-- Initial schema for prova (SPEC section 9).

create table users (
    id          uuid primary key,
    apple_sub   varchar(255) unique,
    email       varchar(320),
    is_guest    boolean      not null,
    created_at  timestamptz  not null default now(),
    deleted_at  timestamptz
);
create unique index ux_users_email_active on users (lower(email)) where deleted_at is null and email is not null;

create table refresh_tokens (
    id          uuid primary key,
    user_id     uuid         not null references users (id) on delete cascade,
    family_id   uuid         not null,
    token_hash  varchar(64)  not null unique,
    expires_at  timestamptz  not null,
    revoked_at  timestamptz,
    created_at  timestamptz  not null default now()
);
create index ix_refresh_tokens_family on refresh_tokens (family_id);

create table email_codes (
    id          uuid primary key,
    email_hash  varchar(64)  not null,
    code_hash   varchar(64)  not null,
    expires_at  timestamptz  not null,
    attempts    int          not null default 0,
    consumed_at timestamptz,
    created_at  timestamptz  not null default now()
);
create index ix_email_codes_email on email_codes (email_hash, created_at desc);

create table profiles (
    user_id          uuid primary key references users (id) on delete cascade,
    target_role      varchar(40),
    experience_level varchar(20),
    interview_date   date,
    daily_reminder   time,
    updated_at       timestamptz not null default now()
);

create table consents (
    id           uuid primary key,
    user_id      uuid        not null references users (id) on delete cascade,
    type         varchar(40) not null,
    text_version varchar(20) not null,
    granted_at   timestamptz not null,
    revoked_at   timestamptz
);
create index ix_consents_user_type on consents (user_id, type);

create table questions (
    id              varchar(40) primary key,
    role            varchar(30) not null,
    difficulty      smallint    not null,
    text            text        not null,
    expected_points jsonb       not null,
    prep_seconds    int         not null,
    review_status   varchar(20) not null
);
create index ix_questions_role on questions (role, difficulty);

create table reading_texts (
    id            varchar(40) primary key,
    level         smallint    not null,
    title         varchar(120) not null,
    text          text        not null,
    word_count    int         not null,
    review_status varchar(20) not null
);

create table units (
    id            varchar(40) primary key,
    position      int          not null unique,
    title         varchar(120) not null,
    description   text         not null,
    focus         varchar(20)  not null,
    review_status varchar(20)  not null
);

create table lessons (
    id            varchar(40) primary key,
    unit_id       varchar(40)  not null references units (id),
    position      int          not null,
    title         varchar(120) not null,
    kind          varchar(30)  not null,
    instructions  text         not null,
    content       text,
    max_seconds   int          not null,
    review_status varchar(20)  not null,
    unique (unit_id, position)
);

create table attempts (
    id              uuid primary key,
    user_id         uuid        not null references users (id) on delete cascade,
    type            varchar(20) not null,
    question_id     varchar(40) references questions (id),
    reading_text_id varchar(40) references reading_texts (id),
    lesson_id       varchar(40) references lessons (id),
    session_id      uuid,
    status          varchar(30) not null,
    audio_key       varchar(300),
    duration_ms     int,
    camera_enabled  boolean     not null default false,
    idempotency_key varchar(80) not null,
    failure_reason  varchar(60),
    created_at      timestamptz not null default now(),
    submitted_at    timestamptz,
    completed_at    timestamptz,
    unique (user_id, idempotency_key)
);
create index ix_attempts_user_created on attempts (user_id, created_at desc, id desc);
create index ix_attempts_audio_retention on attempts (created_at) where audio_key is not null;

create table transcripts (
    attempt_id uuid primary key references attempts (id) on delete cascade,
    text       text        not null,
    words      jsonb       not null,
    provider   varchar(30) not null
);

create table attempt_metrics (
    attempt_id        uuid primary key references attempts (id) on delete cascade,
    syllables_per_sec numeric(6, 2),
    filler_sounds     int   not null default 0,
    filler_words      jsonb not null,
    long_pauses       jsonb not null,
    repetitions       int   not null default 0,
    alignment         jsonb,
    camera            jsonb
);

create table attempt_scores (
    attempt_id      uuid primary key references attempts (id) on delete cascade,
    total           numeric(4, 1) not null,
    criteria        jsonb         not null,
    scoring_version varchar(20)   not null,
    priority_fix    jsonb
);

create table content_evaluations (
    attempt_id     uuid primary key references attempts (id) on delete cascade,
    result         jsonb       not null,
    provider       varchar(30) not null,
    model          varchar(80),
    prompt_version varchar(20) not null
);

create table lesson_progress (
    user_id         uuid        not null references users (id) on delete cascade,
    lesson_id       varchar(40) not null references lessons (id),
    best_score      numeric(4, 1),
    completed_at    timestamptz,
    review_at       date,
    last_attempt_at timestamptz,
    primary key (user_id, lesson_id)
);

create table analysis_jobs (
    id          uuid primary key,
    attempt_id  uuid        not null unique references attempts (id) on delete cascade,
    status      varchar(20) not null,
    retry_count int         not null default 0,
    next_run_at timestamptz not null,
    locked_at   timestamptz,
    last_error  varchar(300),
    created_at  timestamptz not null default now()
);
create index ix_analysis_jobs_ready on analysis_jobs (status, next_run_at);

create table usage_costs (
    id             bigserial primary key,
    attempt_id     uuid           not null references attempts (id) on delete cascade,
    provider       varchar(30)    not null,
    units          numeric(12, 3) not null,
    estimated_cost numeric(10, 5) not null,
    created_at     timestamptz    not null default now()
);

create table subscriptions (
    user_id                 uuid primary key references users (id) on delete cascade,
    plan                    varchar(40) not null,
    status                  varchar(20) not null,
    expires_at              timestamptz,
    updated_at              timestamptz not null default now()
);
