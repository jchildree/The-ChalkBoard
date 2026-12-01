package org.greensidegaming.chalkboard.data.inbox

import androidx.room.TypeConverter

class InboxConverters {
    @TypeConverter
    fun paperKindToString(value: PaperKind): String = value.name

    @TypeConverter
    fun stringToPaperKind(value: String): PaperKind = PaperKind.valueOf(value)

    @TypeConverter
    fun paperStatusToString(value: PaperStatus): String = value.name

    @TypeConverter
    fun stringToPaperStatus(value: String): PaperStatus = PaperStatus.valueOf(value)

    @TypeConverter
    fun requestStatusToString(value: RequestStatus): String = value.name

    @TypeConverter
    fun stringToRequestStatus(value: String): RequestStatus = RequestStatus.valueOf(value)
}
