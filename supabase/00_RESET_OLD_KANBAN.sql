-- ОПАСНО: удалить только данные приложения Kanban 2.0/3.0 из текущего учебного проекта Supabase.
-- Запускать ОДИН РАЗ ДО 01_install.sql, только после проверки Project ID.
-- Файлы Storage предварительно удалите через Storage > kanban-attachments (если есть).
-- ДАННЫЕ ТАБЛИЦ БУДУТ ПОТЕРЯНЫ; AUTH.USERS НЕ УДАЛЯЕТСЯ.

-- Убираем политику из предыдущих попыток Kanban 3.0, если она была.
drop policy if exists kanban3_select_attachments on storage.objects;
drop policy if exists kanban3_upload_attachments on storage.objects;
drop policy if exists kanban3_delete_attachments on storage.objects;

-- Старые RPC из v2 имеют другое количество параметров. Удалим их явно.
drop function if exists public.kanban_task_action(uuid,text,uuid,text,text);
-- Обновлённая версия на случай повторного сброса.
drop function if exists public.kanban_task_action(uuid,text,uuid,text,text,timestamptz);

-- При drop table cascade зависимые объекты PostgreSQL также исчезают.
drop table if exists public.kanban_attachments cascade;
drop table if exists public.kanban_join_limits cascade;
drop table if exists public.kanban_tasks cascade;
drop table if exists public.kanban_members cascade;
drop table if exists public.kanban_rooms cascade;
drop table if exists public.kanban_profiles cascade;

-- Пользователи Auth (Authentication > Users) не удаляются: если нужно
-- зарегистрировать те же email заново, удалите старые аккаунты через интерфейс Supabase.
select 'Сброс таблиц Kanban завершён. Теперь запустите 01_install.sql' as result;
