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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wurknow.kiosk.R
import com.wurknow.kiosk.data.net.FacilityDto
import com.wurknow.kiosk.ui.UiState
import com.wurknow.kiosk.ui.theme.Brand

@Composable
fun SupervisorLoginScreen(state: UiState, onSignIn: (String, String) -> Unit) {
    var login by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    Box(Modifier.fillMaxSize().background(Brand.Background), contentAlignment = Alignment.Center) {
        Card(Modifier.width(460.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.ic_wurknow), "WurkNow", Modifier.height(40.dp))
                Spacer(Modifier.weight(1f))
                Image(painterResource(R.drawable.agency_logo), "Staffing Partners", Modifier.height(32.dp))
            }
            Text("Supervisor sign in", fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            Text("Sign in once to set up this tablet as a kiosk. You need a connection for this step.",
                color = Brand.Muted)
            OutlinedTextField(login, { login = it }, label = { Text("Email or username") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
            OutlinedTextField(password, { password = it }, label = { Text("Password") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
            state.message?.let { Text(it, color = Brand.Red) }
            Button(
                onClick = { onSignIn(login, password) },
                enabled = !state.busy && login.isNotBlank() && password.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Brand.Teal),
            ) {
                if (state.busy) CircularProgressIndicator(color = Color.White, modifier = Modifier.height(24.dp))
                else Text("Sign in", fontSize = 18.sp)
            }
        }
    }
}

@Composable
fun FacilityScreen(state: UiState, onStart: (FacilityDto) -> Unit, onSignOut: () -> Unit) {
    var selected by remember { mutableStateOf<FacilityDto?>(null) }
    Column(Modifier.fillMaxSize().background(Brand.Background).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Kiosk setup", color = Brand.Teal, fontWeight = FontWeight.SemiBold)
                Text("Choose the facility", fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
                Text("Only employees assigned to the facility you choose can punch here with their PIN. " +
                    "Only a supervisor can exit kiosk mode.", color = Brand.Muted)
            }
            Text("Signed in as ${state.supervisorName.orEmpty()}", color = Brand.Muted)
            TextButton(onClick = onSignOut) { Text("Sign out") }
        }
        LazyVerticalGrid(GridCells.Fixed(3), Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            items(state.facilities, key = { it.id }) { f ->
                val isSel = f.id == selected?.id
                Column(
                    Modifier.clip(RoundedCornerShape(14.dp))
                        .background(if (isSel) Brand.TealLight else Color.White)
                        .border(if (isSel) 2.dp else 1.dp, if (isSel) Brand.Teal else Brand.Border, RoundedCornerShape(14.dp))
                        .clickable { selected = f }.padding(20.dp),
                ) {
                    Text(f.name, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    Text(f.city, color = Brand.Muted)
                }
            }
        }
        state.message?.let { Text(it, color = Brand.Red) }
        Button(
            onClick = { selected?.let(onStart) },
            enabled = selected != null && !state.busy,
            modifier = Modifier.align(Alignment.End).height(56.dp).width(260.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Brand.Teal),
        ) { Text(if (state.busy) "Downloading…" else "Start kiosk", fontSize = 18.sp) }
    }
}
