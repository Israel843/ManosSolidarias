-- Ejecutar una vez en Supabase > SQL Editor.
-- Crea el bucket público que usa la sección de videos de demostración.
-- Permite MP4 y WebM de hasta 50 MiB; los archivos se cargan desde el Dashboard.
insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values (
    'demo-videos',
    'demo-videos',
    true,
    52428800,
    array['video/mp4', 'video/webm']::text[]
)
on conflict (id) do update set
    name = excluded.name,
    public = excluded.public,
    file_size_limit = excluded.file_size_limit,
    allowed_mime_types = excluded.allowed_mime_types;
