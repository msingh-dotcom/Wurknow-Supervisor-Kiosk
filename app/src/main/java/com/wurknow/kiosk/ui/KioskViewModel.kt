package com.wurknow.kiosk.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.wurknow.kiosk.KioskApp
import com.wurknow.kiosk.data.Field
import com.wurknow.kiosk.data.PunchFields
import com.wurknow.kiosk.data.SyncOutcome
import com.wurknow.kiosk.data.db.EmployeeEntity
import com.wurknow.kiosk.data.db.PunchAction
import com.wurknow.kiosk.data.db.PunchEntity
import com.wurknow.kiosk.data.net.FacilityDto
import com.wurknow.kiosk.data.net.FakeKioskApi
import com.wurknow.kiosk.sync.SyncWorker
import com.wurknow.kiosk.sync.onlineFlow
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZoneId

enum class Screen { SupervisorLogin, Facility, Punch, Sync }

data class PinState(
    val digits: String = "",
    val error: String? = null,
    val lockedUntil: Long = 0L,
    val failures: Int = 0,
)

/**
 * The Punch In & Out screen is the kiosk's home. Nobody is signed in there: the employee taps a
 * punch button first, then enters their PIN, then confirms.
 */
sealed interface PunchStep {
    data object Home : PunchStep
    data class Pin(val action: PunchAction) : PunchStep
    data class Confirm(val action: PunchAction) : PunchStep
    data class Pick(val action: PunchAction, val field: Field, val values: List<String>) : PunchStep
    data class Done(val punch: PunchEntity, val secondsLeft: Int) : PunchStep
}

data class UiState(
    val screen: Screen = Screen.SupervisorLogin,
    val busy: Boolean = false,
    val message: String? = null,
    val supervisorName: String? = null,
    val facilities: List<FacilityDto> = emptyList(),
    val facilityName: String? = null,
    val pin: PinState = PinState(),
    val employee: EmployeeEntity? = null,
    val lastPunch: PunchEntity? = null,
    val fields: PunchFields? = null,
    val step: PunchStep = PunchStep.Home,
    val notice: String? = null,
    val allowTypedWorkOrders: Boolean = true,
    val showExitDialog: Boolean = false,
    val exitError: String? = null,
)

class KioskViewModel(app: Application) : AndroidViewModel(app) {
    private val repo = (app as KioskApp).repository

    private val _state = MutableStateFlow(
        if (repo.session.kioskReady) {
            UiState(screen = Screen.Punch, facilityName = repo.session.facilityName,
                supervisorName = repo.session.supervisorName,
                allowTypedWorkOrders = repo.session.allowTypedWorkOrders)
        } else UiState()
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    val online = app.onlineFlow().stateIn(viewModelScope, SharingStarted.Eagerly, true)
    val waiting = repo.waitingCount().stateIn(viewModelScope, SharingStarted.Eagerly, 0)
    val recent = repo.recentPunches().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val lastSyncUtc: Long get() = repo.session.lastSyncUtc

    private var countdown: Job? = null
    private var idleJob: Job? = null

    // ---------- Supervisor ----------

    fun signIn(login: String, password: String) = launchBusy {
        repo.supervisorSignIn(login, password)
            .onSuccess {
                _state.update { it.copy(supervisorName = repo.session.supervisorName) }
                loadFacilities()
            }
            .onFailure { e -> _state.update { it.copy(message = e.message ?: "Could not sign in. Check the connection.") } }
    }

    private suspend fun loadFacilities() {
        repo.facilities()
            .onSuccess { list -> _state.update { it.copy(screen = Screen.Facility, facilities = list) } }
            .onFailure { e -> _state.update { it.copy(message = e.message ?: "Could not load facilities") } }
    }

    fun startKiosk(facility: FacilityDto) = launchBusy {
        repo.startKiosk(facility)
            .onSuccess {
                _state.update {
                    it.copy(screen = Screen.Punch, facilityName = facility.name, pin = PinState(), step = PunchStep.Home,
                        allowTypedWorkOrders = repo.session.allowTypedWorkOrders)
                }
            }
            .onFailure { e -> _state.update { it.copy(message = e.message ?: "Could not download facility data") } }
    }

    fun backToLogin() {
        repo.exitKiosk()
        _state.value = UiState()
    }

    fun requestExit() = _state.update { it.copy(showExitDialog = true, exitError = null) }
    fun dismissExit() = _state.update { it.copy(showExitDialog = false, exitError = null) }

    /** Leaving kiosk mode needs the supervisor's password; this works offline. */
    fun confirmExit(password: String) {
        if (repo.checkSupervisorPassword(password)) {
            repo.exitKiosk()
            _state.value = UiState()
        } else {
            _state.update { it.copy(exitError = "That password is not right.") }
        }
    }

    fun openSync() = _state.update { it.copy(screen = Screen.Sync) }
    fun closeSync() = _state.update { it.copy(screen = Screen.Punch, step = PunchStep.Home) }

    fun syncNow() = launchBusy {
        val msg = when (val r = repo.syncOnce()) {
            is SyncOutcome.Done -> if (r.needsReview > 0) "Sent ${r.sent}. ${r.needsReview} need review." else "Sent ${r.sent} punches."
            is SyncOutcome.Failed -> "Still offline. Punches stay saved on this tablet."
            SyncOutcome.NothingToSend -> "Everything is synced."
        }
        _state.update { it.copy(message = msg) }
    }

    /** Demo only: pretend the connection dropped. */
    fun setSimulatedOnline(value: Boolean) { FakeKioskApi.online = value }

    // ---------- Punch In & Out (kiosk home) ----------

    /** Step 1: the employee taps a punch button. Step 2 asks for their PIN. */
    fun chooseAction(action: PunchAction) {
        countdown?.cancel()
        _state.update {
            it.copy(step = PunchStep.Pin(action), pin = it.pin.copy(digits = "", error = null),
                employee = null, lastPunch = null, fields = null, notice = null)
        }
        touch()
    }

    fun pressDigit(d: Char) {
        val pin = _state.value.pin
        if (System.currentTimeMillis() < pin.lockedUntil || pin.digits.length >= PIN_LENGTH) return
        val digits = pin.digits + d
        _state.update { it.copy(pin = pin.copy(digits = digits, error = null)) }
        touch()
        if (digits.length == PIN_LENGTH) checkPin(digits)
    }

    fun backspace() = _state.update { it.copy(pin = it.pin.copy(digits = it.pin.digits.dropLast(1), error = null)) }

    fun clearPin() = _state.update { it.copy(pin = it.pin.copy(digits = "", error = null)) }

    private fun checkPin(digits: String) = viewModelScope.launch {
        val step = _state.value.step as? PunchStep.Pin ?: return@launch
        val employee = repo.findByPin(digits)
        if (employee == null) {
            val failures = _state.value.pin.failures + 1
            val locked = failures >= MAX_FAILURES
            _state.update {
                it.copy(pin = PinState(
                    failures = if (locked) 0 else failures,
                    lockedUntil = if (locked) System.currentTimeMillis() + LOCK_MS else 0L,
                    error = if (locked) "Too many tries. Wait 60 seconds or ask your supervisor." else "PIN not found. Try again.",
                ))
            }
            return@launch
        }
        val last = repo.lastPunch(employee.id)
        if (step.action !in allowedAfter(last)) {
            // e.g. Punch Out while not punched in: explain, and go back to the buttons.
            _state.update {
                it.copy(step = PunchStep.Home, pin = PinState(), employee = null,
                    notice = "${employee.firstName}, you can't ${step.action.label} now. ${statusHint(last)}")
            }
            return@launch
        }
        _state.update {
            it.copy(employee = employee, lastPunch = last, fields = repo.defaultFields(employee),
                pin = PinState(), step = PunchStep.Confirm(step.action))
        }
        touch()
    }

    fun openPicker(field: Field) = viewModelScope.launch {
        val step = _state.value.step as? PunchStep.Confirm ?: return@launch
        _state.update { it.copy(step = PunchStep.Pick(step.action, field, repo.options(field))) }
        touch()
    }

    fun pickValue(value: String, typed: Boolean = false) {
        val step = _state.value.step as? PunchStep.Pick ?: return
        val f = _state.value.fields ?: return
        val updated = when (step.field) {
            Field.DEPARTMENT -> f.copy(department = value)
            Field.POSITION -> f.copy(position = value)
            Field.CLIENT -> f.copy(client = value)
            Field.SUPERVISOR -> f.copy(supervisor = value)
            Field.WORK_ORDER -> f.copy(workOrder = value.trim(), workOrderTyped = typed)
        }
        _state.update { it.copy(fields = updated, step = PunchStep.Confirm(step.action)) }
        touch()
    }

    fun backToConfirm() {
        val step = _state.value.step as? PunchStep.Pick ?: return
        _state.update { it.copy(step = PunchStep.Confirm(step.action)) }
    }

    fun confirmPunch() = viewModelScope.launch {
        val s = _state.value
        val step = s.step as? PunchStep.Confirm ?: return@launch
        val employee = s.employee ?: return@launch
        val fields = s.fields ?: return@launch
        val punch = repo.savePunch(employee, step.action, fields)
        SyncWorker.syncSoon(getApplication())
        _state.update { it.copy(lastPunch = punch, step = PunchStep.Done(punch, SIGN_OUT_SECONDS)) }
        startCountdown()
    }

    private fun startCountdown() {
        countdown?.cancel()
        idleJob?.cancel()
        countdown = viewModelScope.launch {
            while (true) {
                delay(1000)
                val done = _state.value.step as? PunchStep.Done ?: return@launch
                if (done.secondsLeft <= 1) { backToHome(); return@launch }
                _state.update { it.copy(step = done.copy(secondsLeft = done.secondsLeft - 1)) }
            }
        }
    }

    /** Cancel, Done, the countdown and the idle timer all end here: nobody signed in, buttons showing. */
    fun backToHome() {
        countdown?.cancel()
        idleJob?.cancel()
        _state.update {
            it.copy(screen = Screen.Punch, step = PunchStep.Home, pin = it.pin.copy(digits = "", error = null),
                employee = null, lastPunch = null, fields = null)
        }
    }

    fun dismissNotice() = _state.update { it.copy(notice = null) }

    /** Any tap while an employee is mid-punch restarts the 60-second idle timer. */
    fun touch() {
        idleJob?.cancel()
        idleJob = viewModelScope.launch {
            delay(IDLE_MS)
            val step = _state.value.step
            if (step !is PunchStep.Home && step !is PunchStep.Done) backToHome()
        }
    }

    fun todaysPunches(employeeId: String) = repo.punchesSince(
        employeeId, LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(),
    )

    fun clearMessage() = _state.update { it.copy(message = null) }

    private fun launchBusy(block: suspend () -> Unit) = viewModelScope.launch {
        _state.update { it.copy(busy = true, message = null) }
        try { block() } finally { _state.update { it.copy(busy = false) } }
    }

    companion object {
        const val PIN_LENGTH = 4
        const val MAX_FAILURES = 5
        const val LOCK_MS = 60_000L
        const val SIGN_OUT_SECONDS = 5
        const val IDLE_MS = 60_000L

        /** Which buttons are live, given the employee's last punch. Transfer is only allowed while working. */
        fun statusHint(last: PunchEntity?): String = when (last?.action) {
            null, PunchAction.PUNCH_OUT -> "You are not punched in. Tap Punch In."
            PunchAction.MEAL_START -> "You are on a meal. Tap Meal End."
            else -> "You are already punched in."
        }

        fun allowedAfter(last: PunchEntity?): Set<PunchAction> = when (last?.action) {
            null, PunchAction.PUNCH_OUT -> setOf(PunchAction.PUNCH_IN)
            PunchAction.MEAL_START -> setOf(PunchAction.MEAL_END)
            PunchAction.PUNCH_IN, PunchAction.MEAL_END, PunchAction.TRANSFER ->
                setOf(PunchAction.MEAL_START, PunchAction.TRANSFER, PunchAction.PUNCH_OUT)
        }
    }
}
