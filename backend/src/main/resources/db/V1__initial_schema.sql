-- CareerForge AI initial PostgreSQL schema for Supabase

-- Reusable updated_at trigger function
create or replace function public.set_updated_at()
returns trigger
language plpgsql
security invoker
set search_path = ''
as $$
begin
  new.updated_at = now();
  return new;
end;
$$;

-- 1. users
create table if not exists public.users (
  id uuid primary key default gen_random_uuid(),
  name text not null,
  email text not null unique,
  password_hash text not null,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create trigger trg_users_updated_at
  before update on public.users
  for each row execute function public.set_updated_at();

-- 2. resumes
create table if not exists public.resumes (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.users(id) on delete cascade,
  file_name text not null,
  file_url text not null,
  resume_score numeric(5, 2) check (resume_score is null or (resume_score >= 0 and resume_score <= 100)),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists idx_resumes_user_id on public.resumes (user_id);

create trigger trg_resumes_updated_at
  before update on public.resumes
  for each row execute function public.set_updated_at();

-- 3. skills
create table if not exists public.skills (
  id uuid primary key default gen_random_uuid(),
  name text not null unique,
  category text not null
);

create index if not exists idx_skills_category on public.skills (category);

-- 4. user_skills
create table if not exists public.user_skills (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.users(id) on delete cascade,
  skill_id uuid not null references public.skills(id) on delete cascade,
  proficiency text not null,
  constraint uq_user_skills_user_skill unique (user_id, skill_id)
);

create index if not exists idx_user_skills_user_id on public.user_skills (user_id);
create index if not exists idx_user_skills_skill_id on public.user_skills (skill_id);

-- 5. jobs
create table if not exists public.jobs (
  id uuid primary key default gen_random_uuid(),
  title text not null,
  company text not null,
  description text not null,
  created_at timestamptz not null default now()
);

create index if not exists idx_jobs_company on public.jobs (company);
create index if not exists idx_jobs_created_at on public.jobs (created_at desc);

-- 6. job_skills
create table if not exists public.job_skills (
  id uuid primary key default gen_random_uuid(),
  job_id uuid not null references public.jobs(id) on delete cascade,
  skill_id uuid not null references public.skills(id) on delete cascade,
  constraint uq_job_skills_job_skill unique (job_id, skill_id)
);

create index if not exists idx_job_skills_job_id on public.job_skills (job_id);
create index if not exists idx_job_skills_skill_id on public.job_skills (skill_id);

-- 7. dsa_progress
create table if not exists public.dsa_progress (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.users(id) on delete cascade,
  topic text not null,
  problems_solved integer not null default 0 check (problems_solved >= 0),
  problems_attempted integer not null default 0 check (problems_attempted >= problems_solved),
  accuracy numeric(5, 2) not null default 0 check (accuracy >= 0 and accuracy <= 100),
  average_time numeric(8, 2) not null default 0 check (average_time >= 0),
  updated_at timestamptz not null default now(),
  constraint uq_dsa_progress_user_topic unique (user_id, topic)
);

create index if not exists idx_dsa_progress_user_id on public.dsa_progress (user_id);

create trigger trg_dsa_progress_updated_at
  before update on public.dsa_progress
  for each row execute function public.set_updated_at();

-- 8. interviews
create table if not exists public.interviews (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.users(id) on delete cascade,
  interview_type text not null,
  score numeric(5, 2) check (score is null or (score >= 0 and score <= 100)),
  feedback text,
  created_at timestamptz not null default now()
);

create index if not exists idx_interviews_user_id on public.interviews (user_id);
create index if not exists idx_interviews_created_at on public.interviews (created_at desc);

-- 9. predictions
create table if not exists public.predictions (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references public.users(id) on delete cascade,
  readiness_score numeric(5, 2) not null check (readiness_score >= 0 and readiness_score <= 100),
  model_version text not null,
  created_at timestamptz not null default now()
);

create index if not exists idx_predictions_user_id on public.predictions (user_id);
create index if not exists idx_predictions_created_at on public.predictions (created_at desc);

-- Row Level Security (protect public schema from Supabase Data API exposure)
alter table public.users enable row level security;
alter table public.resumes enable row level security;
alter table public.skills enable row level security;
alter table public.user_skills enable row level security;
alter table public.jobs enable row level security;
alter table public.job_skills enable row level security;
alter table public.dsa_progress enable row level security;
alter table public.interviews enable row level security;
alter table public.predictions enable row level security;

-- Revoke anon access across all application tables
revoke all on table
  public.users,
  public.resumes,
  public.skills,
  public.user_skills,
  public.jobs,
  public.job_skills,
  public.dsa_progress,
  public.interviews,
  public.predictions
from anon;

-- Policies for authenticated Supabase Data API role (defense in depth)
create policy users_select_own on public.users
  for select to authenticated
  using ((select auth.uid()) = id);

create policy users_update_own on public.users
  for update to authenticated
  using ((select auth.uid()) = id)
  with check ((select auth.uid()) = id);

create policy resumes_select_own on public.resumes
  for select to authenticated
  using ((select auth.uid()) = user_id);
create policy resumes_insert_own on public.resumes
  for insert to authenticated
  with check ((select auth.uid()) = user_id);
create policy resumes_update_own on public.resumes
  for update to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);
create policy resumes_delete_own on public.resumes
  for delete to authenticated
  using ((select auth.uid()) = user_id);

create policy user_skills_select_own on public.user_skills
  for select to authenticated
  using ((select auth.uid()) = user_id);
create policy user_skills_insert_own on public.user_skills
  for insert to authenticated
  with check ((select auth.uid()) = user_id);
create policy user_skills_update_own on public.user_skills
  for update to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);
create policy user_skills_delete_own on public.user_skills
  for delete to authenticated
  using ((select auth.uid()) = user_id);

create policy dsa_progress_select_own on public.dsa_progress
  for select to authenticated
  using ((select auth.uid()) = user_id);
create policy dsa_progress_insert_own on public.dsa_progress
  for insert to authenticated
  with check ((select auth.uid()) = user_id);
create policy dsa_progress_update_own on public.dsa_progress
  for update to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);
create policy dsa_progress_delete_own on public.dsa_progress
  for delete to authenticated
  using ((select auth.uid()) = user_id);

create policy interviews_select_own on public.interviews
  for select to authenticated
  using ((select auth.uid()) = user_id);
create policy interviews_insert_own on public.interviews
  for insert to authenticated
  with check ((select auth.uid()) = user_id);
create policy interviews_update_own on public.interviews
  for update to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);
create policy interviews_delete_own on public.interviews
  for delete to authenticated
  using ((select auth.uid()) = user_id);

create policy predictions_select_own on public.predictions
  for select to authenticated
  using ((select auth.uid()) = user_id);
create policy predictions_insert_own on public.predictions
  for insert to authenticated
  with check ((select auth.uid()) = user_id);
create policy predictions_update_own on public.predictions
  for update to authenticated
  using ((select auth.uid()) = user_id)
  with check ((select auth.uid()) = user_id);
create policy predictions_delete_own on public.predictions
  for delete to authenticated
  using ((select auth.uid()) = user_id);

create policy skills_select_authenticated on public.skills
  for select to authenticated
  using (true);

create policy jobs_select_authenticated on public.jobs
  for select to authenticated
  using (true);

create policy job_skills_select_authenticated on public.job_skills
  for select to authenticated
  using (true);
