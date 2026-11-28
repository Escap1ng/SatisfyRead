package com.satisfyread.app

import android.app.Application
import com.satisfyread.app.di.AppContainer

class SatisfyReadApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}
