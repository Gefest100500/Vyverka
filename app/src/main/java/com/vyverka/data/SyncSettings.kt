package com.vyverka.data

import android.content.Context
import com.vyverka.BuildConfig

/** Настройки обмена: репозиторий, папка, почта. Токен зашит в сборку. */
class SyncSettings(context: Context) {

    private val prefs = context.getSharedPreferences("sync", Context.MODE_PRIVATE)

    var repo: String
        get() = prefs.getString("repo", BuildConfig.GITHUB_REPO).orEmpty()
        set(value) = prefs.edit().putString("repo", value.trim()).apply()

    var path: String
        get() = prefs.getString("path", BuildConfig.GITHUB_IN_PATH).orEmpty()
        set(value) = prefs.edit().putString("path", value.trim().trim('/')).apply()

    var mail: String
        get() = prefs.getString("mail", BuildConfig.MAIL_TO).orEmpty()
        set(value) = prefs.edit().putString("mail", value.trim()).apply()

    val token: String get() = BuildConfig.GITHUB_TOKEN
    val branch: String get() = BuildConfig.GITHUB_BRANCH
}
