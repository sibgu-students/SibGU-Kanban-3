@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.students.sibgukanban.ui.screens

import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.students.sibgukanban.ui.Ink
import com.students.sibgukanban.ui.Mint
import com.students.sibgukanban.ui.Primary
import com.students.sibgukanban.ui.components.FormInput
import com.students.sibgukanban.ui.components.Hint
import com.students.sibgukanban.ui.components.PrimaryButton

@Composable
internal fun AuthScreen(
    register: Boolean,
    forgot: Boolean,
    busy: Boolean,
    hasSession: Boolean,
    onSubmit: (email: String, password: String, name: String, repeat: String) -> Unit,
    onRetrySession: () -> Unit,
    onForgotPassword: () -> Unit,
    onToggleMode: () -> Unit,
    restoringSession: Boolean = false,
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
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
        if (restoringSession) {
            Text("Восстанавливаем сохранённый вход…", fontSize = 19.sp, color = Ink)
            return@Column
        }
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
            enabled=!busy,modifier=Modifier.fillMaxWidth()) {
            onSubmit(email, password, name, repeat)
        }
        Spacer(Modifier.height(8.dp))
        if (!forgot && !register && hasSession) {
            TextButton(onClick={onRetrySession()}) { Text("Повторить сохранённый вход") }
        }
        if (!forgot && !register) TextButton(onClick={onForgotPassword()}) { Text("Забыли пароль?") }
        TextButton(onClick={
            onToggleMode()
        }) { Text(when { forgot -> "Назад ко входу"; register -> "Уже есть аккаунт? Войти";
            else -> "Нет аккаунта? Зарегистрироваться" }) }
        Spacer(Modifier.height(24.dp))
        Hint("Для работы нужен интернет и настроенный Supabase.")
    }
}

@Preview(name = "Вход", showBackground = true, widthDp = 390, heightDp = 800)
@Composable
private fun AuthScreenPreview() {
    ScreenPreview {
        AuthScreen(
            register = false, forgot = false, busy = false, hasSession = false,
            onSubmit = { _, _, _, _ -> }, onRetrySession = {},
            onForgotPassword = {}, onToggleMode = {},
        )
    }
}
