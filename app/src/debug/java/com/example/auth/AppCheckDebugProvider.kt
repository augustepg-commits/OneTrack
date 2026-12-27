package com.example.auth

import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory

internal fun debugAppCheckProviderFactoryOrNull(): AppCheckProviderFactory? =
    DebugAppCheckProviderFactory.getInstance()
