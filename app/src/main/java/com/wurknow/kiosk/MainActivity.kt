package com.wurknow.kiosk

import android.app.ActivityManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wurknow.kiosk.ui.KioskViewModel
import com.wurknow.kiosk.ui.PunchStep
import com.wurknow.kiosk.ui.Screen
import com.wurknow.kiosk.ui.screens.FacilityScreen
import com.wurknow.kiosk.ui.screens.KioskHeader
import com.wurknow.kiosk.ui.screens.PunchScreen
import com.wurknow.kiosk.ui.screens.SupervisorLoginScreen
import com.wurknow.kiosk.ui.screens.SyncScreen
import com.wurknow.kiosk.ui.theme.KioskTheme

class MainActivity : ComponentActivity() {
    private val vm: KioskViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContent { KioskTheme { KioskRoot(vm) } }
    }

    /**
     * Pins the app to the screen while in kiosk mode. With the app set as device owner (via MDM or
     * `adb shell dpm set-device-owner`), this is a full lock; without it, Android asks the user to confirm.
     */
    fun setKioskLock(on: Boolean) {
        val am = getSystemService(ActivityManager::class.java)
        val locked = am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
        try {
            if (on && !locked) startLockTask()
            if (!on && locked) stopLockTask()
        } catch (_: Exception) {
            // Not allowed on this device setup; the kiosk still works without the lock.
        }
    }
}

@Composable
private fun KioskRoot(vm: KioskViewModel) {
    val state by vm.state.collectAsStateWithLifecycle()
    val online by vm.online.collectAsStateWithLifecycle()
    val waiting by vm.waiting.collectAsStateWithLifecycle()
    val recent by vm.recent.collectAsStateWithLifecycle()
    val activity = androidx.compose.ui.platform.LocalContext.current as MainActivity

    val inKiosk = state.screen == Screen.Punch || state.screen == Screen.Sync
    LaunchedEffect(inKiosk) { activity.setKioskLock(inKiosk) }

    // The back button never leaves the kiosk; it only steps back inside a punch.
    BackHandler(enabled = inKiosk) {
        when {
            state.screen == Screen.Sync -> vm.closeSync()
            state.step is PunchStep.Pick -> vm.backToConfirm()
            state.step !is PunchStep.Home -> vm.backToHome()
        }
    }

    Column(Modifier.fillMaxSize()) {
        if (inKiosk) {
            KioskHeader(
                title = "Employee Web Clock",
                facility = state.facilityName,
                online = online,
                waiting = waiting,
                // Sync status is for supervisors; only open it when nobody is mid-punch.
                onStatusClick = { if (state.step is PunchStep.Home) vm.openSync() },
                trailing = {
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = vm::requestExit) { Text("Exit kiosk") }
                },
            )
        }
        when (state.screen) {
            Screen.SupervisorLogin -> SupervisorLoginScreen(state, vm::signIn)
            Screen.Facility -> FacilityScreen(state, vm::startKiosk, vm::backToLogin)
            Screen.Punch -> PunchScreen(state, vm)
            Screen.Sync -> SyncScreen(state, online, waiting, vm.lastSyncUtc, recent,
                onSyncNow = vm::syncNow, onBack = vm::closeSync, onSimulateOnline = vm::setSimulatedOnline)
        }
    }

    if (state.showExitDialog) ExitKioskDialog(state.exitError, vm::confirmExit, vm::dismissExit)
}

@Composable
private fun ExitKioskDialog(error: String?, onConfirm: (String) -> Unit, onDismiss: () -> Unit) {
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Exit kiosk mode") },
        text = {
            Column {
                Text("Supervisor password needed. This works offline. Saved punches stay on the tablet and still sync.")
                OutlinedTextField(password, { password = it }, label = { Text("Password") }, singleLine = true,
                    visualTransformation = PasswordVisualTransformation(), isError = error != null,
                    supportingText = { error?.let { Text(it) } })
            }
        },
        confirmButton = { TextButton(onClick = { onConfirm(password) }) { Text("Exit kiosk") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
