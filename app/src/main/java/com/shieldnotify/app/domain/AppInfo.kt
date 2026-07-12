package com.shieldnotify.app.domain

import android.graphics.drawable.Drawable

data class AppInfo(
    val packageName: String,
    val appName: String,
    val icon: Drawable?,
    val isProtected: Boolean,
    val isLocked: Boolean
)
