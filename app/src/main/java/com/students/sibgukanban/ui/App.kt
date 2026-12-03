@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
package com.students.sibgukanban.ui

import android.content.Intent
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.ui.platform.LocalContext
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.Instant
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.students.sibgukanban.model.KanbanTask
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

@Composable
fun KanbanApp(state: AppState, incomingLink: Intent?) {
    BackHandler(enabled = state.page !in listOf(Page.AUTH, Page.HOME)) {
        state.page = when (state.page) {
            Page.BOARD, Page.PROFILE -> Page.HOME
            Page.CALENDAR -> Page.BOARD
            Page.WORK_SCHEDULE -> Page.PROFILE
            Page.DETAIL, Page.MEMBERS -> Page.BOARD
            Page.EDITOR -> if (state.createTask) Page.BOARD else Page.DETAIL
            Page.RESET_PASSWORD -> { state.api.signOut(); Page.AUTH }
            else -> state.page
        }
    }
    var started by remember { mutableStateOf(false) }
    LaunchedEffect(incomingLink) {
        val uri = incomingLink?.data
        if (uri?.scheme == "sibgukanban3" && uri.host == "reset-password") {
            val params = uri.fragment.orEmpty().split("&").mapNotNull {
                val parts = it.split("=", limit = 2)
                if (parts.size == 2) parts[0] to java.net.URLDecoder.decode(parts[1], "UTF-8") else null
            }.toMap()
            if (params["type"] == "recovery" && params["access_token"] != null && params["refresh_token"] != null) {
                state.api.useResetTokens(params.getValue("access_token"), params.getValue("refresh_token"))
                state.page = Page.RESET_PASSWORD
            } else state.notice = "Ссылка восстановления недействительна или истекла"
        } else if (!started) {
            state.initialize()
        }
        started = true
    }
    LaunchedEffect(state.page, state.room?.id) {
        if (state.page in listOf(Page.HOME,Page.BOARD,Page.DETAIL,Page.MEMBERS,Page.CALENDAR)) {
            while (isActive) {
                delay(8000)
                state.quietRefresh()
            }
        }
    }
    KanbanTheme {
        Column(Modifier.fillMaxSize().background(Background).statusBarsPadding().navigationBarsPadding()) {
            if (state.busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            if (state.offline && state.page != Page.AUTH) {
                Text("Нет связи с сервером: данные могут быть устаревшими",
                    Modifier.fillMaxWidth().background(Color(0xFFFFF1DE)).padding(10.dp),
                    color=Ink, fontSize=12.sp)
            }
            if (state.notice.isNotBlank()) {
                Row(Modifier.fillMaxWidth().background(Color(0xFFE9EFFD)).padding(start=16.dp, end=6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(state.notice, Modifier.weight(1f).padding(vertical=10.dp), color=Ink, fontSize=13.sp)
                    TextButton(onClick = { state.notice = "" }) { Text("Закрыть") }
                }
            }
            Box(Modifier.weight(1f)) {
                when (state.page) {
                    Page.AUTH -> AuthScreen(state)
                    Page.HOME -> HomeScreen(state)
                    Page.BOARD -> BoardScreen(state)
                    Page.DETAIL -> TaskDetailScreen(state)
                    Page.EDITOR -> TaskEditorScreen(state)
                    Page.MEMBERS -> MembersScreen(state)
                    Page.PROFILE -> ProfileScreen(state)
                    Page.RESET_PASSWORD -> ResetPasswordScreen(state)
                    Page.CALENDAR -> DeadlineCalendarScreen(state)
                    Page.WORK_SCHEDULE -> WorkScheduleScreen(state)
                }
            }
        }
    }
}

@Composable
private fun PageLayout(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null,
                       trailing: @Composable RowScope.() -> Unit = {}, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal=14.dp, vertical=12.dp),
            verticalAlignment=Alignment.CenterVertically) {
            if (onBack != null) TextButton(onClick = onBack, contentPadding=PaddingValues(horizontal=6.dp)) { Text("‹ Назад") }
            Column(Modifier.weight(1f).padding(start=if (onBack == null) 6.dp else 2.dp)) {
                Text(title, fontSize=21.sp, fontWeight=FontWeight.Bold, color=Ink)
                if (subtitle != null) Text(subtitle, fontSize=12.sp, color=Muted, maxLines=2)
            }
            trailing()
        }
        HorizontalDivider(color=Color(0xFFE9EDF5))
        Column(Modifier.fillMaxSize().padding(16.dp), content=content)
    }
}

@Composable
private fun PrimaryButton(label: String, enabled: Boolean=true, modifier: Modifier=Modifier,
                          onClick: () -> Unit) {
    Button(onClick=onClick, enabled=enabled, modifier=modifier.heightIn(min=50.dp),
        shape=RoundedCornerShape(14.dp)) { Text(label, fontWeight=FontWeight.SemiBold) }
}

@Composable
private fun OutlineButton(label: String, modifier: Modifier=Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick=onClick, modifier=modifier.heightIn(min=48.dp),
        shape=RoundedCornerShape(14.dp)) { Text(label) }
}

@Composable
private fun FormInput(value: String, label: String, modifier: Modifier=Modifier,
                      minLines: Int=1, isPassword: Boolean=false, onValue: (String) -> Unit) {
    OutlinedTextField(
        value=value,onValueChange=onValue,label={Text(label)},
        modifier=modifier.fillMaxWidth(), singleLine=minLines == 1,
        minLines=minLines,
        visualTransformation=if(isPassword) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
        keyboardOptions=KeyboardOptions(keyboardType=if(isPassword) KeyboardType.Password else KeyboardType.Text),
        shape=RoundedCornerShape(14.dp)
    )
}

@Composable
private fun SurfaceCard(modifier: Modifier=Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier=modifier, shape=RoundedCornerShape(18.dp),
        colors=CardDefaults.cardColors(containerColor=Color.White),
        elevation=CardDefaults.cardElevation(defaultElevation=2.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), content=content)
    }
}

@Composable
private fun Hint(text: String) { Text(text, fontSize=13.sp, color=Muted) }

@Composable
private fun EmptyContent(headline: String, helper: String) {
    Column(Modifier.fillMaxWidth().padding(vertical=28.dp), horizontalAlignment=Alignment.CenterHorizontally) {
        Text("◌", fontSize=38.sp,color=Mint)
        Text(headline, fontSize=17.sp,fontWeight=FontWeight.SemiBold, color=Ink)
        Spacer(Modifier.height(5.dp))
        Text(helper, fontSize=13.sp, color=Muted)
    }
}

@Composable
private fun AuthScreen(state: AppState) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    val register = state.registerMode
    val forgot = state.forgotMode
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement=Arrangement.Center) {
        Spacer(Modifier.height(18.dp))
        Box(Modifier.size(54.dp).clip(RoundedCornerShape(17.dp))
            .background(Brush.linearGradient(listOf(Primary, Mint))), contentAlignment=Alignment.Center) {
            Text("▦",fontSize=29.sp,color=Color.White)
        }
        Spacer(Modifier.height(24.dp))
        Text("КОМНАТЫ.", fontSize=32.sp,fontWeight=FontWeight.ExtraBold,color=Ink)
        Text("Вместе — проще.", fontSize=18.sp, color=Primary, fontWeight=FontWeight.SemiBold)
        Spacer(Modifier.height(28.dp))
        Text(when {
            forgot -> "Восстановить доступ"
            register -> "Создать аккаунт"
            else -> "Добро пожаловать"
        }, fontSize=23.sp,fontWeight=FontWeight.Bold,color=Ink)
        Spacer(Modifier.height(8.dp))
        Hint("Студенческая доска задач для работы в команде")
        Spacer(Modifier.height(18.dp))
        if (register && !forgot) {
            FormInput(name,"Имя пользователя",onValue={name=it})
            Spacer(Modifier.height(10.dp))
        }
        FormInput(email,"Электронная почта",onValue={email=it})
        if (!forgot) {
            Spacer(Modifier.height(10.dp))
            FormInput(password,"Пароль (минимум 6 символов)",isPassword=true,onValue={password=it})
            if (register) {
                Spacer(Modifier.height(10.dp))
                FormInput(repeat,"Повторить пароль",isPassword=true,onValue={repeat=it})
            }
        }
        Spacer(Modifier.height(18.dp))
        PrimaryButton(when { forgot -> "Отправить письмо"; register -> "Зарегистрироваться"; else -> "Войти" },
            enabled=!state.busy,modifier=Modifier.fillMaxWidth()) {
            when {
                !email.contains("@") || email.isBlank() -> state.notice="Введите корректную почту"
                forgot -> scope.launch {
                    state.perform { state.api.sendPasswordReset(email); state.notice =
                        "Если почта разрешена в Supabase SMTP, письмо отправлено. Проверьте входящие." }
                }
                register && name.isBlank() -> state.notice="Введите имя"
                password.length < 6 -> state.notice="Пароль должен содержать не менее 6 символов"
                register && repeat != password -> state.notice="Пароли не совпадают"
                else -> scope.launch {
                    state.perform {
                        if (register) {
                            val signedIn = state.api.signup(name,email,password)
                            if (signedIn) state.afterLogin(name) else {
                                state.registerMode=false
                                state.notice="Подтвердите почту по ссылке из письма, затем войдите"
                            }
                        } else {
                            state.api.login(email,password)
                            state.afterLogin()
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (!forgot && !register && state.api.hasSession) {
            TextButton(onClick={scope.launch {state.initialize()}}) { Text("Повторить сохранённый вход") }
        }
        if (!forgot && !register) TextButton(onClick={state.forgotMode=true}) { Text("Забыли пароль?") }
        TextButton(onClick={
            if (forgot) state.forgotMode=false else state.registerMode=!state.registerMode
        }) { Text(when { forgot -> "Назад ко входу"; register -> "Уже есть аккаунт? Войти";
            else -> "Нет аккаунта? Зарегистрироваться" }) }
        Spacer(Modifier.height(24.dp))
        Hint("Для работы нужен интернет и настроенный Supabase.")
    }
}

@Composable
private fun HomeScreen(state: AppState) {
    val scope = rememberCoroutineScope()
    var dialog by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    PageLayout("Мои комнаты", "Привет, ${state.profile?.name ?: "студент"}!",
        trailing={ TextButton(onClick={state.page=Page.PROFILE}) {Text("Профиль")} }) {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
                .background(Brush.horizontalGradient(listOf(Primary, Color(0xFF8F9FF4)))).padding(22.dp)) {
                Column {
                    Text("Всё под рукой.\nВсё по делу.", fontSize=23.sp,lineHeight=28.sp,
                        color=Color.White,fontWeight=FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("Создайте команду или присоединитесь по коду", color=Color.White)
                }
            }
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                PrimaryButton("+ Создать",modifier=Modifier.weight(1f)) { value=""; dialog="create" }
                OutlineButton("По коду",modifier=Modifier.weight(1f)) { value=""; dialog="join" }
            }
            Spacer(Modifier.height(20.dp))
            Text("Ваши комнаты · ${state.rooms.size}",fontSize=19.sp,fontWeight=FontWeight.Bold,color=Ink)
            Spacer(Modifier.height(10.dp))
            if (state.rooms.isEmpty()) EmptyContent("Пока нет комнат","Создайте первую учебную команду")
            LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp)) {
                items(state.rooms,key={it.id}) { room ->
                    SurfaceCard(Modifier.fillMaxWidth().clickable {
                        scope.launch { state.perform { state.selectRoom(room.id) } }
                    }) {
                        Row(verticalAlignment=Alignment.CenterVertically) {
                            Box(Modifier.size(42.dp).clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFE9F0FF)),contentAlignment=Alignment.Center) {
                                Text("▣",fontSize=22.sp,color=Primary)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(room.name,fontWeight=FontWeight.Bold,color=Ink,maxLines=2)
                                Hint(if (room.isOwner) "Владелец" else "Участник")
                                Hint("Активных задач: ${room.activeCount}")
                            }
                            Text("›",fontSize=28.sp,color=Primary)
                        }
                    }
                }
            }
        }
    }
    if (dialog.isNotBlank()) FormDialog(
        title=if(dialog=="create") "Новая комната" else "Присоединиться по коду",
        label=if(dialog=="create") "Название комнаты" else "8-символьный код",
        value=value,onValue={value=it},
        onDismiss={dialog=""},confirmText="Продолжить",
        onConfirm={
            val mode=dialog
            dialog=""
            scope.launch { state.perform { if(mode=="create") state.createRoom(value) else state.joinRoom(value) } }
        })
}

@Composable
private fun BoardScreen(state: AppState) {
    val scope=rememberCoroutineScope()
    val room=state.room ?: return
    val mine=state.profile?.id.orEmpty()
    val count = { s: String -> state.tasks.count { !it.hidden && it.status==s } }
    PageLayout(room.name,"Комната • ${if (room.isOwner) "Владелец" else "Участник"}",
        onBack={state.page=Page.HOME},
        trailing={TextButton(onClick={scope.launch {state.perform {state.refreshMembers();state.page=Page.MEMBERS}}}){Text("Команда")}}) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            CountCard("К выполнению",count("todo"),Color(0xFFE8EEFA),Modifier.weight(1f))
            CountCard("В работе",count("doing"),Color(0xFFFFF0DE),Modifier.weight(1f))
            CountCard("Выполнена",count("done"),Color(0xFFDDF6EE),Modifier.weight(1f))
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            PrimaryButton("+ Новая задача", modifier=Modifier.weight(1f)) { state.openEditor() }
            OutlineButton("Календарь", modifier=Modifier.weight(1f)) { state.page=Page.CALENDAR }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(7.dp)) {
            listOf("all" to "Все", "todo" to "К выполнению", "doing" to "В работе", "done" to "Выполнена").forEach { (key,label) ->
                FilterChip(selected=state.statusFilter==key,onClick={state.statusFilter=key},label={Text(label)})
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment=Alignment.CenterVertically) {
            Checkbox(checked=state.onlyMine,onCheckedChange={state.onlyMine=it})
            Text("Только мои",fontSize=13.sp)
            Spacer(Modifier.width(10.dp))
            Checkbox(checked=state.personalHideDone,onCheckedChange={state.personalHideDone=it})
            Text("Скрыть выполненные",fontSize=13.sp)
        }
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.SpaceBetween) {
            Text(if (state.hiddenList) "Скрытые задачи" else "Задачи",fontSize=19.sp,
                fontWeight=FontWeight.Bold,color=Ink)
            TextButton(onClick={state.hiddenList=!state.hiddenList}){
                Text(if(state.hiddenList) "← На доску" else "Скрытые (${state.tasks.count{it.hidden}})")
            }
        }
        val visible = state.tasks.filter { task ->
            task.hidden==state.hiddenList &&
            (state.hiddenList || (state.statusFilter=="all" || task.status==state.statusFilter)) &&
            (!state.onlyMine || task.assigneeId==mine) &&
            (!state.personalHideDone || task.status!="done")
        }
        if (visible.isEmpty()) {
            EmptyContent("Нет подходящих задач", "Попробуйте убрать фильтры или добавьте новую задачу")
            TextButton(onClick={state.statusFilter="all";state.onlyMine=false;state.personalHideDone=false}){
                Text("Сбросить фильтры")
            }
        }
        LazyColumn(verticalArrangement=Arrangement.spacedBy(10.dp),contentPadding=PaddingValues(bottom=30.dp)) {
            items(visible,key={it.id}) { task ->
                TaskCard(task) {
                    scope.launch { state.perform { state.openTask(task) } }
                }
            }
        }
    }
}

@Composable
private fun CountCard(text:String,count:Int,color:Color,modifier:Modifier=Modifier){
    Column(modifier.clip(RoundedCornerShape(13.dp)).background(color).padding(10.dp)) {
        Text("$count",fontSize=24.sp,fontWeight=FontWeight.Bold,color=Ink)
        Text(text,fontSize=11.sp,color=Ink,maxLines=2,lineHeight=14.sp)
    }
}

private fun statusText(status:String):String= when(status){
    "todo"->"К выполнению";"doing"->"В работе";"done"->"Выполнена";else->status
}
private fun statusColor(status:String):Color=when(status){
    "todo"->Primary;"doing"->Color(0xFFAE743B);else->Mint
}
private fun displayDate(iso:String):String=try {
    OffsetDateTime.parse(iso).atZoneSameInstant(java.time.ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm"))
} catch (_:Exception){iso.take(16).replace("T"," ")}

@Composable
private fun TaskCard(task: KanbanTask,onClick:()->Unit){
    SurfaceCard(Modifier.fillMaxWidth().clickable(onClick=onClick)) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text("●",color=statusColor(task.status),fontSize=15.sp)
            Spacer(Modifier.width(6.dp))
            Text(statusText(task.status),color=statusColor(task.status),fontSize=12.sp,
                fontWeight=FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            if(task.hidden) Text("Скрыта",color=Danger,fontSize=12.sp)
        }
        Spacer(Modifier.height(8.dp))
        Text(task.title,fontSize=17.sp,fontWeight=FontWeight.Bold,color=Ink,maxLines=2)
        if(task.description.isNotBlank()) {
            Spacer(Modifier.height(5.dp))
            Text(task.description,color=Muted,fontSize=13.sp,maxLines=2,overflow=TextOverflow.Ellipsis)
        }
        Spacer(Modifier.height(10.dp))
        Hint("Исполнитель: ${if(task.assigneeId==null) "Не назначен" else task.assigneeName}")
        if(task.dueAt!=null) {
            Spacer(Modifier.height(5.dp))
            Text("Срок: ${displayDate(task.dueAt)}",fontSize=12.sp,
                color=if (isOverdue(task)) Danger else Primary)
        }
    }
}

@Composable
private fun TaskDetailScreen(state: AppState){
    val scope=rememberCoroutineScope()
    val task=state.selectedTask ?: return
    val owner=state.room?.isOwner==true
    val mine=state.profile?.id == task.assigneeId
    var confirmation by remember {mutableStateOf("")}
    PageLayout("Подробности задачи",onBack={state.page=Page.BOARD}) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            SurfaceCard {
                Text(task.title,fontSize=23.sp,fontWeight=FontWeight.Bold,color=Ink)
                Spacer(Modifier.height(10.dp))
                Text(statusText(task.status),color=statusColor(task.status),fontWeight=FontWeight.SemiBold)
                Spacer(Modifier.height(16.dp))
                Text(if(task.description.isBlank())"Описание отсутствует" else task.description,color=Ink)
                Spacer(Modifier.height(16.dp))
                Hint("Исполнитель: ${if(task.assigneeId==null) "Не назначен" else task.assigneeName}")
                Hint("Автор: ${task.creatorName}")
                Hint("Создана: ${displayDate(task.createdAt)}")
                if(task.dueAt!=null) {
                    Spacer(Modifier.height(8.dp))
                    Text("Дедлайн: ${displayDate(task.dueAt)}", color=if(isOverdue(task)) Danger else Primary)
                    OutlineButton("Добавить в календарь телефона",Modifier.fillMaxWidth()) {
                        addTaskToCalendar(state.api.context,task) {state.notice=it}
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            AttachmentsPanel(state)
            Spacer(Modifier.height(18.dp))
            if (task.hidden) {
                PrimaryButton("Восстановить",modifier=Modifier.fillMaxWidth()) {
                    scope.launch{state.perform{state.taskAction("restore")}}
                }
                if(owner) DangerButton("Удалить навсегда") {confirmation="delete"}
            } else when(task.status) {
                "todo" -> {
                    PrimaryButton("Взять в работу",modifier=Modifier.fillMaxWidth()) {
                        if(WorkClock.isAvailable(state.profile)) {
                            scope.launch{state.perform{state.taskAction("claim")}}
                        } else confirmation="claim_outside"
                    }
                    OutlineButton("Редактировать",Modifier.fillMaxWidth()) {state.openEditor(task)}
                    OutlineButton("Скрыть для всех",Modifier.fillMaxWidth()) {confirmation="hide"}
                }
                "doing" -> {
                    if(mine) {
                        PrimaryButton("Завершить задачу",modifier=Modifier.fillMaxWidth()) {
                            scope.launch{state.perform{state.taskAction("finish")}}
                        }
                        OutlineButton("Редактировать",Modifier.fillMaxWidth()) {state.openEditor(task)}
                        OutlineButton("Освободить задачу",Modifier.fillMaxWidth()) {confirmation="release"}
                    } else {
                        Hint("Это чужая задача в работе: редактирование недоступно.")
                        if(owner) OutlineButton("Снять исполнителя",Modifier.fillMaxWidth()) {confirmation="force_release"}
                    }
                }
                "done" -> {
                    Hint("Выполненную задачу нельзя редактировать напрямую.")
                    if(mine) PrimaryButton("Вернуть в работу",modifier=Modifier.fillMaxWidth()) {
                        scope.launch{state.perform{state.taskAction("reopen")}}
                    }
                    if(owner) OutlineButton("Вернуть к выполнению",Modifier.fillMaxWidth()){confirmation="reset"}
                    OutlineButton("Скрыть для всех",Modifier.fillMaxWidth()) {confirmation="hide"}
                }
            }
        }
    }
    if(confirmation.isNotBlank()) ConfirmAction(
        title=when(confirmation){
            "delete"->"Удалить задачу навсегда?";"hide"->"Скрыть задачу у всех?"
            "claim_outside"->"Вы сейчас вне рабочего времени"
            "reset"->"Сбросить выполненную задачу?";else->"Подтвердить действие?"
        }, description=if(confirmation=="claim_outside")
            "Ваш рабочий период по расписанию ещё не начался или уже закончился. Всё равно взять задачу?"
            else "«${task.title}». Изменение применяется для всей комнаты.",
        dangerous=confirmation=="delete",
        onDismiss={confirmation=""},onConfirm={
            val action=if(confirmation=="claim_outside") "claim" else confirmation
            confirmation=""
            scope.launch{state.perform{state.taskAction(action)}}
        })
}

@Composable
private fun TaskEditorScreen(state:AppState){
    val scope=rememberCoroutineScope()
    val task=if(state.createTask) null else state.selectedTask
    var title by remember(task?.id,state.createTask){mutableStateOf(task?.title.orEmpty())}
    var description by remember(task?.id,state.createTask){mutableStateOf(task?.description.orEmpty())}
    var dueAt by remember(task?.id,state.createTask){mutableStateOf(task?.dueAt)}
    val context=LocalContext.current
    PageLayout(if(state.createTask)"Новая задача" else "Редактирование",
        onBack={state.page=if(state.createTask) Page.BOARD else Page.DETAIL}) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Hint("Название — обязательное поле. Новая задача создаётся в статусе «К выполнению».")
            Spacer(Modifier.height(12.dp))
            FormInput(title,"Название задачи",onValue={title=it})
            Spacer(Modifier.height(12.dp))
            FormInput(description,"Описание (необязательно)",minLines=5,onValue={description=it})
            Spacer(Modifier.height(12.dp))
            Text("Дедлайн (необязательно)",fontWeight=FontWeight.SemiBold,color=Ink)
            Hint(if(dueAt==null) "Срок не установлен" else displayDate(dueAt!!))
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                OutlineButton("Выбрать дату и время",Modifier.weight(1f)) {
                    chooseDeadline(context,dueAt) {dueAt=it}
                }
                if(dueAt!=null) OutlineButton("Убрать",Modifier.weight(1f)) {dueAt=null}
            }
            Spacer(Modifier.height(18.dp))
            PrimaryButton("Сохранить",enabled=!state.busy,modifier=Modifier.fillMaxWidth()) {
                when{
                    title.trim().isEmpty()->state.notice="Введите название задачи"
                    title.length>160->state.notice="Название слишком длинное"
                    description.length>4000->state.notice="Описание не может быть больше 4000 символов"
                    else->scope.launch{state.perform{state.saveTask(title,description,dueAt)}}
                }
            }
            Spacer(Modifier.height(8.dp))
            OutlineButton("Отмена",Modifier.fillMaxWidth()) {
                state.page=if(state.createTask) Page.BOARD else Page.DETAIL
            }
        }
    }
}

@Composable
private fun MembersScreen(state:AppState){
    val scope=rememberCoroutineScope()
    val room=state.room ?: return
    val clipboard=LocalClipboardManager.current
    var dialog by remember{mutableStateOf("")}
    var text by remember{mutableStateOf("")}
    var target by remember{mutableStateOf("")}
    PageLayout("Команда и настройки",room.name,onBack={state.page=Page.BOARD}) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            SurfaceCard {
                Hint("Код приглашения")
                Spacer(Modifier.height(5.dp))
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(room.inviteCode,Modifier.weight(1f),fontSize=24.sp,
                        fontWeight=FontWeight.Bold,letterSpacing=2.sp,color=Primary)
                    TextButton(onClick={
                        clipboard.setText(AnnotatedString(room.inviteCode))
                        state.notice="Код скопирован"
                    }){Text("Копировать")}
                }
                Hint("Передайте этот код одногруппнику, чтобы он вошёл в комнату.")
            }
            Spacer(Modifier.height(16.dp))
            Text("Участники · ${state.members.size}",fontSize=19.sp,fontWeight=FontWeight.Bold,color=Ink)
            Spacer(Modifier.height(8.dp))
            state.members.forEach { member ->
                SurfaceCard(Modifier.padding(bottom=9.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically){
                        Column(Modifier.weight(1f)) {
                            Text(member.name,fontWeight=FontWeight.SemiBold,color=Ink)
                            Hint(member.email)
                            Hint(if(member.isOwner)"Владелец" else "Участник")
                        }
                        if(room.isOwner && !member.isOwner) {
                            TextButton(onClick={target=member.userId;dialog="remove"}){
                                Text("Исключить",color=Danger)
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            if(room.isOwner) {
                Text("Управление комнатой",fontSize=19.sp,fontWeight=FontWeight.Bold,color=Ink)
                Spacer(Modifier.height(10.dp))
                OutlineButton("Изменить название",Modifier.fillMaxWidth()){text=room.name;dialog="rename"}
                OutlineButton("Обновить код приглашения",Modifier.fillMaxWidth()){dialog="rotate_code"}
                DangerButton("Удалить всю комнату") {dialog="delete_room"}
            } else {
                DangerButton("Покинуть комнату") {dialog="leave"}
            }
        }
    }
    when(dialog){
        "rename" -> FormDialog("Новое название","Название комнаты",text,
            onValue={text=it},onDismiss={dialog=""},onConfirm={
                dialog="";scope.launch{state.perform{state.changeRoom("rename",text)}}
            })
        "rotate_code","remove","leave","delete_room" -> ConfirmAction(
            title=when(dialog){
                "rotate_code"->"Обновить код приглашения?"
                "remove"->"Исключить участника?"
                "leave"->"Покинуть комнату?"
                else->"Удалить комнату навсегда?"
            },
            description=when(dialog){
                "rotate_code"->"Старый код перестанет работать. Все участники останутся."
                "remove"->"Активные задачи участника снова станут свободными."
                "leave"->"Ваши активные задачи освободятся."
                else->"«${room.name}» и ВСЕ задачи будут удалены у всех участников без восстановления."
            }, dangerous=dialog!="rotate_code",onDismiss={dialog=""},onConfirm={
                val action=dialog
                dialog=""
                scope.launch{state.perform{
                    state.changeRoom(if(action=="remove")"remove_member" else action,
                        targetUser=if(action=="remove")target else null)
                }}
            })
    }
}

@Composable
private fun ProfileScreen(state:AppState){
    val scope=rememberCoroutineScope()
    val profile=state.profile ?: return
    var name by remember(profile.id){mutableStateOf(profile.name)}
    var password by remember{mutableStateOf("")}
    var confirmLogout by remember{mutableStateOf(false)}
    PageLayout("Мой профиль",onBack={state.page=Page.HOME}) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            SurfaceCard {
                Text(profile.name,fontSize=21.sp,fontWeight=FontWeight.Bold,color=Ink)
                Hint(profile.email)
            }
            Spacer(Modifier.height(18.dp))
            FormInput(name,"Отображаемое имя",onValue={name=it})
            Spacer(Modifier.height(10.dp))
            PrimaryButton("Сохранить имя",modifier=Modifier.fillMaxWidth()) {
                if(name.isBlank()) state.notice="Введите имя"
                else scope.launch{state.perform{state.updateName(name)}}
            }
            Spacer(Modifier.height(16.dp))
            SurfaceCard {
                Text("Моё рабочее время",fontWeight=FontWeight.Bold,color=Ink)
                Hint("Мягкие предупреждения и локальные напоминания")
                Spacer(Modifier.height(8.dp))
                OutlineButton("Настроить расписание",Modifier.fillMaxWidth()) {
                    state.page=Page.WORK_SCHEDULE
                }
            }
            Spacer(Modifier.height(24.dp))
            Text("Изменить пароль",fontSize=19.sp,fontWeight=FontWeight.Bold,color=Ink)
            Hint("Для смены пароля из открытого аккаунта не нужно письмо.")
            Spacer(Modifier.height(10.dp))
            FormInput(password,"Новый пароль (минимум 6 символов)",isPassword=true,onValue={password=it})
            Spacer(Modifier.height(10.dp))
            OutlineButton("Обновить пароль",Modifier.fillMaxWidth()) {
                if(password.length<6) state.notice="Новый пароль слишком короткий"
                else scope.launch{state.perform{state.api.changePassword(password);password="";state.notice="Пароль изменён"}}
            }
            Spacer(Modifier.height(24.dp))
            DangerButton("Выйти из аккаунта") {confirmLogout=true}
        }
    }
    if(confirmLogout) ConfirmAction("Выйти из аккаунта?","Для входа потребуется пароль.",
        onDismiss={confirmLogout=false},onConfirm={confirmLogout=false;state.logout()})
}

@Composable
private fun ResetPasswordScreen(state:AppState){
    val scope=rememberCoroutineScope()
    var password by remember{mutableStateOf("")}
    var repeat by remember{mutableStateOf("")}
    PageLayout("Новый пароль", "Вы открыли ссылку восстановления из письма") {
        FormInput(password,"Новый пароль",isPassword=true,onValue={password=it})
        Spacer(Modifier.height(10.dp))
        FormInput(repeat,"Повторите новый пароль",isPassword=true,onValue={repeat=it})
        Spacer(Modifier.height(16.dp))
        PrimaryButton("Сохранить пароль",modifier=Modifier.fillMaxWidth()) {
            when {
                password.length<6 -> state.notice="Пароль слишком короткий"
                password!=repeat -> state.notice="Пароли не совпадают"
                else -> scope.launch { state.perform {
                    state.api.changePassword(password)
                    state.logout()
                    state.notice="Пароль обновлён. Теперь войдите снова."
                }}
            }
        }
    }
}

@Composable
private fun DangerButton(label:String,onClick:()->Unit){
    OutlinedButton(onClick=onClick,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),
        colors=ButtonDefaults.outlinedButtonColors(contentColor=Danger),
        shape=RoundedCornerShape(14.dp)) {Text(label)}
}

@Composable
private fun ConfirmAction(title:String,description:String,dangerous:Boolean=false,
                          onDismiss:()->Unit,onConfirm:()->Unit){
    AlertDialog(onDismissRequest=onDismiss,title={Text(title)},text={Text(description)},
        confirmButton={TextButton(onClick=onConfirm){Text("Подтвердить",color=if(dangerous) Danger else Primary)}},
        dismissButton={TextButton(onClick=onDismiss){Text("Отмена")}})
}

@Composable
private fun FormDialog(title:String,label:String,value:String,onValue:(String)->Unit,
                       onDismiss:()->Unit,confirmText:String="Сохранить",onConfirm:()->Unit){
    AlertDialog(onDismissRequest=onDismiss,title={Text(title)},
        text={FormInput(value,label,onValue=onValue)},
        confirmButton={TextButton(onClick=onConfirm){Text(confirmText)}},
        dismissButton={TextButton(onClick=onDismiss){Text("Отмена")}})
}
