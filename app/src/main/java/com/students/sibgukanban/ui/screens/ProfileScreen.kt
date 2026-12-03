@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.students.sibgukanban.ui.screens

import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.students.sibgukanban.model.UserProfile
import com.students.sibgukanban.ui.Ink
import com.students.sibgukanban.ui.components.ConfirmAction
import com.students.sibgukanban.ui.components.DangerButton
import com.students.sibgukanban.ui.components.FormInput
import com.students.sibgukanban.ui.components.Hint
import com.students.sibgukanban.ui.components.OutlineButton
import com.students.sibgukanban.ui.components.PageLayout
import com.students.sibgukanban.ui.components.PrimaryButton
import com.students.sibgukanban.ui.components.SurfaceCard

@Composable
internal fun ProfileScreen(
    profile: UserProfile,
    passwordChanges: Int,
    onBack: () -> Unit,
    onUpdateName: (String) -> Unit,
    onShowSchedule: () -> Unit,
    onChangePassword: (String) -> Unit,
    onLogout: () -> Unit,
){
    var name by remember(profile.id){mutableStateOf(profile.name)}
    var password by remember{mutableStateOf("")}
    LaunchedEffect(passwordChanges) { password = "" }
    var confirmLogout by remember{mutableStateOf(false)}
    PageLayout("Мой профиль",onBack={onBack()}) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            SurfaceCard {
                Text(profile.name,fontSize=21.sp,fontWeight=FontWeight.Bold,color=Ink)
                Hint(profile.email)
            }
            Spacer(Modifier.height(18.dp))
            FormInput(name,"Отображаемое имя",onValue={name=it})
            Spacer(Modifier.height(10.dp))
            PrimaryButton("Сохранить имя",modifier=Modifier.fillMaxWidth()) {
                onUpdateName(name)
            }
            Spacer(Modifier.height(16.dp))
            SurfaceCard {
                Text("Моё рабочее время",fontWeight=FontWeight.Bold,color=Ink)
                Hint("Мягкие предупреждения и локальные напоминания")
                Spacer(Modifier.height(8.dp))
                OutlineButton("Настроить расписание",Modifier.fillMaxWidth()) {
                    onShowSchedule()
                }
            }
            Spacer(Modifier.height(24.dp))
            Text("Изменить пароль",fontSize=19.sp,fontWeight=FontWeight.Bold,color=Ink)
            Hint("Для смены пароля из открытого аккаунта не нужно письмо.")
            Spacer(Modifier.height(10.dp))
            FormInput(password,"Новый пароль (минимум 6 символов)",isPassword=true,onValue={password=it})
            Spacer(Modifier.height(10.dp))
            OutlineButton("Обновить пароль",Modifier.fillMaxWidth()) {
                onChangePassword(password)
            }
            Spacer(Modifier.height(24.dp))
            DangerButton("Выйти из аккаунта") {confirmLogout=true}
        }
    }
    if(confirmLogout) ConfirmAction("Выйти из аккаунта?","Для входа потребуется пароль.",
        onDismiss={confirmLogout=false},onConfirm={confirmLogout=false;onLogout()})
}

@Preview(name = "Профиль", showBackground = true, widthDp = 390, heightDp = 800)
@Composable
private fun ProfileScreenPreview() {
    ScreenPreview {
        ProfileScreen(
            profile = PreviewData.profile, passwordChanges = 0, onBack = {},
            onUpdateName = {}, onShowSchedule = {}, onChangePassword = {}, onLogout = {},
        )
    }
}
