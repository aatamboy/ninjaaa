package com.ussdninja

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity

@Composable
fun LoginScreen(onUnlocked: () -> Unit) {
    var user by rememberSaveable { mutableStateOf("") }
    var pass by rememberSaveable { mutableStateOf("") }
    var showPass by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun attempt() {
        val err = Auth.tryLogin(user, pass)
        if (err == null) onUnlocked() else { error = err; pass = "" }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = Panel)
        ) {
            Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("🥷", fontSize = 48.sp)
                Text("USSD NINJA", fontSize = 24.sp, fontWeight = FontWeight.Black, color = Lime)
                Text("Dojo's locked. Prove you belong here.", color = Muted, fontSize = 13.sp)

                OutlinedTextField(
                    value = user, onValueChange = { user = it; error = null },
                    label = { Text("Username") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text, imeAction = ImeAction.Next),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pass, onValueChange = { pass = it; error = null },
                    label = { Text("Password") }, singleLine = true,
                    visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                    keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { attempt() }),
                    trailingIcon = {
                        IconButton(onClick = { showPass = !showPass }) {
                            Icon(if (showPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, null)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (error != null) {
                    Text(error!!, color = MaterialTheme.colorScheme.error, fontSize = 13.sp,
                        modifier = Modifier.fillMaxWidth())
                }

                Button(onClick = ::attempt, modifier = Modifier.fillMaxWidth()) {
                    Text("🔓 Unlock")
                }

                val ctx = LocalContext.current
                val activity = ctx as? FragmentActivity
                if (activity != null && remember { BiometricHelper.available(ctx) }) {
                    OutlinedButton(
                        onClick = {
                            BiometricHelper.prompt(activity, onOk = { Auth.unlockTrusted(); onUnlocked() },
                                onErr = { error = it })
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("👆 Use fingerprint / face / PIN") }
                }

                Text("Protected by a hashed local check, auto re-lock, and screenshot blocking.",
                    color = Muted, fontSize = 11.sp)
            }
        }
    }
}
