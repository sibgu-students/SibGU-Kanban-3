-- SibGU Kanban 3.0 — установка после 00_reset_application.sql в существующем учебном Supabase.
-- Вставить целиком в Supabase > SQL Editor > New query > Run.
-- НЕ запускать в рабочей базе стороннего приложения.
-- Запускать после сброса старых таблиц. Сами пользователи Supabase Auth сбросом не удаляются.

create table if not exists public.kanban_profiles (
    user_id uuid primary key references auth.users(id) on delete cascade,
    display_name text not null check (char_length(display_name) between 1 and 80),
    created_at timestamptz not null default now()
);

create table if not exists public.kanban_rooms (
    id uuid primary key default gen_random_uuid(),
    name text not null check (char_length(name) between 1 and 100),
    owner_id uuid not null references auth.users(id),
    invite_code varchar(8) not null unique,
    created_at timestamptz not null default now()
);

create table if not exists public.kanban_members (
    room_id uuid not null references public.kanban_rooms(id) on delete cascade,
    user_id uuid not null references auth.users(id) on delete cascade,
    joined_at timestamptz not null default now(),
    primary key (room_id, user_id)
);
-- Ограничение количества попыток ввода кода одним аккаунтом.
create table if not exists public.kanban_join_limits (
    user_id uuid primary key references auth.users(id) on delete cascade,
    window_start timestamptz not null default now(),
    attempts integer not null default 0
);

create index if not exists kanban_members_user_idx on public.kanban_members (user_id);

create table if not exists public.kanban_tasks (
    id uuid primary key default gen_random_uuid(),
    room_id uuid not null references public.kanban_rooms(id) on delete cascade,
    title text not null check (char_length(title) between 1 and 160),
    description text not null default '' check (char_length(description) <= 4000),
    status text not null default 'todo' check (status in ('todo','doing','done')),
    creator_id uuid not null references auth.users(id),
    assignee_id uuid references auth.users(id),
    hidden boolean not null default false,
    due_at timestamptz,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    constraint kanban_assignee_matches_status check (
        (status = 'todo' and assignee_id is null) or
        (status in ('doing', 'done') and assignee_id is not null)
    ),
    constraint kanban_active_not_hidden check (not (status = 'doing' and hidden))
);
create index if not exists kanban_tasks_room_idx on public.kanban_tasks (room_id, created_at desc);

-- Под каждый файл создаём запись со ссылкой на приватный объект Supabase Storage.
-- Сами байты находятся НЕ в PostgreSQL.
create table if not exists public.kanban_attachments (
    id uuid primary key default gen_random_uuid(),
    room_id uuid not null references public.kanban_rooms(id) on delete cascade,
    task_id uuid not null references public.kanban_tasks(id) on delete cascade,
    uploader_id uuid not null references auth.users(id),
    storage_path text not null unique,
    file_name text not null check (char_length(file_name) between 1 and 255),
    media_type text not null default 'application/octet-stream',
    byte_size bigint not null default 0 check (byte_size >= 0),
    created_at timestamptz not null default now()
);
create index if not exists kanban_attachments_task_idx on public.kanban_attachments(task_id, created_at);

alter table public.kanban_profiles
    add column if not exists work_days integer[] not null default array[1,2,3,4,5]::integer[],
    add column if not exists work_start integer not null default 1020,
    add column if not exists work_end integer not null default 1260,
    add column if not exists reminders boolean not null default false;


-- Дополнительно к RLS закрываем ПРЯМОЙ доступ к таблицам из мобильного приложения.
alter table public.kanban_profiles enable row level security;
alter table public.kanban_rooms enable row level security;
alter table public.kanban_members enable row level security;
alter table public.kanban_tasks enable row level security;
alter table public.kanban_join_limits enable row level security;
alter table public.kanban_attachments enable row level security;
-- В MVP нет прямых RLS-политик. Чтение и запись — только через проверяющие RPC.
revoke all on table public.kanban_profiles, public.kanban_rooms,
    public.kanban_members, public.kanban_tasks, public.kanban_join_limits, public.kanban_attachments
    from public, anon, authenticated;

-- Генерация 8 символов: 32-символьный алфавит и ~40 бит случайности.
create or replace function public.kanban_make_code()
returns text language plpgsql volatile security definer set search_path = '' as $$
declare
    v_chars constant text := 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
    v_bytes bytea := pg_catalog.decode(pg_catalog.md5(pg_catalog.gen_random_uuid()::text), 'hex');
    v_code text := '';
    i integer;
begin
    for i in 0..7 loop
        v_code := v_code || pg_catalog.substr(v_chars,
            (pg_catalog.get_byte(v_bytes, i) % pg_catalog.length(v_chars)) + 1, 1);
    end loop;
    return v_code;
end;
$$;

-- Удалённое имя профиля: текущему пользователю разрешено только своё.
create or replace function public.kanban_ensure_profile(p_name text default null)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare
    v_uid uuid := auth.uid();
    v_name text;
    v_email text;
begin
    if v_uid is null then raise exception 'Сначала войдите в аккаунт'; end if;
    select u.email,
      coalesce(nullif(pg_catalog.btrim(u.raw_user_meta_data ->> 'display_name'), ''),
               pg_catalog.split_part(u.email,'@',1))
      into v_email, v_name from auth.users u where u.id = v_uid;
    v_name := coalesce(nullif(pg_catalog.btrim(p_name), ''), v_name);
    if char_length(v_name) > 80 then raise exception 'Имя слишком длинное'; end if;
    insert into public.kanban_profiles(user_id, display_name)
      values(v_uid, v_name)
      on conflict (user_id) do update
        set display_name = case when p_name is not null then excluded.display_name
                                else public.kanban_profiles.display_name end;
    return pg_catalog.jsonb_build_object('id',v_uid, 'name',
      (select display_name from public.kanban_profiles where user_id=v_uid), 'email',v_email);
end;
$$;

create or replace function public.kanban_get_profile()
returns jsonb language plpgsql security definer set search_path = '' as $$
declare v_uid uuid := auth.uid(); v_result jsonb;
begin
    if v_uid is null then raise exception 'Сначала войдите в аккаунт'; end if;
    select pg_catalog.jsonb_build_object('id',u.id, 'name',
        coalesce(p.display_name,pg_catalog.split_part(u.email,'@',1)), 'email',u.email)
    into v_result from auth.users u left join public.kanban_profiles p on p.user_id=u.id
    where u.id = v_uid;
    return v_result;
end;
$$;

create or replace function public.kanban_list_rooms()
returns jsonb language plpgsql security definer set search_path = '' as $$
declare v_uid uuid := auth.uid(); v_result jsonb;
begin
    if v_uid is null then raise exception 'Сначала войдите в аккаунт'; end if;
    select coalesce(pg_catalog.jsonb_agg(pg_catalog.jsonb_build_object(
       'id',r.id, 'name',r.name, 'owner_id',r.owner_id,
       'invite_code',r.invite_code,
       'role',case when r.owner_id=v_uid then 'owner' else 'member' end,
       'active_count',(select count(*) from public.kanban_tasks t
                       where t.room_id=r.id and t.status<>'done' and not t.hidden))
       order by r.created_at desc), '[]'::jsonb)
    into v_result
    from public.kanban_rooms r join public.kanban_members m on m.room_id=r.id
    where m.user_id=v_uid;
    return v_result;
end;
$$;

create or replace function public.kanban_create_room(p_name text)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare v_uid uuid := auth.uid(); v_name text := pg_catalog.btrim(p_name);
    v_room_id uuid; v_code text; i integer;
begin
    if v_uid is null then raise exception 'Сначала войдите в аккаунт'; end if;
    if v_name is null or char_length(v_name) not between 1 and 100 then
        raise exception 'Название комнаты должно содержать 1–100 символов'; end if;
    for i in 1..10 loop
       v_code := public.kanban_make_code();
       begin
           insert into public.kanban_rooms(name,owner_id,invite_code)
             values(v_name,v_uid,v_code) returning id into v_room_id;
           exit;
       exception when unique_violation then null;
       end;
    end loop;
    if v_room_id is null then raise exception 'Не удалось получить уникальный код'; end if;
    insert into public.kanban_members(room_id,user_id) values(v_room_id,v_uid);
    return pg_catalog.jsonb_build_object('id',v_room_id, 'name',v_name,
        'owner_id',v_uid,'invite_code',v_code,'role','owner','active_count',0);
end;
$$;

create or replace function public.kanban_join_room(p_code text)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare v_uid uuid := auth.uid(); v_room public.kanban_rooms%rowtype; v_attempts integer;
begin
    if v_uid is null then raise exception 'Сначала войдите в аккаунт'; end if;
    -- Неверный код — обычный результат, не EXCEPTION: попытка остаётся записанной.
    insert into public.kanban_join_limits(user_id,window_start,attempts)
      values(v_uid,now(),1)
      on conflict (user_id) do update set
        attempts=case when public.kanban_join_limits.window_start < now()-interval '10 minutes'
                      then 1 else public.kanban_join_limits.attempts+1 end,
        window_start=case when public.kanban_join_limits.window_start < now()-interval '10 minutes'
                          then now() else public.kanban_join_limits.window_start end
      returning attempts into v_attempts;
    if v_attempts>12 then
        return pg_catalog.jsonb_build_object('error','Слишком много попыток. Повторите через 10 минут.');
    end if;
    if p_code is null or char_length(pg_catalog.btrim(p_code)) <> 8 then
        return pg_catalog.jsonb_build_object('error','Введите код из 8 символов'); end if;
    select * into v_room from public.kanban_rooms
      where invite_code=pg_catalog.upper(pg_catalog.btrim(p_code)) for update;
    if not found then return pg_catalog.jsonb_build_object('error','Код приглашения неверен или устарел'); end if;
    insert into public.kanban_members(room_id,user_id) values(v_room.id,v_uid)
      on conflict do nothing;
    return pg_catalog.jsonb_build_object('id',v_room.id, 'name',v_room.name,
      'owner_id',v_room.owner_id,'invite_code',v_room.invite_code,
      'role',case when v_room.owner_id=v_uid then 'owner' else 'member' end,
      'active_count',0);
end;
$$;

create or replace function public.kanban_get_room(p_room_id uuid)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare v_uid uuid := auth.uid(); v_result jsonb;
begin
    if v_uid is null or not exists(select 1 from public.kanban_members
        where room_id=p_room_id and user_id=v_uid) then
        raise exception 'Нет доступа к этой комнате'; end if;
    select pg_catalog.jsonb_build_object('id',r.id,'name',r.name,
      'owner_id',r.owner_id,'invite_code',r.invite_code,
      'role',case when r.owner_id=v_uid then 'owner' else 'member' end,
      'active_count',(select count(*) from public.kanban_tasks t
       where t.room_id=r.id and t.status<>'done' and not t.hidden))
      into v_result from public.kanban_rooms r where r.id=p_room_id;
    if v_result is null then raise exception 'Комната не найдена'; end if;
    return v_result;
end;
$$;

create or replace function public.kanban_list_members(p_room_id uuid)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare v_uid uuid := auth.uid(); v_result jsonb;
begin
    if v_uid is null or not exists(select 1 from public.kanban_members
        where room_id=p_room_id and user_id=v_uid) then
        raise exception 'Нет доступа к участникам комнаты'; end if;
    select coalesce(pg_catalog.jsonb_agg(pg_catalog.jsonb_build_object(
      'user_id',m.user_id,
      'name',coalesce(p.display_name,pg_catalog.split_part(u.email,'@',1)),
      'email',u.email,
      'role',case when r.owner_id=m.user_id then 'owner' else 'member' end)
      order by m.joined_at), '[]'::jsonb)
    into v_result from public.kanban_members m
      join public.kanban_rooms r on r.id=m.room_id
      join auth.users u on u.id=m.user_id
      left join public.kanban_profiles p on p.user_id=m.user_id
    where m.room_id=p_room_id;
    return v_result;
end;
$$;

create or replace function public.kanban_list_tasks(p_room_id uuid)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare v_uid uuid := auth.uid(); v_result jsonb;
begin
    if v_uid is null or not exists(select 1 from public.kanban_members
        where room_id=p_room_id and user_id=v_uid) then
        raise exception 'Нет доступа к задачам комнаты'; end if;
    select coalesce(pg_catalog.jsonb_agg(pg_catalog.jsonb_build_object(
       'id',t.id,'room_id',t.room_id,'title',t.title,'description',t.description,
       'status',t.status,'creator_id',t.creator_id,'assignee_id',t.assignee_id,
       'hidden',t.hidden,'created_at',t.created_at,'due_at',t.due_at,
       'creator_name',coalesce(cp.display_name,'Участник'),
       'assignee_name',coalesce(ap.display_name,'Участник'))
       order by t.created_at desc), '[]'::jsonb)
    into v_result from public.kanban_tasks t
      left join public.kanban_profiles cp on cp.user_id=t.creator_id
      left join public.kanban_profiles ap on ap.user_id=t.assignee_id
    where t.room_id=p_room_id;
    return v_result;
end;
$$;

-- Все изменения статусов атомарны: строка задачи блокируется SELECT ... FOR UPDATE.
create or replace function public.kanban_task_action(
    p_room_id uuid, p_action text, p_task_id uuid default null,
    p_title text default null, p_description text default null,
    p_due_at timestamptz default null)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare
    v_uid uuid := auth.uid(); v_owner uuid; v_task public.kanban_tasks%rowtype;
    v_title text; v_description text;
begin
    if v_uid is null then raise exception 'Сначала войдите в аккаунт'; end if;
    select owner_id into v_owner from public.kanban_rooms where id=p_room_id for share;
    if v_owner is null or not exists(select 1 from public.kanban_members
        where room_id=p_room_id and user_id=v_uid) then
        raise exception 'Нет доступа к этой комнате'; end if;
    if p_action='create' then
        v_title := pg_catalog.btrim(p_title);
        v_description := coalesce(pg_catalog.btrim(p_description),'');
        if v_title is null or char_length(v_title) not between 1 and 160 then
            raise exception 'Заголовок должен содержать от 1 до 160 символов'; end if;
        if char_length(v_description)>4000 then raise exception 'Описание слишком длинное'; end if;
        insert into public.kanban_tasks(room_id,title,description,creator_id,due_at)
          values(p_room_id,v_title,v_description,v_uid,p_due_at) returning * into v_task;
        return pg_catalog.jsonb_build_object('id',v_task.id,'ok',true);
    end if;
    if p_task_id is null then raise exception 'Не выбрана задача'; end if;
    select * into v_task from public.kanban_tasks
      where id=p_task_id and room_id=p_room_id for update;
    if not found then raise exception 'Задача не найдена'; end if;
    if v_task.hidden and p_action not in ('restore','delete') then
        raise exception 'Сначала восстановите скрытую задачу'; end if;
    case p_action
    when 'edit' then
        if not (v_task.status='todo' or
             (v_task.status='doing' and v_task.assignee_id=v_uid)) then
            raise exception 'Редактировать эту задачу сейчас нельзя'; end if;
        v_title := pg_catalog.btrim(p_title);
        v_description := coalesce(pg_catalog.btrim(p_description),'');
        if v_title is null or char_length(v_title) not between 1 and 160 then
            raise exception 'Заголовок должен содержать от 1 до 160 символов'; end if;
        if char_length(v_description)>4000 then raise exception 'Описание слишком длинное'; end if;
        update public.kanban_tasks set title=v_title,description=v_description,due_at=p_due_at,updated_at=now()
          where id=p_task_id;
    when 'claim' then
        if v_task.status<>'todo' then raise exception 'Эту задачу уже взяли'; end if;
        update public.kanban_tasks set status='doing', assignee_id=v_uid,updated_at=now()
          where id=p_task_id;
    when 'finish' then
        if v_task.status<>'doing' or v_task.assignee_id is distinct from v_uid then
            raise exception 'Завершить может только исполнитель'; end if;
        update public.kanban_tasks set status='done',updated_at=now() where id=p_task_id;
    when 'release' then
        if v_task.status<>'doing' or v_task.assignee_id is distinct from v_uid then
            raise exception 'Освободить задачу может её исполнитель'; end if;
        update public.kanban_tasks set status='todo',assignee_id=null,updated_at=now()
          where id=p_task_id;
    when 'force_release' then
        if v_owner<>v_uid or v_task.status<>'doing' then
            raise exception 'Освободить чужую задачу может только владелец'; end if;
        update public.kanban_tasks set status='todo',assignee_id=null,updated_at=now()
          where id=p_task_id;
    when 'reopen' then
        if v_task.status<>'done' or v_task.assignee_id is distinct from v_uid then
            raise exception 'Возобновить может прежний исполнитель'; end if;
        update public.kanban_tasks set status='doing',updated_at=now() where id=p_task_id;
    when 'reset' then
        if v_owner<>v_uid or v_task.status<>'done' then
            raise exception 'Сбросить выполненную задачу может только владелец'; end if;
        update public.kanban_tasks set status='todo',assignee_id=null,updated_at=now()
          where id=p_task_id;
    when 'hide' then
        if v_task.status not in ('todo','done') then
            raise exception 'Нельзя скрывать задачу в работе'; end if;
        update public.kanban_tasks set hidden=true,updated_at=now() where id=p_task_id;
    when 'restore' then
        if not v_task.hidden then raise exception 'Задача уже открыта'; end if;
        update public.kanban_tasks set hidden=false,updated_at=now() where id=p_task_id;
    when 'delete' then
        if v_owner<>v_uid or not v_task.hidden then
            raise exception 'Только владелец может удалить скрытую задачу'; end if;
        if exists (select 1 from public.kanban_attachments where task_id=p_task_id) then
            raise exception 'Сначала удалите все вложения задачи';
        end if;
        delete from public.kanban_tasks where id=p_task_id;
    else
        raise exception 'Неизвестное действие с задачей';
    end case;
    return pg_catalog.jsonb_build_object('ok',true,'id',p_task_id);
end;
$$;

create or replace function public.kanban_room_action(
    p_room_id uuid, p_action text, p_value text default null, p_user_id uuid default null)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare
    v_uid uuid := auth.uid(); v_room public.kanban_rooms%rowtype;
    v_name text; v_code text; i integer;
begin
    if v_uid is null then raise exception 'Сначала войдите в аккаунт'; end if;
    select * into v_room from public.kanban_rooms where id=p_room_id for update;
    if not found or not exists(select 1 from public.kanban_members
       where room_id=p_room_id and user_id=v_uid) then
        raise exception 'Комната не найдена или доступ отозван'; end if;
    if p_action='leave' then
        if v_room.owner_id=v_uid then
            raise exception 'Владелец не может выйти, не удалив комнату'; end if;
        update public.kanban_tasks set status='todo',assignee_id=null,updated_at=now()
          where room_id=p_room_id and status='doing' and assignee_id=v_uid;
        delete from public.kanban_members where room_id=p_room_id and user_id=v_uid;
        return pg_catalog.jsonb_build_object('ok',true);
    end if;
    if v_room.owner_id<>v_uid then raise exception 'Это действие доступно только владельцу'; end if;
    case p_action
    when 'rename' then
        v_name := pg_catalog.btrim(p_value);
        if v_name is null or char_length(v_name) not between 1 and 100 then
            raise exception 'Название комнаты должно содержать 1–100 символов'; end if;
        update public.kanban_rooms set name=v_name where id=p_room_id;
    when 'rotate_code' then
        v_code := null;
        for i in 1..10 loop
            begin
                v_code := public.kanban_make_code();
                update public.kanban_rooms set invite_code=v_code where id=p_room_id;
                exit;
            exception when unique_violation then v_code:=null;
            end;
        end loop;
        if v_code is null then raise exception 'Не удалось обновить код'; end if;
    when 'remove_member' then
        if p_user_id is null or p_user_id=v_uid then
            raise exception 'Нельзя исключить владельца'; end if;
        if not exists(select 1 from public.kanban_members where room_id=p_room_id and user_id=p_user_id)
           then raise exception 'Участник уже вышел'; end if;
        update public.kanban_tasks set status='todo',assignee_id=null,updated_at=now()
          where room_id=p_room_id and status='doing' and assignee_id=p_user_id;
        delete from public.kanban_members where room_id=p_room_id and user_id=p_user_id;
    when 'delete_room' then
        -- Каскадно удалятся и участники, и задачи данной комнаты.
        if exists (select 1 from public.kanban_attachments where room_id=p_room_id) then
            raise exception 'Сначала удалите вложения всех задач комнаты';
        end if;
        delete from public.kanban_rooms where id=p_room_id;
    else
        raise exception 'Неизвестное действие с комнатой';
    end case;
    return pg_catalog.jsonb_build_object('ok',true,'invite_code',v_code);
end;
$$;

-- ВАЖНО: вызывающим аккаунтам разрешены ТОЛЬКО перечисленные RPC.
-- PUBLIC включает anon, поэтому сначала снимаем общую привилегию EXECUTE.
revoke execute on function public.kanban_make_code() from public, anon, authenticated;
revoke execute on function public.kanban_ensure_profile(text) from public, anon, authenticated;
revoke execute on function public.kanban_get_profile() from public, anon, authenticated;
revoke execute on function public.kanban_list_rooms() from public, anon, authenticated;
revoke execute on function public.kanban_create_room(text) from public, anon, authenticated;
revoke execute on function public.kanban_join_room(text) from public, anon, authenticated;
revoke execute on function public.kanban_get_room(uuid) from public, anon, authenticated;
revoke execute on function public.kanban_list_members(uuid) from public, anon, authenticated;
revoke execute on function public.kanban_list_tasks(uuid) from public, anon, authenticated;
revoke execute on function public.kanban_task_action(uuid,text,uuid,text,text,timestamptz) from public, anon, authenticated;
revoke execute on function public.kanban_room_action(uuid,text,text,uuid) from public, anon, authenticated;
-- Нельзя из приложения вызвать вспомогательную функцию генерации кода.
grant execute on function public.kanban_ensure_profile(text) to authenticated;
grant execute on function public.kanban_get_profile() to authenticated;
grant execute on function public.kanban_list_rooms() to authenticated;
grant execute on function public.kanban_create_room(text) to authenticated;
grant execute on function public.kanban_join_room(text) to authenticated;
grant execute on function public.kanban_get_room(uuid) to authenticated;
grant execute on function public.kanban_list_members(uuid) to authenticated;
grant execute on function public.kanban_list_tasks(uuid) to authenticated;
grant execute on function public.kanban_task_action(uuid,text,uuid,text,text,timestamptz) to authenticated;
grant execute on function public.kanban_room_action(uuid,text,text,uuid) to authenticated;

-- Выбранные таблицы не разрешены ни на чтение, ни на запись напрямую.
-- Проверка (ожидаются true для всех строк):
select tablename, rowsecurity as rls_enabled from pg_tables
where schemaname='public' and tablename like 'kanban_%' order by tablename;


-- ========== КАЛЕНДАРЬ И НАСТРОЙКИ РАБОЧЕГО ВРЕМЕНИ ==========
create or replace function public.kanban_get_profile()
returns jsonb language plpgsql security definer set search_path = '' as $$
declare v_uid uuid := auth.uid(); v_result jsonb;
begin
    if v_uid is null then raise exception 'Сначала войдите в аккаунт'; end if;
    select pg_catalog.jsonb_build_object(
        'id', u.id,
        'name', coalesce(p.display_name, pg_catalog.split_part(u.email,'@',1)),
        'email',u.email,
        'work_days', coalesce(pg_catalog.to_jsonb(p.work_days), '[1,2,3,4,5]'::jsonb),
        'work_start',coalesce(p.work_start,1020),
        'work_end',coalesce(p.work_end,1260),
        'reminders',coalesce(p.reminders,false))
    into v_result
    from auth.users u left join public.kanban_profiles p on p.user_id=u.id
    where u.id=v_uid;
    if v_result is null then raise exception 'Профиль не найден'; end if;
    return v_result;
end;
$$;

create or replace function public.kanban_ensure_profile(p_name text default null)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare v_uid uuid:=auth.uid(); v_name text; v_email text;
begin
    if v_uid is null then raise exception 'Сначала войдите в аккаунт'; end if;
    select u.email, coalesce(nullif(pg_catalog.btrim(u.raw_user_meta_data->>'display_name'),''),pg_catalog.split_part(u.email,'@',1))
    into v_email, v_name from auth.users u where u.id=v_uid;
    v_name := coalesce(nullif(pg_catalog.btrim(p_name),''),v_name);
    if v_name is null or char_length(v_name)>80 then raise exception 'Проверьте имя'; end if;
    insert into public.kanban_profiles(user_id,display_name) values(v_uid,v_name)
      on conflict(user_id) do update set display_name=case when p_name is not null then excluded.display_name
                                             else public.kanban_profiles.display_name end;
    return public.kanban_get_profile();
end;
$$;

create or replace function public.kanban_save_work_schedule(
    p_days integer[], p_start integer, p_end integer, p_reminders boolean)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare v_uid uuid:=auth.uid();
begin
    if v_uid is null then raise exception 'Сначала войдите в аккаунт'; end if;
    if p_days is null or pg_catalog.cardinality(p_days)>7
       or exists(select 1 from pg_catalog.unnest(p_days) as days(day) where day is null or day<1 or day>7)
       or (select count(*) from pg_catalog.unnest(p_days)) <>
          (select count(distinct day) from pg_catalog.unnest(p_days) as days(day)) then
        raise exception 'Некорректные дни недели';
    end if;
    if p_start is null or p_end is null or p_start<0 or p_end>1440 or p_start>=p_end then
        raise exception 'Укажите рабочие часы в пределах одного дня';
    end if;
    insert into public.kanban_profiles(user_id,display_name,work_days,work_start,work_end,reminders)
      values(v_uid, (select coalesce(nullif(pg_catalog.btrim(u.raw_user_meta_data->>'display_name'),''),
                                  pg_catalog.split_part(u.email,'@',1)) from auth.users u where u.id=v_uid),
             p_days,p_start,p_end,coalesce(p_reminders,false))
      on conflict(user_id) do update set
        work_days=excluded.work_days, work_start=excluded.work_start,
        work_end=excluded.work_end, reminders=excluded.reminders;
    return public.kanban_get_profile();
end;
$$;

-- ========== ВЛОЖЕНИЯ: приватный bucket и проверяющие серверные функции ==========
insert into storage.buckets(id,name,public)
values('kanban-attachments','kanban-attachments',false)
on conflict(id) do update set public=false;

-- Путь файла строго: room_uuid/task_uuid/random_uuid
-- Это не ссылка из интернета: файл доступен только при наличии права доступа к комнате.
create or replace function public.kanban_storage_allowed(p_path text, p_operation text, p_owner text default null)
returns boolean language plpgsql stable security definer set search_path = '' as $$
declare v_uid uuid:=auth.uid(); v_room uuid; v_task uuid; v_isowner boolean;
begin
    if v_uid is null then return false; end if;
    if pg_catalog.split_part(p_path,'/',1) !~ '^[0-9a-fA-F-]{36}$' or
       pg_catalog.split_part(p_path,'/',2) !~ '^[0-9a-fA-F-]{36}$' or
       pg_catalog.split_part(p_path,'/',3) !~ '^[0-9a-fA-F-]{36}$' or
       pg_catalog.split_part(p_path,'/',4) <> '' then return false; end if;
    v_room:=pg_catalog.split_part(p_path,'/',1)::uuid;
    v_task:=pg_catalog.split_part(p_path,'/',2)::uuid;
    if not exists(select 1 from public.kanban_members m
                  where m.room_id=v_room and m.user_id=v_uid) then return false; end if;
    if not exists(select 1 from public.kanban_tasks t
                  where t.id=v_task and t.room_id=v_room) then return false; end if;
    if p_operation='read' then return true; end if;
    if p_operation='upload' then
        return exists(select 1 from public.kanban_tasks t
                      where t.id=v_task and t.room_id=v_room and not t.hidden);
    end if;
    if p_operation='delete' then
        select (r.owner_id=v_uid) into v_isowner from public.kanban_rooms r where r.id=v_room;
        return coalesce(v_isowner,false) or p_owner=v_uid::text;
    end if;
    return false;
exception when invalid_text_representation then return false;
end;
$$;

-- Storage загружает, скачивает и удаляет файлы через собственный API.
-- Доступ от имени пользователя проверяется правилами storage.objects.
drop policy if exists kanban3_select_attachments on storage.objects;
drop policy if exists kanban3_upload_attachments on storage.objects;
drop policy if exists kanban3_delete_attachments on storage.objects;
create policy kanban3_select_attachments on storage.objects for select to authenticated
using(bucket_id='kanban-attachments' and public.kanban_storage_allowed(name,'read'));
create policy kanban3_upload_attachments on storage.objects for insert to authenticated
with check(bucket_id='kanban-attachments' and public.kanban_storage_allowed(name,'upload'));
create policy kanban3_delete_attachments on storage.objects for delete to authenticated
using(bucket_id='kanban-attachments' and public.kanban_storage_allowed(name,'delete',owner_id));

create or replace function public.kanban_list_attachments(p_room_id uuid, p_task_id uuid)
returns jsonb language plpgsql stable security definer set search_path = '' as $$
declare v_uid uuid:=auth.uid(); v_result jsonb;
begin
    if v_uid is null or not exists(select 1 from public.kanban_members
        where room_id=p_room_id and user_id=v_uid) then raise exception 'Нет доступа к комнате'; end if;
    if not exists(select 1 from public.kanban_tasks
        where id=p_task_id and room_id=p_room_id) then raise exception 'Задача не найдена'; end if;
    select coalesce(pg_catalog.jsonb_agg(pg_catalog.jsonb_build_object(
        'id',a.id,'task_id',a.task_id,'room_id',a.room_id,'file_name',a.file_name,
        'media_type',a.media_type,'byte_size',a.byte_size,'storage_path',a.storage_path,
        'uploader_id',a.uploader_id,'created_at',a.created_at)
        order by a.created_at desc),'[]'::jsonb)
    into v_result from public.kanban_attachments a where a.task_id=p_task_id and a.room_id=p_room_id;
    return v_result;
end;
$$;

create or replace function public.kanban_register_attachment(
    p_room_id uuid,p_task_id uuid,p_path text,p_filename text,p_media_type text,p_size bigint)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare v_uid uuid:=auth.uid(); v_obj uuid; v_result uuid;
begin
    if not public.kanban_storage_allowed(p_path,'upload') or
       pg_catalog.split_part(p_path,'/',1)<>p_room_id::text or
       pg_catalog.split_part(p_path,'/',2)<>p_task_id::text then
       raise exception 'Нет права прикреплять файл к задаче'; end if;
    if p_filename is null or pg_catalog.char_length(p_filename) not between 1 and 255 then
       raise exception 'Недопустимое название файла'; end if;
    if p_size is null or p_size<0 then raise exception 'Неверный размер файла'; end if;
    -- Нельзя зарегистрировать произвольную ссылку: файл должен быть реально загружен текущим пользователем.
    select o.id into v_obj from storage.objects o
      where o.bucket_id='kanban-attachments' and o.name=p_path and o.owner_id=v_uid::text;
    if v_obj is null then raise exception 'Файл не найден в приватном хранилище'; end if;
    insert into public.kanban_attachments(room_id,task_id,uploader_id,storage_path,file_name,media_type,byte_size)
      values(p_room_id,p_task_id,v_uid,p_path,p_filename,
             coalesce(nullif(p_media_type,''),'application/octet-stream'),p_size)
      returning id into v_result;
    return pg_catalog.jsonb_build_object('ok',true,'id',v_result);
end;
$$;

create or replace function public.kanban_forget_attachment(p_attachment_id uuid)
returns jsonb language plpgsql security definer set search_path = '' as $$
declare v_uid uuid:=auth.uid(); v_attach public.kanban_attachments%rowtype; v_owner uuid;
begin
    if v_uid is null then raise exception 'Сначала войдите в аккаунт'; end if;
    select * into v_attach from public.kanban_attachments where id=p_attachment_id for update;
    if not found then raise exception 'Вложение не найдено'; end if;
    if not exists(select 1 from public.kanban_members where room_id=v_attach.room_id and user_id=v_uid) then
        raise exception 'Нет доступа к комнате'; end if;
    select owner_id into v_owner from public.kanban_rooms where id=v_attach.room_id;
    if v_uid<>v_owner and v_uid<>v_attach.uploader_id then raise exception 'Нет права удалить файл'; end if;
    -- Сначала удаляется сам объект через Storage API, затем его строка в базе.
    if exists(select 1 from storage.objects where bucket_id='kanban-attachments'
          and name=v_attach.storage_path) then
       raise exception 'Сначала удалите файл из Storage';
    end if;
    delete from public.kanban_attachments where id=p_attachment_id;
    return pg_catalog.jsonb_build_object('ok',true);
end;
$$;

-- EXECUTE: вызов из Android разрешён только пользователю с JWT.
revoke execute on function public.kanban_storage_allowed(text,text,text) from public,anon,authenticated;
revoke execute on function public.kanban_save_work_schedule(integer[],integer,integer,boolean) from public,anon,authenticated;
revoke execute on function public.kanban_list_attachments(uuid,uuid) from public,anon,authenticated;
revoke execute on function public.kanban_register_attachment(uuid,uuid,text,text,text,bigint) from public,anon,authenticated;
revoke execute on function public.kanban_forget_attachment(uuid) from public,anon,authenticated;
grant execute on function public.kanban_storage_allowed(text,text,text) to authenticated;
grant execute on function public.kanban_save_work_schedule(integer[],integer,integer,boolean) to authenticated;
grant execute on function public.kanban_list_attachments(uuid,uuid) to authenticated;
grant execute on function public.kanban_register_attachment(uuid,uuid,text,text,text,bigint) to authenticated;
grant execute on function public.kanban_forget_attachment(uuid) to authenticated;

-- Проверка, что все таблицы включили RLS.
select tablename,rowsecurity from pg_tables where schemaname='public' and tablename like 'kanban_%';
