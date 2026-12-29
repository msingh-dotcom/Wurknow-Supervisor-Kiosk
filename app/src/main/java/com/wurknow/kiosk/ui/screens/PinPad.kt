package com.wurknow.kiosk.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wurknow.kiosk.data.db.PunchAction
import com.wurknow.kiosk.ui.KioskViewModel
import com.wurknow.kiosk.ui.PinState
import com.wurknow.kiosk.ui.theme.Brand
import kotlinx.coroutines.delay

/** Shown after the employee taps a punch button: "Punch In: enter your PIN". */
@Composable
fun PinPad(
    action: PunchAction,
    pin: PinState,
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    onClear: () -> Unit,
    onCancel: () -> Unit,
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(pin.lockedUntil) {
        while (System.currentTimeMillis() < pin.lockedUntil) { delay(1000); now = System.currentTimeMillis() }
        now = System.currentTimeMillis()
    }
    val locked = now < pin.lockedUntil

    Card(Modifier.fillMaxWidth()) {
        Text(action.label, color = action.color(), fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
        Text("Enter your PIN", fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            repeat(KioskViewModel.PIN_LENGTH) { i ->
                val filled = i < pin.digits.length
                Box(Modifier.padding(8.dp).size(20.dp).clip(CircleShape)
                    .background(if (filled) Brand.Teal else Color.Transparent)
                    .border(2.dp, Brand.Teal, CircleShape))
            }
        }
        Text(pin.error ?: " ", color = Brand.Red, modifier = Modifier.fillMaxWidth())
        val rows = listOf("123", "456", "789", "C0<")
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { key ->
                        val label = when (key) { 'C' -> "Clear"; '<' -> "⌫"; else -> key.toString() }
                        Box(
                            Modifier.weight(1f).height(72.dp).clip(RoundedCornerShape(14.dp))
                                .background(if (locked) Brand.Border else Brand.TealLight)
                                .clickable(enabled = !locked) {
                                    when (key) { 'C' -> onClear(); '<' -> onBackspace(); else -> onDigit(key) }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(label, fontSize = if (key.isDigit()) 30.sp else 20.sp,
                                fontWeight = FontWeight.Medium, color = Brand.Teal)
                        }
                    }
                }
            }
        }
        OutlinedButton(onClick = onCancel, Modifier.fillMaxWidth().height(56.dp)) { Text("Cancel") }
    }
}
