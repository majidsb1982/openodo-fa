// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

internal const val BACKUP_REMINDER_DAYS = 30L
internal const val DAY_MILLIS = 24L * 60L * 60L * 1000L

/**
 * True when there is real data, the last successful JSON backup is older than
 * [BACKUP_REMINDER_DAYS] days (or never happened), and the user has not dismissed it recently.
 */
internal fun shouldShowBackupReminder(
    lastBackupAt: Long?,
    dismissedAt: Long?,
    now: Long,
    hasData: Boolean,
): Boolean {
    if (!hasData) return false
    val threshold = BACKUP_REMINDER_DAYS * DAY_MILLIS
    if (lastBackupAt != null && now - lastBackupAt < threshold) return false
    if (dismissedAt != null && now - dismissedAt < threshold) return false
    return true
}

@Composable
internal fun BackupReminderCard(onBackup: () -> Unit, onDismiss: () -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                Text("یادآوری پشتیبان", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            Text(
                "بیش از ۳۰ روز از آخرین پشتیبان JSON گذشته است. یک پشتیبان بگیرید تا داده‌هایتان امن بماند.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onBackup) { Text("گرفتن پشتیبان") }
                TextButton(onClick = onDismiss) { Text("فعلاً لازم نیست") }
            }
        }
    }
}
