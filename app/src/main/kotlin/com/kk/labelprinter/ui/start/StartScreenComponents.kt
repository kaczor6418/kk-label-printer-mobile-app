package com.kk.labelprinter.ui.start

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kk.labelprinter.R
import com.kk.labelprinter.engine.catalog.LabelSpecCatalog
import com.kk.labelprinter.protocol.LabelSpec
import com.kk.labelprinter.protocol.PrinterModel
import com.kk.labelprinter.ui.common.localizedDisplayName
import com.kk.labelprinter.ui.theme.SeniorUiMetrics

@Composable
internal fun ConnectedPrinterCard(
    printerName: String,
    model: PrinterModel,
    detectedSpec: LabelSpec?,
    onDisconnect: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("card_connected_printer"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 6.dp)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ConnectedPrinterHeaderRow(printerName = printerName, onDisconnect = onDisconnect)
            Text(
                text = "${model.dpi} DPI",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (detectedSpec != null) {
                Text(
                    text = stringResource(R.string.start_detected_label, detectedSpec.localizedDisplayName()),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.testTag("txt_detected_label")
                )
            }
        }
    }
}

@Composable
private fun ConnectedPrinterHeaderRow(printerName: String, onDisconnect: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.start_connected_printer, printerName),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f)
        )
        TextButton(
            onClick = onDisconnect,
            modifier = Modifier
                .sizeIn(
                    minWidth = SeniorUiMetrics.MinIconTouchTarget,
                    minHeight = SeniorUiMetrics.MinIconTouchTarget
                )
                .testTag("btn_disconnect")
        ) {
            Text(text = stringResource(R.string.start_disconnect))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ManualLabelSizeDropdown(selectedSpec: LabelSpec?, onSelectSpec: (LabelSpec) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val selectedText = selectedSpec?.localizedDisplayName()
        ?: stringResource(R.string.start_select_label_placeholder)

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded },
        modifier = Modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = selectedText,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.start_select_label_size)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth()
                .testTag("select_label_size"),
            textStyle = MaterialTheme.typography.bodyLarge
        )
        ManualLabelSizeMenu(
            expanded = expanded,
            onDismiss = { expanded = false },
            onSelectSpec = { spec ->
                expanded = false
                onSelectSpec(spec)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun androidx.compose.material3.ExposedDropdownMenuBoxScope.ManualLabelSizeMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onSelectSpec: (LabelSpec) -> Unit
) {
    ExposedDropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        LabelSpecCatalog.all.forEach { spec ->
            DropdownMenuItem(
                text = { Text(text = spec.localizedDisplayName(), style = MaterialTheme.typography.bodyLarge) },
                onClick = { onSelectSpec(spec) },
                modifier = Modifier
                    .heightIn(min = SeniorUiMetrics.MinIconTouchTarget)
                    .testTag("label_option_${spec.id}")
            )
        }
    }
}

@Composable
internal fun PrimaryHeroButton(text: String, testTag: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = SeniorUiMetrics.PrimaryHeroButtonHeight)
            .testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 5.dp, pressedElevation = 8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
internal fun SecondaryActionButton(text: String, testTag: String, enabled: Boolean, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = SeniorUiMetrics.MinActionButtonHeight)
            .testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        elevation = ButtonDefaults.filledTonalButtonElevation(defaultElevation = 4.dp, pressedElevation = 6.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer,
            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
        )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
internal fun ConnectingIndicatorCard(deviceName: String?) {
    val label = if (deviceName.isNullOrBlank()) {
        stringResource(R.string.start_searching_printer)
    } else {
        stringResource(R.string.start_connecting_to, deviceName)
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        tonalElevation = 3.dp,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircularProgressIndicator()
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
internal fun StartErrorBanner(error: StartError, onDismiss: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("banner_start_error"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        tonalElevation = 3.dp,
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = error.toLocalizedMessage(),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onErrorContainer
            )
            Spacer(modifier = Modifier.height(2.dp))
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .sizeIn(
                        minWidth = SeniorUiMetrics.MinIconTouchTarget,
                        minHeight = SeniorUiMetrics.MinIconTouchTarget
                    )
                    .testTag("btn_dismiss_error")
            ) {
                Text(
                    text = stringResource(R.string.start_dismiss_error),
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun StartError.toLocalizedMessage(): String = when (this) {
    StartError.BluetoothPermissionRequired -> stringResource(R.string.start_error_bt_permission)
    StartError.NoUsbPrinterFound -> stringResource(R.string.start_error_usb_not_found)
    StartError.UsbPermissionDenied -> stringResource(R.string.start_error_usb_permission)
    StartError.UsbRequiresAdvancedMode -> stringResource(R.string.start_error_usb_advanced_only)
    StartError.PrinterDisconnected -> stringResource(R.string.start_error_disconnected)
    is StartError.ConnectionFailed -> stringResource(R.string.start_error_connection_failed, reason)
}
