package com.example.ui.components

import android.content.Context
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.theme.AstraCardWhite
import com.example.core.theme.AstraCharcoal
import com.example.core.theme.AstraEmerald
import com.example.core.theme.AstraEmergencyRed
import com.example.core.theme.AstraMutedText
import com.example.core.theme.AstraNavy

@Composable
fun UsbHardwareDialog(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val usbManager = remember { context.getSystemService(Context.USB_SERVICE) as? UsbManager }
    val deviceList = remember {
        try {
            usbManager?.deviceList?.values?.toList() ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    var selectedDevice by remember { mutableStateOf<UsbDevice?>(null) }
    var connectionStatus by remember { mutableStateOf("Ready to pair USB rescue hardware") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Icon(
                    imageVector = Icons.Default.Usb,
                    contentDescription = null,
                    tint = AstraNavy,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = "Connect USB Rescue Hardware",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = AstraCharcoal
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Connect external satellite communicators, GPS receivers, or emergency radio beacons via USB OTG cable.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AstraMutedText
                )

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Status: $connectionStatus",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = AstraNavy
                        )
                        if (selectedDevice != null) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Paired Device: ${selectedDevice?.deviceName} (VID: ${selectedDevice?.vendorId}, PID: ${selectedDevice?.productId})",
                                style = MaterialTheme.typography.bodySmall,
                                color = AstraEmerald
                            )
                        }
                    }
                }

                Text(
                    text = "Available USB Devices (${deviceList.size}):",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = AstraCharcoal
                )

                if (deviceList.isEmpty()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = AstraEmergencyRed)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "No USB hardware detected. Please connect device via OTG cable.",
                                style = MaterialTheme.typography.bodySmall,
                                color = AstraEmergencyRed
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(deviceList) { device ->
                            val isSelected = selectedDevice == device
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { selectedDevice = device },
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) AstraEmerald.copy(alpha = 0.15f) else AstraCardWhite,
                                border = BorderStroke(1.dp, if (isSelected) AstraEmerald else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = device.productName ?: "USB Hardware Device #${device.deviceId}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = AstraCharcoal
                                        )
                                        Text(
                                            text = "Vendor ID: ${device.vendorId} | Product ID: ${device.productId}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = AstraMutedText
                                        )
                                    }
                                    RadioButton(
                                        selected = isSelected,
                                        onClick = { selectedDevice = device }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedDevice != null) {
                        connectionStatus = "Successfully connected & paired with ${selectedDevice?.productName ?: "Device"}"
                    } else {
                        connectionStatus = "Please select a USB device to pair"
                    }
                },
                enabled = selectedDevice != null,
                colors = ButtonDefaults.buttonColors(containerColor = AstraNavy)
            ) {
                Text("Select Pair or Connect")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
