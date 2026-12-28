-- Deleting an attempt must not give its analysis back. Only the number of analyses per day is kept,
-- nothing about what was said or practised; it goes with the account.
create table deleted_usage (
    user_id         uuid not null references users (id) on delete cascade,
    day             date not null,
    analyses        integer not null,
    free_follow_ups integer not null,
    primary key (user_id, day)
);
-- The one free answer to this follow-up was given and then deleted; later answers use up the plan.
alter table questions add column free_answer_deleted boolean not null default false;
