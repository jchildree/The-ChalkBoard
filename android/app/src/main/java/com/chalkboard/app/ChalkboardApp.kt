package com.chalkboard.app

import android.app.Application
import com.chalkboard.app.data.ChalkboardDatabase

class ChalkboardApp : Application() {
    val database: ChalkboardDatabase by lazy { ChalkboardDatabase.get(this) }
}
