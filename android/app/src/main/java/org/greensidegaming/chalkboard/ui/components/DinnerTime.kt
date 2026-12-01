package org.greensidegaming.chalkboard.ui.components

import android.app.TimePickerDialog
import android.content.Context
import android.text.format.DateFormat
import java.util.Calendar

/** "7:15 PM" or "19:15", following the phone's 12/24-hour setting. */
fun formatDinnerTime(context: Context, minutes: Int): String =
    DateFormat.getTimeFormat(context).format(
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, minutes / 60)
            set(Calendar.MINUTE, minutes % 60)
        }.time,
    )

fun pickDinnerTime(context: Context, minutes: Int, onPick: (Int) -> Unit) {
    TimePickerDialog(
        context,
        { _, hour, minute -> onPick(hour * 60 + minute) },
        minutes / 60,
        minutes % 60,
        DateFormat.is24HourFormat(context),
    ).show()
}
