// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupReminderTest {
    private val now = 1_000_000_000_000L
    private val day = DAY_MILLIS

    @Test fun `no data hides reminder`() {
        assertFalse(shouldShowBackupReminder(null, null, now, hasData = false))
    }

    @Test fun `recent backup hides reminder`() {
        assertFalse(shouldShowBackupReminder(now - 5 * day, null, now, hasData = true))
    }

    @Test fun `never backed up with data shows reminder`() {
        assertTrue(shouldShowBackupReminder(null, null, now, hasData = true))
    }

    @Test fun `old backup shows reminder`() {
        assertTrue(shouldShowBackupReminder(now - 31 * day, null, now, hasData = true))
    }

    @Test fun `recent dismissal hides reminder`() {
        assertFalse(shouldShowBackupReminder(now - 60 * day, now - 2 * day, now, hasData = true))
    }

    @Test fun `old dismissal shows reminder again`() {
        assertTrue(shouldShowBackupReminder(now - 60 * day, now - 31 * day, now, hasData = true))
    }
}
