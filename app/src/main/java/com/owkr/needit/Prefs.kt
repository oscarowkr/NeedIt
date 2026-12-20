package com.owkr.needit

import android.content.Context
import androidx.core.content.edit

object Prefs {
    private fun sp(c: Context) = c.getSharedPreferences("needit", Context.MODE_PRIVATE)

    fun enabled(c: Context) = sp(c).getBoolean("enabled", false)
    fun setEnabled(c: Context, v: Boolean) = sp(c).edit { putBoolean("enabled", v) }

    fun doubleCheck(c: Context) = sp(c).getBoolean("double_check", false)
    fun setDoubleCheck(c: Context, v: Boolean) = sp(c).edit { putBoolean("double_check", v) }

    fun useTrash(c: Context) = sp(c).getBoolean("trash", false)
    fun setUseTrash(c: Context, v: Boolean) = sp(c).edit { putBoolean("trash", v) }

    fun autoHide(c: Context) = sp(c).getBoolean("auto_hide", true)
    fun setAutoHide(c: Context, v: Boolean) = sp(c).edit { putBoolean("auto_hide", v) }

    fun kept(c: Context) = sp(c).getInt("kept", 0)
    fun deleted(c: Context) = sp(c).getInt("deleted", 0)
    fun freedBytes(c: Context) = sp(c).getLong("freed", 0L)

    fun addKept(c: Context) = sp(c).edit { putInt("kept", kept(c) + 1) }
    fun addDeleted(c: Context, bytes: Long) = sp(c).edit {
        putInt("deleted", deleted(c) + 1)
        putLong("freed", freedBytes(c) + bytes.coerceAtLeast(0))
    }
}
