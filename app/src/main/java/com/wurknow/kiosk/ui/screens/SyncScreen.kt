package com.wurknow.kiosk.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wurknow.kiosk.BuildConfig
import com.wurknow.kiosk.data.db.PunchEntity
import com.wurknow.kiosk.data.db.SyncState
import com.wurknow.kiosk.ui.UiState
import com.wurknow.kiosk.ui.theme.Brand

/** Screen 10: what is waiting to upload. Reached from the status pill in the header. */
@Composable
fun SyncScreen(
    state: UiState,
    online: Boolean,
    waiting: Int,
    lastSyncUtc: Long,
    recent: List<PunchEntity>,
    onSyncNow: () -> Unit,
    onBack: () -> Unit,
    onSimulateOnline: (Boolean) -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Brand.Background).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Sync status", fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
                Text(if (online) "Online" else "Offline. Punches are saved on this tablet.", color = Brand.Muted)
            }
            if (BuildConfig.USE_FAKE_API) {
                Text("Demo: online", color = Brand.Muted)
                Switch(checked = online, onCheckedChange = onSimulateOnline, Modifier.padding(horizontal = 12.dp))
            }
            Button(onClick = onSyncNow, enabled = !state.busy, modifier = Modifier.height(52.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Brand.Teal)) { Text("Try sync now") }
        }
        state.message?.let { Text(it, color = Brand.Teal) }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Stat("Waiting to sync", waiting.toString(), Modifier.weight(1f))
            Stat("Last sync", if (lastSyncUtc == 0L) "Never" else formatTime(lastSyncUtc), Modifier.weight(1f))
            Stat("Facility", state.facilityName.orEmpty(), Modifier.weight(1f))
        }
        Card(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(recent, key = { it.id }) { p ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(formatTime(p.tabletTimeUtc), Modifier.width(100.dp))
                        Text(p.employeeName, Modifier.weight(1f))
                        Text(p.action.label, Modifier.weight(1f), color = p.action.color())
                        when (p.syncState) {
                            SyncState.SYNCED -> Pill("Synced", Brand.GreenLight, Brand.Green)
                            SyncState.WAITING -> Pill("Waiting", Brand.AmberLight, Brand.Amber)
                            SyncState.NEEDS_REVIEW -> Pill("Needs review", Brand.AmberLight, Brand.Red)
                        }
                    }
                    HorizontalDivider(color = Brand.Border)
                }
            }
        }
        OutlinedButton(onClick = onBack, Modifier.height(52.dp)) { Text("Back to kiosk") }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Card(modifier) {
        Text(label, color = Brand.Muted)
        Text(value, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
    }
}
