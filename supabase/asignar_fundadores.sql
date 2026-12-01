-- Ejecutar como administrador después de esquema_manos_solidarias.sql.
-- Consulta las fundaciones pendientes:
--   select id, nombre from public.fundaciones where usuario_id is null order by id;
-- Consulta las cuentas reales de Supabase Auth y su fundación actual:
--   select u.id, u.email, f.id as fundacion_actual
--   from auth.users u left join public.fundaciones f on f.usuario_id = u.id order by u.email;
-- Si el fundador aún no tiene cuenta, regístralo primero como donante para
-- luego vincularlo a la fundación existente sin crear otra fila.

begin;

create temporary table asignaciones_fundador (
    fundacion_id bigint primary key,
    usuario_id uuid not null unique
) on commit drop;

-- Completa una fila por fundación sin fundador usando los IDs confirmados.
insert into asignaciones_fundador (fundacion_id, usuario_id) values
    (2, 'UUID_CONFIRMADO_PARA_PALLINI'),
    (3, 'UUID_CONFIRMADO_PARA_ALALAY');

lock table public.fundaciones in share row exclusive mode;

do $$
begin
    if exists (
        select 1 from asignaciones_fundador a
        left join public.fundaciones f on f.id = a.fundacion_id
        left join auth.users u on u.id = a.usuario_id
        where f.id is null or u.id is null
          or (f.usuario_id is not null and f.usuario_id <> a.usuario_id)
    ) then
        raise exception 'Revisa las asignaciones: hay IDs inexistentes o se intenta cambiar un fundador confirmado.';
    end if;

    if exists (
        select 1 from asignaciones_fundador a
        join public.fundaciones f on f.usuario_id = a.usuario_id
        where f.id <> a.fundacion_id
    ) then
        raise exception 'Un usuario ya es fundador de otra fundación. Verifica los IDs antes de continuar.';
    end if;

    update public.fundaciones f
    set usuario_id = a.usuario_id
    from asignaciones_fundador a
    where f.id = a.fundacion_id and f.usuario_id is null;

    if exists (select 1 from public.fundaciones where usuario_id is null) then
        raise exception 'Aún hay fundaciones sin fundador. Completa todas las asignaciones para continuar.';
    end if;

    insert into public.perfiles (id, correo, rol)
    select u.id, coalesce(u.email, ''), 'FUNDACION'
    from auth.users u join asignaciones_fundador a on a.usuario_id = u.id
    on conflict (id) do update set rol = excluded.rol;
end;
$$;

alter table public.fundaciones validate constraint fundacion_con_fundador;
alter table public.fundaciones alter column usuario_id set not null;

commit;
