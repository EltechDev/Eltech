package com.rozetka.storage

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.core.content.edit
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences.PrefKeyEncryptionScheme
import androidx.security.crypto.EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
import androidx.security.crypto.MasterKey
import com.rozetka.storage.repository.UserStorage
import java.security.KeyStore

class UserStorageImpl(context: Context) : UserStorage {

    private val sharedPreferences: SharedPreferences = createEncryptedSharedPreferences(context, FILE_NAME)

    companion object {
        private const val FILE_NAME = "user_secure_prefs"
        private const val MASTER_KEY_ALIAS = "user_storage_master_key"
        private const val KEY_LOGIN = "LOGIN"
        private const val KEY_PASSWORD = "PASSWORD"
        private const val KEY_AUTH_TOKEN = "AUTH_TOKEN"
        private const val KEY_MOODLE_SESSION = "MOODLE_SESSION"

        private fun createEncryptedSharedPreferences(
            context: Context,
            fileName: String
        ): SharedPreferences {
            fun open(): SharedPreferences {
                val masterKey = MasterKey.Builder(context, MASTER_KEY_ALIAS)
                    .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                    .build()
                return EncryptedSharedPreferences.create(
                    context,
                    fileName,
                    masterKey,
                    PrefKeyEncryptionScheme.AES256_SIV,
                    AES256_GCM
                ).also { it.all }
            }

            return try {
                open()
            } catch (_: Throwable) {
                try {
                    val keyStore = KeyStore.getInstance("AndroidKeyStore")
                    keyStore.load(null)
                    keyStore.deleteEntry(MASTER_KEY_ALIAS)
                } catch (_: Throwable) {}

                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        context.deleteSharedPreferences(fileName)
                    } else {
                        context.getSharedPreferences(fileName, Context.MODE_PRIVATE).edit().clear().commit()
                    }
                } catch (_: Throwable) {}

                try {
                    open()
                } catch (_: Throwable) {
                    context.getSharedPreferences(fileName, Context.MODE_PRIVATE)
                }
            }
        }
    }

    override fun saveLogin(login: String) {
        runCatching { sharedPreferences.edit { putString(KEY_LOGIN, login) } }
    }

    override fun getLogin(): String? {
        return runCatching { sharedPreferences.getString(KEY_LOGIN, null) }.getOrNull()
    }

    override fun savePassword(password: String) {
        runCatching { sharedPreferences.edit { putString(KEY_PASSWORD, password) } }
    }

    override fun getPassword(): String? {
        return runCatching { sharedPreferences.getString(KEY_PASSWORD, null) }.getOrNull()
    }

    override fun saveAuthToken(token: String) {
        runCatching { sharedPreferences.edit { putString(KEY_AUTH_TOKEN, token) } }
    }

    override fun getAuthToken(): String? {
        return runCatching { sharedPreferences.getString(KEY_AUTH_TOKEN, null) }.getOrNull()
    }

    override fun saveMoodleSession(session: String) {
        runCatching {
            sharedPreferences.edit {
                if (session.isBlank()) remove(KEY_MOODLE_SESSION) else putString(KEY_MOODLE_SESSION, session)
            }
        }
    }

    override fun getMoodleSession(): String? {
        return runCatching { sharedPreferences.getString(KEY_MOODLE_SESSION, null) }.getOrNull()
    }

    override fun clear() {
        runCatching { sharedPreferences.edit { clear() } }
    }
}
