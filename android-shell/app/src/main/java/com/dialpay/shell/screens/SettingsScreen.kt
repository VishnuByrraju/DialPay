package com.dialpay.shell.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dialpay.shell.AppThemeMode
import com.dialpay.shell.SimSubscription
import com.dialpay.shell.payment.RecipientMethod

@Composable
fun SettingsScreen(
    paddingValues: PaddingValues,
    themeMode: AppThemeMode,
    defaultMethod: RecipientMethod,
    appLockEnabled: Boolean,
    selectedSimLabel: String,
    simSubscriptions: List<SimSubscription>,
    readPhoneStatePermissionGranted: Boolean,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onDefaultMethodChange: (RecipientMethod) -> Unit,
    onRequestPhoneStatePermission: () -> Unit,
    onSelectSubscription: (Int?) -> Unit,
    onRefreshSimOptions: () -> Unit,
    onToggleAppLock: () -> Unit,
    onClearLocalData: () -> Unit,
    onOpenUssdConsole: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Settings")

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Theme")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onThemeModeChange(AppThemeMode.System) },
                        enabled = themeMode != AppThemeMode.System,
                    ) { Text("System") }
                    Button(
                        onClick = { onThemeModeChange(AppThemeMode.Light) },
                        enabled = themeMode != AppThemeMode.Light,
                    ) { Text("Light") }
                    Button(
                        onClick = { onThemeModeChange(AppThemeMode.Dark) },
                        enabled = themeMode != AppThemeMode.Dark,
                    ) { Text("Dark") }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Default recipient method")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onDefaultMethodChange(RecipientMethod.UpiId) },
                        enabled = defaultMethod != RecipientMethod.UpiId,
                    ) { Text("UPI ID") }
                    Button(
                        onClick = { onDefaultMethodChange(RecipientMethod.MobileNumber) },
                        enabled = defaultMethod != RecipientMethod.MobileNumber,
                    ) { Text("Mobile") }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("App lock")
                Text(if (appLockEnabled) "Biometric lock is enabled" else "Biometric lock is disabled")
                Button(onClick = onToggleAppLock, modifier = Modifier.fillMaxWidth()) {
                    Text(if (appLockEnabled) "Disable app lock" else "Enable app lock")
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Preferred SIM for USSD")
                Text("Current: $selectedSimLabel")

                if (!readPhoneStatePermissionGranted) {
                    Button(onClick = onRequestPhoneStatePermission, modifier = Modifier.fillMaxWidth()) {
                        Text("Grant SIM permission")
                    }
                } else {
                    Button(onClick = { onSelectSubscription(null) }, modifier = Modifier.fillMaxWidth()) {
                        Text("Use Auto SIM")
                    }

                    if (simSubscriptions.isEmpty()) {
                        Text("No active SIMs detected")
                    } else {
                        simSubscriptions.forEach { sim ->
                            Button(
                                onClick = { onSelectSubscription(sim.subscriptionId) },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("${sim.label} (SIM ${sim.slotIndex + 1})")
                            }
                        }
                    }

                    TextButton(onClick = onRefreshSimOptions, modifier = Modifier.fillMaxWidth()) {
                        Text("Refresh SIM list")
                    }
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("USSD troubleshooting")
                Text("Requests run inside DialPay. If a carrier refuses app initiated USSD, the console shows the exact response.")
                Button(onClick = onOpenUssdConsole, modifier = Modifier.fillMaxWidth()) {
                    Text("Open USSD console")
                }
            }
        }

        Button(onClick = onClearLocalData, modifier = Modifier.fillMaxWidth()) {
            Text("Clear local data")
        }

        TextButton(onClick = onBack) { Text("Back") }
    }
}

