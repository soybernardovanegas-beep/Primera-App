-- Cuaderno: sincronización en la nube.
-- Ejecutar en Supabase Dashboard → SQL Editor → New query (mismo proyecto que Bitácora / Lector EPUB sirve).

create extension if not exists "pgcrypto";

-- Una fila por usuario con todo su cuaderno en JSON (días, notas, hábitos, etc.).
create table if not exists public.cuaderno_sync (
  user_id uuid primary key default auth.uid() references auth.users (id) on delete cascade,
  data jsonb not null default '{}'::jsonb,
  device text,
  updated_at timestamptz not null default clock_timestamp()
);

-- updated_at lo fija SIEMPRE el servidor: la app lo usa para detectar conflictos entre dispositivos.
create or replace function public.cuaderno_touch()
returns trigger language plpgsql as $$
begin
  new.updated_at = clock_timestamp();
  return new;
end;
$$;
drop trigger if exists cuaderno_sync_touch on public.cuaderno_sync;
create trigger cuaderno_sync_touch before insert or update on public.cuaderno_sync
  for each row execute function public.cuaderno_touch();

alter table public.cuaderno_sync enable row level security;
drop policy if exists "Cada usuario maneja su cuaderno" on public.cuaderno_sync;
create policy "Cada usuario maneja su cuaderno" on public.cuaderno_sync
  for all using (auth.uid() = user_id) with check (auth.uid() = user_id);

-- Bucket privado para fotos y notas de voz: carpeta = id del usuario.
insert into storage.buckets (id, name, public) values ('cuaderno-files', 'cuaderno-files', false)
  on conflict (id) do nothing;

drop policy if exists "Cuaderno files: leer propios" on storage.objects;
create policy "Cuaderno files: leer propios" on storage.objects for select
  using (bucket_id = 'cuaderno-files' and (storage.foldername(name))[1] = auth.uid()::text);
drop policy if exists "Cuaderno files: subir propios" on storage.objects;
create policy "Cuaderno files: subir propios" on storage.objects for insert
  with check (bucket_id = 'cuaderno-files' and (storage.foldername(name))[1] = auth.uid()::text);
drop policy if exists "Cuaderno files: actualizar propios" on storage.objects;
create policy "Cuaderno files: actualizar propios" on storage.objects for update
  using (bucket_id = 'cuaderno-files' and (storage.foldername(name))[1] = auth.uid()::text);
drop policy if exists "Cuaderno files: borrar propios" on storage.objects;
create policy "Cuaderno files: borrar propios" on storage.objects for delete
  using (bucket_id = 'cuaderno-files' and (storage.foldername(name))[1] = auth.uid()::text);
