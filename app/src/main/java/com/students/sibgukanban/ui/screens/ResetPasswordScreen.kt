@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.students.sibgukanban.ui.screens

import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.students.sibgukanban.ui.components.FormInput
import com.students.sibgukanban.ui.components.PageLayout
import com.students.sibgukanban.ui.components.PrimaryButton

@Composable
internal fun ResetPasswordScreen(
    onChangePassword: (String, String) -> Unit,
){
    var password by remember{mutableStateOf("")}
    var repeat by remember{mutableStateOf("")}
    PageLayout("Новый пароль", "Вы открыли ссылку восстановления из письма") {
        FormInput(password,"Новый пароль",isPassword=true,onValue={password=it})
        Spacer(Modifier.height(10.dp))
        FormInput(repeat,"Повторите новый пароль",isPassword=true,onValue={repeat=it})
        Spacer(Modifier.height(16.dp))
        PrimaryButton("Сохранить пароль",modifier=Modifier.fillMaxWidth()) {
            onChangePassword(password, repeat)
        }
    }
}

@Preview(name = "Новый пароль", showBackground = true, widthDp = 390, heightDp = 800)
@Composable
private fun ResetPasswordScreenPreview() {
    ScreenPreview {
        ResetPasswordScreen(onChangePassword = { _, _ -> })
    }
}
