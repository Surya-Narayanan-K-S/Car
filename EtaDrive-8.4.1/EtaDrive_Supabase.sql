-- EtaDrive 6. Run once in the intended Supabase project's SQL Editor.
-- A transaction prevents a partial setup. Existing objects are never replaced.
begin;
create table public.etadrive_samples (
  sample_id uuid primary key,
  owner_id uuid not null default auth.uid() references auth.users(id) on delete cascade deferrable initially immediate,
  session_id uuid not null,
  sample_no bigint not null,
  captured_at timestamptz not null,
  received_at timestamptz not null default now(),
  packet text not null check (packet in ('STATUS','IMU','WHEEL')),
  rpm real,
  speed_kmh real,
  distance_cm real,
  front_state text not null check (front_state in ('UNKNOWN','NO_ECHO','BLOCKED','CHECKING','CLEAR')),
  uno_link text not null,
  uno_rx text, uno_out text,
  left_pwm smallint check (left_pwm between 0 and 255),
  right_pwm smallint check (right_pwm between 0 and 255),
  uart_ok boolean, release_needed boolean, uno_age_ms integer,
  s3_tx text not null, held_command text, ack_no integer,
  drive_ready boolean, stop_pressed boolean, stop_latched boolean, buzzer_on boolean,
  encoder_state text, pulses_total bigint, edges bigint, fast_edges bigint, sample_ms integer,
  imu_online boolean, imu_address integer, chip_c real,
  ax_g real, ay_g real, az_g real, gx_dps real, gy_dps real, gz_dps real,
  check (distance_cm is null or distance_cm between 2 and 400),
  check ((front_state in ('UNKNOWN','NO_ECHO')) = (distance_cm is null))
);
create index etadrive_by_time on public.etadrive_samples(owner_id, captured_at desc, sample_no desc);
create index etadrive_by_session on public.etadrive_samples(owner_id, session_id, sample_no);
alter table public.etadrive_samples enable row level security;
revoke all on public.etadrive_samples from public, anon, authenticated;
grant select, insert on public.etadrive_samples to authenticated;
create policy etadrive_read_own on public.etadrive_samples for select to authenticated
  using ((select auth.uid()) = owner_id);
create policy etadrive_append_own on public.etadrive_samples for insert to authenticated
  with check ((select auth.uid()) = owner_id);
-- PG 15+ view keeps the calling user's row restrictions.
create view public.etadrive_latest with (security_invoker=true) as
select distinct on (owner_id) owner_id, captured_at, session_id, rpm, speed_kmh, distance_cm,
  front_state, uno_link, s3_tx, uno_rx, uno_out, left_pwm, right_pwm, stop_pressed, stop_latched,
  encoder_state, pulses_total, imu_online, chip_c, ax_g, ay_g, az_g, gx_dps, gy_dps, gz_dps,
  sample_no, packet, received_at
from public.etadrive_samples order by owner_id, captured_at desc, sample_no desc;
revoke all on public.etadrive_latest from public, anon, authenticated;
grant select on public.etadrive_latest to authenticated;
notify pgrst, 'reload schema';
commit;
-- In Table Editor open etadrive_latest, or run this query to see recent readings.
select captured_at, rpm, speed_kmh, distance_cm, front_state, s3_tx, uno_out,
       left_pwm, right_pwm, pulses_total, ax_g, ay_g, az_g, gx_dps, gy_dps, gz_dps, chip_c
from public.etadrive_samples order by captured_at desc, sample_no desc limit 50;
