package com.kk.labelprinter.ui.start

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kk.labelprinter.R
import com.kk.labelprinter.transport.BluetoothPrinterDevice
import com.kk.labelprinter.transport.PrinterDeviceDescriptor
import com.kk.labelprinter.ui.theme.SeniorUiMetrics

/** Senior-friendly modal sheet listing paired/discovered Bluetooth or USB Niimbot printers. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun StartDevicePickerSheet(
    mode: DevicePickerMode,
    devices: List<PrinterDeviceDescriptor>,
    onAction: (StartAction) -> Unit,
    onOpenBluetoothSettings: () -> Unit
) {
    val titleRes = if (mode == DevicePickerMode.BLUETOOTH) {
        R.string.start_select_printer_title
    } else {
        R.string.start_select_usb_title
    }
    ModalBottomSheet(
        onDismissRequest = { onAction(StartAction.DismissDevicePicker) },
        modifier = Modifier.testTag("sheet_device_picker")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SeniorUiMetrics.ScreenHorizontalPadding)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(titleRes),
                style = MaterialTheme.typography.titleLarge
            )
            DevicePickerListBody(
                mode = mode,
                devices = devices,
                onDeviceClick = { onAction(StartAction.ConnectToDevice(it)) },
                onOpenBluetoothSettings = onOpenBluetoothSettings,
                modifier = Modifier.weight(1f, fill = false)
            )
            OutlinedButton(
                onClick = { onAction(StartAction.RefreshDeviceList) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = SeniorUiMetrics.MinActionButtonHeight)
                    .testTag("btn_refresh_devices")
            ) {
                Text(text = stringResource(R.string.start_refresh_devices))
            }
        }
    }
}

@Composable
private fun DevicePickerListBody(
    mode: DevicePickerMode,
    devices: List<PrinterDeviceDescriptor>,
    onDeviceClick: (PrinterDeviceDescriptor) -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (devices.isEmpty()) {
        Text(
            text = stringResource(R.string.start_no_printers_found),
            style = MaterialTheme.typography.bodyLarge
        )
        if (mode == DevicePickerMode.BLUETOOTH) {
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedButton(
                onClick = onOpenBluetoothSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = SeniorUiMetrics.MinActionButtonHeight)
                    .testTag("btn_open_bt_settings")
            ) {
                Text(text = stringResource(R.string.start_open_bt_settings))
            }
        }
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(items = devices, key = { it.id }) { device ->
            DevicePickerRow(device = device, onClick = { onDeviceClick(device) })
        }
    }
}

@Composable
private fun DevicePickerRow(device: PrinterDeviceDescriptor, onClick: () -> Unit) {
    val subtitle = (device as? BluetoothPrinterDevice)?.address ?: device.id
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = SeniorUiMetrics.MinActionButtonHeight)
            .clickable(onClick = onClick)
            .testTag("device_item_${device.id}"),
        shape = RoundedCornerShape(SeniorUiMetrics.CardCornerRadius),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = device.displayName.ifBlank { device.id },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
