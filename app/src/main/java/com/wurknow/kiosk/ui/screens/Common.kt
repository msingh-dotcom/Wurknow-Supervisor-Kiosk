package com.wurknow.kiosk.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wurknow.kiosk.R
import com.wurknow.kiosk.data.db.PunchAction
import com.wurknow.kiosk.ui.theme.Brand
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val timeFmt = DateTimeFormatter.ofPattern("hh:mm a")

fun formatTime(utcMillis: Long): String =
    timeFmt.format(Instant.ofEpochMilli(utcMillis).atZone(ZoneId.systemDefault()))

fun PunchAction.color(): Color = when (this) {
    PunchAction.PUNCH_IN -> Brand.Teal
    PunchAction.MEAL_START, PunchAction.MEAL_END -> Brand.Orange
    PunchAction.TRANSFER -> Brand.Maroon
    PunchAction.PUNCH_OUT -> Brand.Red
}

/** Header shared by the kiosk screens: WurkNow on the left, the agency on the right. */
@Composable
fun KioskHeader(
    title: String,
    facility: String?,
    online: Boolean,
    waiting: Int,
    onStatusClick: (() -> Unit)?,
    trailing: @Composable () -> Unit = {},
) {
    Row(
        Modifier.fillMaxWidth().background(Color.White).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(R.drawable.ic_wurknow), contentDescription = "WurkNow", Modifier.height(32.dp))
        Spacer(Modifier.width(14.dp))
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Brand.Text)
        if (facility != null) {
            Spacer(Modifier.width(12.dp))
            Pill(facility, Brand.TealLight, Brand.Teal)
        }
        Spacer(Modifier.weight(1f))
        val statusText = when {
            online && waiting == 0 -> "Online · all synced"
            online -> "Online · syncing $waiting"
            else -> "Offline · $waiting saved"
        }
        Pill(
            statusText,
            if (online) Brand.GreenLight else Brand.AmberLight,
            if (online) Brand.Green else Brand.Amber,
            modifier = if (onStatusClick != null) Modifier.clickable(onClick = onStatusClick) else Modifier,
        )
        Spacer(Modifier.width(14.dp))
        Image(
            painterResource(R.drawable.agency_logo), contentDescription = "Staffing Partners",
            Modifier.height(24.dp),
        )
        trailing()
    }
}

@Composable
fun Pill(text: String, bg: Color, fg: Color, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(50)).background(bg).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(fg))
        Spacer(Modifier.width(6.dp))
        Text(text, color = fg, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).background(Brand.Card)
            .border(1.dp, Brand.Border, RoundedCornerShape(16.dp)).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { content() }
}

@Composable
fun Avatar(initials: String, size: Int = 56) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(Brand.TealLight),
        contentAlignment = Alignment.Center,
    ) { Text(initials, color = Brand.Teal, fontWeight = FontWeight.Bold, fontSize = (size / 2.6).sp) }
}
