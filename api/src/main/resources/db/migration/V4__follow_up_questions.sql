-- Owned questions come from two places; the job-posting list must not mix with interviewer follow-ups.
alter table questions add column source varchar(20) not null default 'BANK';
update questions set source = 'JOB_POSTING' where owner_user_id is not null;
-- 0 for a main question, 1 for a follow-up to it, 2 for a follow-up to that.
alter table questions add column follow_up_depth smallint not null default 0;

-- At most one follow-up decision per answer. The row is claimed before the AI call, so repeated or
-- concurrent requests never pay for a second one.
create table follow_ups (
    attempt_id  uuid primary key references attempts (id) on delete cascade,
    status      varchar(20) not null,
    question_id varchar(40) references questions (id) on delete cascade,
    created_at  timestamptz not null
);
create index ix_follow_ups_question on follow_ups (question_id);
