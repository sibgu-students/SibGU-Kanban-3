#!/usr/bin/env python3
"""Static, offline consistency checks; NOT an APK build or Supabase integration test."""
from pathlib import Path
import re
import sys
import xml.etree.ElementTree as ET

ROOT=Path(__file__).resolve().parents[1]
UI=ROOT/'app/src/main/java/com/students/sibgukanban/ui/App.kt'
EXTRA=ROOT/'app/src/main/java/com/students/sibgukanban/ui/ExtraScreens.kt'
STATE=ROOT/'app/src/main/java/com/students/sibgukanban/ui/AppState.kt'
API=ROOT/'app/src/main/java/com/students/sibgukanban/data/SupabaseApi.kt'
SQL=ROOT/'supabase/01_install.sql'
RESET=ROOT/'supabase/00_RESET_OLD_KANBAN.sql'
errors=[]
def check(condition,message):
    if not condition: errors.append(message)

for f in [UI,EXTRA,STATE,API,SQL,RESET,ROOT/'gradlew.bat',ROOT/'settings.gradle.kts',
          ROOT/'gradle/wrapper/gradle-wrapper.jar',ROOT/'README.md',
          ROOT/'docs/ИНСТРУКЦИЯ_С_НУЛЯ_ДЛЯ_НОВИЧКА.md']:
    check(f.exists() and f.stat().st_size>0, f'Missing/empty {f.relative_to(ROOT)}')

sql=SQL.read_text()
api=API.read_text()
ui=UI.read_text()
state=STATE.read_text()
extra=EXTRA.read_text()
reset=RESET.read_text()
check(sql.count('$$')%2==0,'Uneven PL/pgSQL $$ markers')
check('drop table if exists public.kanban_tasks' in reset,'Reset absent')
for fn in ['kanban_get_profile','kanban_save_work_schedule','kanban_list_rooms',
           'kanban_create_room','kanban_join_room','kanban_list_tasks',
           'kanban_task_action','kanban_room_action','kanban_list_attachments',
           'kanban_register_attachment','kanban_forget_attachment']:
    check('create or replace function public.'+fn+'(' in sql, 'Missing SQL RPC: '+fn)
    check('"'+fn+'"' in api, 'Missing Kotlin RPC call: '+fn)
check('targetUser=if(action=="remove")target else null' in ui,'memberId/targetUser repair missing')
check('"remove_member"' in ui and "when 'remove_member' then" in sql,'remove_member command mismatch')
check('p_due_at timestamptz default null' in sql and '.put("p_due_at"' in api,'deadline contract mismatch')
check('kanban_storage_allowed(name' in sql,'Missing Storage RLS')
check('bucket_id=\'kanban-attachments\'' in sql,'Private storage bucket policies missing')
check('uploadAttachment(' in state and 'downloadToCache' in api and 'deleteAttachment' in api,'Attachment operations missing')
check('state.page=Page.CALENDAR' in ui and 'DeadlineCalendarScreen' in extra,'calendar missing')
check('WorkClock.isAvailable' in ui and 'WorkScheduleScreen' in extra,'work time missing')
check('POST_NOTIFICATIONS' in (ROOT/'app/src/main/AndroidManifest.xml').read_text(),'notification permission missing')
check('sibgukanban3://reset-password' in api,'reset URL v3 mismatch')
check('applicationId = "com.students.sibgukanban3"' in (ROOT/'app/build.gradle.kts').read_text(),'v3 package mismatch')
check('sb_secret_' not in (ROOT/'local.properties.example').read_text(),'Do not put secret sample in example')
for f in (ROOT/'app/src/main/res').rglob('*.xml'):
    try:ET.parse(f)
    except ET.ParseError as exc: errors.append(f'Invalid XML {f.name}: {exc}')
try:ET.parse(ROOT/'app/src/main/AndroidManifest.xml')
except ET.ParseError as exc:errors.append('Invalid AndroidManifest.xml '+str(exc))

# lightweight Kotlin bracket lexer respecting strings and comments.
# Not a substitute for a Kotlin compiler.
def check_brackets(source,label):
    stack=[]; pairs={')':'(',']':'[','}':'{'}
    i=0; n=len(source)
    while i<n:
        ch=source[i]
        if source.startswith('//',i):
            i=source.find('\n',i)
            if i<0:break
            continue
        if source.startswith('/*',i):
            j=source.find('*/',i+2)
            if j<0:errors.append('Unclosed comment in '+label);return
            i=j+2;continue
        if source.startswith('"""',i):
            j=source.find('"""',i+3)
            if j<0:errors.append('Unclosed triple string '+label);return
            i=j+3;continue
        if ch in ('"',"'"):
            quote=ch;i+=1
            while i<n:
                if source[i]=='\\':i+=2;continue
                if source[i]==quote:i+=1;break
                i+=1
            continue
        if ch in '([{':stack.append(ch)
        elif ch in ')]}':
            if not stack or stack.pop()!=pairs[ch]:
                errors.append('Unmatched bracket in '+label);return
        i+=1
    if stack:errors.append('Unclosed brackets in '+label)
for f in (ROOT/'app/src/main/java').rglob('*.kt'):
    check_brackets(f.read_text(),f.name)

if errors:
    print('FAILED:',len(errors))
    for item in errors:print(' -',item)
    sys.exit(1)
print('PASS: files, XML, SQL contracts, v3 actions, and lightweight Kotlin bracket checks')
print('NOTE: Kotlin/Gradle compilation, PostgreSQL execution and two-device integration NOT tested.')
