package com.wurknow.kiosk.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wurknow.kiosk.data.Field
import com.wurknow.kiosk.data.PunchFields
import com.wurknow.kiosk.data.db.PunchAction
import com.wurknow.kiosk.data.db.PunchEntity
import com.wurknow.kiosk.ui.KioskViewModel
import com.wurknow.kiosk.ui.PunchStep
import com.wurknow.kiosk.ui.UiState
import com.wurknow.kiosk.ui.theme.Brand
import kotlinx.coroutines.delay

/**
 * The kiosk's home: Punch In & Out. Nobody is signed in. The employee taps a punch button,
 * enters their PIN, checks the confirm card, and the tablet returns here for the next person.
 */
@Composable
fun PunchScreen(state: UiState, vm: KioskViewModel) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    val step = state.step
    val active: PunchAction? = when (step) {
        is PunchStep.Pin -> step.action
        is PunchStep.Confirm -> step.action
        is PunchStep.Pick -> step.action
        is PunchStep.Done -> step.punch.action
        PunchStep.Home -> null
    }

    Row(Modifier.fillMaxSize().background(Brand.Background).padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(formatTime(now), fontSize = 64.sp, fontWeight = FontWeight.Light, color = Brand.Text)
            Text("Punch In & Out", fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
            Text("Tap what you want to do, then enter your PIN.", color = Brand.Muted)
            ActionButtons(active, enabled = step is PunchStep.Home || step is PunchStep.Pin, onChoose = vm::chooseAction)
            state.notice?.let {
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Brand.AmberLight).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(it, Modifier.weight(1f), color = Brand.Text)
                    TextButton(onClick = vm::dismissNotice) { Text("OK") }
                }
            }
        }
        Column(Modifier.weight(1f)) {
            when (step) {
                PunchStep.Home -> Card(Modifier.fillMaxWidth()) {
                    Text("How to punch", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                    Text("1. Tap Punch In, Meal Start, Meal End, Transfer or Punch Out.")
                    Text("2. Enter your 4-digit PIN.")
                    Text("3. Check your details and confirm.")
                    Text("Punches are saved on this tablet first, so you can punch even when the internet is down.",
                        color = Brand.Muted)
                }
                is PunchStep.Pin -> PinPad(step.action, state.pin, vm::pressDigit, vm::backspace, vm::clearPin,
                    onCancel = vm::backToHome)
                is PunchStep.Confirm -> {
                    val employee = state.employee ?: return@Column
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 12.dp)) {
                        Avatar(employee.initials, 56)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text("Hi, ${employee.fullName}", fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
                            Text(statusLine(state.lastPunch), color = Brand.Muted)
                        }
                    }
                    ConfirmCard(step.action, state.fields!!, vm::openPicker, onBack = vm::backToHome,
                        onConfirm = vm::confirmPunch)
                }
                is PunchStep.Pick -> Picker(step, state.allowTypedWorkOrders, vm::pickValue, vm::backToConfirm)
                is PunchStep.Done -> DoneCard(step, state.employee?.firstName.orEmpty(), onDone = vm::backToHome)
            }
        }
    }
}

private fun statusLine(last: PunchEntity?): String = when (last?.action) {
    null, PunchAction.PUNCH_OUT -> "Not punched in"
    PunchAction.MEAL_START -> "On meal since ${formatTime(last.tabletTimeUtc)}"
    else -> "Working since ${formatTime(last.tabletTimeUtc)} · ${last.position}"
}

@Composable
private fun ActionButtons(active: PunchAction?, enabled: Boolean, onChoose: (PunchAction) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PunchAction.entries.chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { action ->
                    val dim = active != null && active != action
                    Button(
                        onClick = { onChoose(action) }, enabled = enabled,
                        modifier = Modifier.weight(1f).height(88.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (dim) action.color().copy(alpha = 0.35f) else action.color(),
                            disabledContainerColor = if (active == action) action.color() else Brand.Border,
                            disabledContentColor = if (active == action) Color.White else Brand.Muted),
                    ) { Text(action.label, fontSize = 20.sp, fontWeight = FontWeight.SemiBold) }
                }
                repeat(2 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun ConfirmCard(
    action: PunchAction,
    fields: PunchFields,
    onChange: (Field) -> Unit,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
) {
    Card {
        Text("Confirm ${action.label}", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = action.color())
        Text("Check these details. Tap Change to pick something else.", color = Brand.Muted)
        val rows = listOf(
            Field.DEPARTMENT to fields.department,
            Field.POSITION to fields.position,
            Field.CLIENT to fields.client,
            Field.SUPERVISOR to fields.supervisor,
            Field.WORK_ORDER to (fields.workOrder.ifBlank { "None" } + if (fields.workOrderTyped) " (typed)" else ""),
        )
        rows.forEach { (field, value) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(field.label, Modifier.width(140.dp), color = Brand.Muted)
                Text(value, Modifier.weight(1f), fontWeight = FontWeight.Medium)
                TextButton(onClick = { onChange(field) }) { Text("Change") }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onBack, Modifier.height(64.dp).weight(1f)) { Text("Back") }
            Button(onClick = onConfirm, Modifier.height(64.dp).weight(2f),
                colors = ButtonDefaults.buttonColors(containerColor = action.color())) {
                Text("Confirm ${action.label}", fontSize = 20.sp)
            }
        }
    }
}

/** Open list with search, for long lists (50+ positions or clients). Work Order also takes typed text. */
@Composable
private fun Picker(step: PunchStep.Pick, allowTyped: Boolean, onPick: (String, Boolean) -> Unit, onBack: () -> Unit) {
    var query by remember(step.field) { mutableStateOf("") }
    val filtered = remember(query, step.values) { step.values.filter { it.contains(query.trim(), ignoreCase = true) } }
    Card(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Choose ${step.field.label}", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text("${step.values.size} options", color = Brand.Muted)
            TextButton(onClick = onBack) { Text("Back") }
        }
        val typing = step.field == Field.WORK_ORDER && allowTyped
        OutlinedTextField(query, { query = it }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            label = { Text(if (typing) "Search or type a work order number" else "Search") })
        if (typing && query.isNotBlank() && step.values.none { it.equals(query.trim(), ignoreCase = true) }) {
            Button(onClick = { onPick(query, true) }, colors = ButtonDefaults.buttonColors(containerColor = Brand.Teal)) {
                Text("Use \"${query.trim()}\"")
            }
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(filtered) { value ->
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Color.White)
                        .border(1.dp, Brand.Border, RoundedCornerShape(12.dp))
                        .clickable { onPick(value, false) }.padding(18.dp),
                ) { Text(value, fontSize = 18.sp) }
            }
        }
    }
}

@Composable
private fun DoneCard(step: PunchStep.Done, firstName: String, onDone: () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Text("${step.punch.action.label} saved at ${formatTime(step.punch.tabletTimeUtc)}",
            fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = Brand.Green)
        Text("Thanks, $firstName. Saved on this tablet. It syncs when the connection is back.", color = Brand.Muted)
        Text("Ready for the next employee in ${step.secondsLeft} s…", fontSize = 18.sp)
        Button(onClick = onDone, Modifier.fillMaxWidth().height(64.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Brand.Teal)) { Text("Done", fontSize = 18.sp) }
    }
}
