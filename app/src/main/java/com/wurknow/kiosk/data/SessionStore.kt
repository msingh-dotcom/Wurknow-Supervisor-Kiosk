package com.wurknow.kiosk.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID

/** Kiosk session and device secrets, encrypted with a key held in Android Keystore. */
class SessionStore(context: Context) {
    private val prefs: SharedPreferences = EncryptedSharedPreferences.create(
        context,
        "kiosk_session",
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
    )

    val deviceId: String
        get() = prefs.getString(KEY_DEVICE, null)
            ?: UUID.randomUUID().toString().also { prefs.edit().putString(KEY_DEVICE, it).apply() }

    /** Random 32-byte key for the SQLCipher database, made once per install. */
    val databaseKey: ByteArray
        get() {
            val saved = prefs.getString(KEY_DB, null)
            if (saved != null) return Base64.getDecoder().decode(saved)
            val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
            prefs.edit().putString(KEY_DB, Base64.getEncoder().encodeToString(bytes)).apply()
            return bytes
        }

    var token: String?
        get() = prefs.getString(KEY_TOKEN, null)
        set(v) = prefs.edit().putString(KEY_TOKEN, v).apply()

    var supervisorName: String?
        get() = prefs.getString(KEY_SUP, null)
        set(v) = prefs.edit().putString(KEY_SUP, v).apply()

    /** Salted hash of the supervisor's password, so kiosk mode can be exited while offline. */
    var supervisorSecretHash: String?
        get() = prefs.getString(KEY_SUP_HASH, null)
        set(v) = prefs.edit().putString(KEY_SUP_HASH, v).apply()

    var supervisorSecretSalt: String?
        get() = prefs.getString(KEY_SUP_SALT, null)
        set(v) = prefs.edit().putString(KEY_SUP_SALT, v).apply()

    var facilityId: String?
        get() = prefs.getString(KEY_FAC, null)
        set(v) = prefs.edit().putString(KEY_FAC, v).apply()

    var facilityName: String?
        get() = prefs.getString(KEY_FAC_NAME, null)
        set(v) = prefs.edit().putString(KEY_FAC_NAME, v).apply()

    var pinSalt: String?
        get() = prefs.getString(KEY_PIN_SALT, null)
        set(v) = prefs.edit().putString(KEY_PIN_SALT, v).apply()

    var allowTypedWorkOrders: Boolean
        get() = prefs.getBoolean(KEY_TYPED_WO, true)
        set(v) = prefs.edit().putBoolean(KEY_TYPED_WO, v).apply()

    var lastSyncUtc: Long
        get() = prefs.getLong(KEY_LAST_SYNC, 0L)
        set(v) = prefs.edit().putLong(KEY_LAST_SYNC, v).apply()

    val kioskReady: Boolean get() = facilityId != null && supervisorSecretHash != null

    /** Ends the kiosk session. The device id and database key are kept so waiting punches still sync. */
    fun signOut() {
        prefs.edit()
            .remove(KEY_SUP).remove(KEY_SUP_HASH).remove(KEY_SUP_SALT)
            .remove(KEY_FAC).remove(KEY_FAC_NAME).remove(KEY_PIN_SALT)
            .apply()
    }

    private companion object {
        const val KEY_DEVICE = "device_id"
        const val KEY_DB = "db_key"
        const val KEY_TOKEN = "token"
        const val KEY_SUP = "supervisor"
        const val KEY_SUP_HASH = "supervisor_hash"
        const val KEY_SUP_SALT = "supervisor_salt"
        const val KEY_FAC = "facility_id"
        const val KEY_FAC_NAME = "facility_name"
        const val KEY_PIN_SALT = "pin_salt"
        const val KEY_TYPED_WO = "typed_wo"
        const val KEY_LAST_SYNC = "last_sync"
    }
}
