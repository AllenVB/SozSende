-- Questions generated from a job posting belong to one user. Only the generated questions are stored;
-- the posting text itself is never persisted.
alter table questions add column owner_user_id uuid references users (id) on delete cascade;
-- One posting yields one batch; the daily limit counts batches, not questions.
alter table questions add column batch_id uuid;
alter table questions add column position smallint;
alter table questions add column created_at timestamptz not null default now();
create index ix_questions_owner on questions (owner_user_id, created_at desc) where owner_user_id is not null;
