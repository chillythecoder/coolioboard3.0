package com.coolioboard.app.ui

import android.content.Context
import android.util.TypedValue
import com.coolioboard.app.CoolioBoardApp

fun Context.dp(value: Int): Int =
    TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

val Context.app: CoolioBoardApp
    get() = applicationContext as CoolioBoardApp
