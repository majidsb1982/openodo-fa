// SPDX-License-Identifier: GPL-3.0-only
package ca.cyberengma.openodo.core.reminders

data class ReminderPreset(
    val label: String,
    val typeName: String,
    val defaultIntervalMonths: Int,
)

/** Ready-made presets for documents and legal deadlines. Type names match [ca.cyberengma.openodo.core.model.DefaultRecordTypes]. */
object ReminderPresets {
    val all: List<ReminderPreset> = listOf(
        ReminderPreset(label = "بیمه شخص ثالث", typeName = "بیمه شخص ثالث", defaultIntervalMonths = 12),
        ReminderPreset(label = "بیمه بدنه", typeName = "بیمه بدنه", defaultIntervalMonths = 12),
        ReminderPreset(label = "معاینه فنی", typeName = "معاینه فنی", defaultIntervalMonths = 12),
        ReminderPreset(label = "کارت خودرو / سوخت", typeName = "کارت خودرو / سوخت", defaultIntervalMonths = 12),
        ReminderPreset(label = "گواهینامه", typeName = "گواهینامه", defaultIntervalMonths = 120),
    )

    fun typeNames(): Set<String> = all.mapTo(mutableSetOf()) { it.typeName }
}
