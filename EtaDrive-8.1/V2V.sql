begin;
alter table public.etadrive_samples
 add column if not exists vehicle_id text,
 add column if not exists v2v_state text,
 add column if not exists own_zone_mm integer,
 add column if not exists peer_age_ms integer,
 add column if not exists peer_dir text,
 add column if not exists peer_flags integer,
 add column if not exists peer_kmh real,
 add column if not exists peer_rpm real,
 add column if not exists peer_zone_mm integer,
 add column if not exists peer_front_mm integer,
 add column if not exists peer_ax real,
 add column if not exists peer_ay real,
 add column if not exists peer_az real;
notify pgrst,'reload schema';
commit;
select vehicle_id,captured_at,v2v_state,peer_kmh,peer_zone_mm from public.etadrive_samples order by captured_at desc limit 10;
