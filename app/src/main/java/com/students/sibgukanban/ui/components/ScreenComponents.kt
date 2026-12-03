@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.students.sibgukanban.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.students.sibgukanban.ui.Danger
import com.students.sibgukanban.ui.Ink
import com.students.sibgukanban.ui.Mint
import com.students.sibgukanban.ui.Muted
import com.students.sibgukanban.ui.Primary

@Composable
internal fun PageLayout(title: String, subtitle: String? = null, onBack: (() -> Unit)? = null,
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
internal fun PrimaryButton(label: String, enabled: Boolean=true, modifier: Modifier=Modifier,
                          onClick: () -> Unit) {
    Button(onClick=onClick, enabled=enabled, modifier=modifier.heightIn(min=50.dp),
        shape=RoundedCornerShape(14.dp)) { Text(label, fontWeight=FontWeight.SemiBold) }
}

@Composable
internal fun OutlineButton(label: String, modifier: Modifier=Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick=onClick, modifier=modifier.heightIn(min=48.dp),
        shape=RoundedCornerShape(14.dp)) { Text(label) }
}

@Composable
internal fun FormInput(value: String, label: String, modifier: Modifier=Modifier,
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
internal fun SurfaceCard(modifier: Modifier=Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(modifier=modifier, shape=RoundedCornerShape(18.dp),
        colors=CardDefaults.cardColors(containerColor=Color.White),
        elevation=CardDefaults.cardElevation(defaultElevation=2.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), content=content)
    }
}

@Composable
internal fun Hint(text: String) { Text(text, fontSize=13.sp, color=Muted) }

@Composable
internal fun EmptyContent(headline: String, helper: String) {
    Column(Modifier.fillMaxWidth().padding(vertical=28.dp), horizontalAlignment=Alignment.CenterHorizontally) {
        Text("◌", fontSize=38.sp,color=Mint)
        Text(headline, fontSize=17.sp,fontWeight=FontWeight.SemiBold, color=Ink)
        Spacer(Modifier.height(5.dp))
        Text(helper, fontSize=13.sp, color=Muted)
    }
}

@Composable
internal fun DangerButton(label:String,onClick:()->Unit){
    OutlinedButton(onClick=onClick,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),
        colors=ButtonDefaults.outlinedButtonColors(contentColor=Danger),
        shape=RoundedCornerShape(14.dp)) {Text(label)}
}

@Composable
internal fun ConfirmAction(title:String,description:String,dangerous:Boolean=false,
                          onDismiss:()->Unit,onConfirm:()->Unit){
    AlertDialog(onDismissRequest=onDismiss,title={Text(title)},text={Text(description)},
        confirmButton={TextButton(onClick=onConfirm){Text("Подтвердить",color=if(dangerous) Danger else Primary)}},
        dismissButton={TextButton(onClick=onDismiss){Text("Отмена")}})
}

@Composable
internal fun FormDialog(title:String,label:String,value:String,onValue:(String)->Unit,
                       onDismiss:()->Unit,confirmText:String="Сохранить",onConfirm:()->Unit){
    AlertDialog(onDismissRequest=onDismiss,title={Text(title)},
        text={FormInput(value,label,onValue=onValue)},
        confirmButton={TextButton(onClick=onConfirm){Text(confirmText)}},
        dismissButton={TextButton(onClick=onDismiss){Text("Отмена")}})
}
