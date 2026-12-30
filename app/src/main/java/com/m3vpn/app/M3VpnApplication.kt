package com.m3vpn.app

import android.app.Application
import com.m3vpn.app.di.AppContainer

class M3VpnApplication : Application() {
    val container by lazy { AppContainer(this) }
}
