package com.akauwal.intruderalert

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.akauwal.intruderalert.security.Session

class AkApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) = Session.onBackgrounded()
            override fun onStart(owner: LifecycleOwner) = Session.onForegrounded()
        })
    }
}
