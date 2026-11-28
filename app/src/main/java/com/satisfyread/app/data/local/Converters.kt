package com.satisfyread.app.data.local

import androidx.room.TypeConverter
import com.satisfyread.app.domain.model.VideoState

class Converters {
    @TypeConverter
    fun fromVideoState(state: VideoState): String = state.name

    @TypeConverter
    fun toVideoState(value: String): VideoState = VideoState.valueOf(value)
}
