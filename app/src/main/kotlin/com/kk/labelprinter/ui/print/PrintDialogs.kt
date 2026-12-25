package com.kk.labelprinter.ui.print

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kk.labelprinter.R
import com.kk.labelprinter.ui.theme.SeniorUiMetrics

@Composable
internal fun PrintProgressDialog(progress: PrintJobProgressUi, onCancel: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        modifier = Modifier.testTag("dialog_print_progress"),
        title = {
            Text(text = stringResource(R.string.title_print), style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                CircularProgressIndicator(modifier = Modifier.size(36.dp))
                Text(
                    text = stringResource(R.string.print_in_progress, progress.currentCopy, progress.totalCopies),
                    style = MaterialTheme.typography.bodyLarge
                )
            }
        },
        confirmButton = {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier
                    .widthIn(min = SeniorUiMetrics.MinIconTouchTarget)
                    .heightIn(min = SeniorUiMetrics.MinIconTouchTarget)
                    .testTag("btn_cancel_print")
            ) {
                Text(
                    text = stringResource(R.string.action_cancel),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    )
}

@Composable
internal fun PrintErrorDialog(error: PrintError, onRetry: () -> Unit, onDismiss: () -> Unit) {
    val message = error.toLocalizedMessage()
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("dialog_print_error"),
        title = {
            Text(text = stringResource(R.string.print_error_title), style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Text(text = message, style = MaterialTheme.typography.bodyLarge)
        },
        confirmButton = {
            Button(
                onClick = onRetry,
                modifier = Modifier
                    .widthIn(min = SeniorUiMetrics.MinIconTouchTarget)
                    .heightIn(min = SeniorUiMetrics.MinIconTouchTarget)
                    .testTag("btn_retry_print")
            ) {
                Text(
                    text = stringResource(R.string.print_retry),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .widthIn(min = SeniorUiMetrics.MinIconTouchTarget)
                    .heightIn(min = SeniorUiMetrics.MinIconTouchTarget)
                    .testTag("btn_dismiss_print_error")
            ) {
                Text(text = stringResource(R.string.action_cancel), fontSize = 18.sp)
            }
        }
    )
}

@Composable
private fun PrintError.toLocalizedMessage(): String = when (this) {
    PrintError.PrinterDisconnected -> stringResource(R.string.print_error_disconnected)
    PrintError.CommandTimeout -> stringResource(R.string.print_error_timeout)
    PrintError.CommandRejected -> stringResource(R.string.print_error_rejected)
    is PrintError.PrintStalled -> stringResource(R.string.print_error_stalled, printedPages, totalPages)
    PrintError.GenericFailure -> stringResource(R.string.print_error_generic)
}
