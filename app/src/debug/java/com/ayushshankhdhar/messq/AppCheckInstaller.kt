package com.ayushshankhdhar.messq

import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

object AppCheckInstaller {
    /** Debug builds print a debug token to Logcat; register it in Firebase Console > App Check > Manage debug tokens. */
    fun install() { FirebaseAppCheck.getInstance().installAppCheckProviderFactory(DebugAppCheckProviderFactory.getInstance()) }
}
