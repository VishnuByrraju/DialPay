package com.dialpay.shell.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dialpay.shell.CameraQrScanner

@Composable
fun QrScanScreen(
    paddingValues: PaddingValues,
    cameraPermissionGranted: Boolean,
    payload: String,
    onScanned: (String) -> Unit,
    onPayloadChange: (String) -> Unit,
    onRequestCameraPermission: () -> Unit,
    onBack: () -> Unit,
    onApply: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(paddingValues)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Scan UPI QR")
        Text("Scan a QR with camera, or paste a UPI URI manually")

        if (cameraPermissionGranted) {
            Card(modifier = Modifier.fillMaxWidth()) {
                CameraQrScanner(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp),
                    onDetected = onScanned,
                )
            }
        } else {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Camera permission is needed for live scanning")
                    Button(onClick = onRequestCameraPermission, modifier = Modifier.fillMaxWidth()) {
                        Text("Grant camera permission")
                    }
                }
            }
        }

        OutlinedTextField(
            value = payload,
            onValueChange = onPayloadChange,
            label = { Text("QR payload") },
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TextButton(onClick = onBack) { Text("Back") }
            Button(onClick = onApply) { Text("Use scanned QR") }
        }
    }
}

