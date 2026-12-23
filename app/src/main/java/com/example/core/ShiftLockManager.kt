package com.example.core

import android.content.Context
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.MessageDigest
import java.security.SecureRandom

data class ShiftState(
    val pinEnabled: Boolean = false,
    val isLocked: Boolean = false,
    val activeCashierName: String = "Owner"
)

object ShiftLockManager {
    private const val PREFS_NAME = "at_pos_shift_prefs"
    private const val KEY_PIN_HASH = "pin_hash"
    private const val KEY_PIN_SALT = "pin_salt"
    private const val KEY_ACTIVE_CASHIER = "active_cashier"

    private val _state = MutableStateFlow(ShiftState())
    val state: StateFlow<ShiftState> = _state.asStateFlow()

    @Volatile
    private var loaded = false

    fun load(context: Context, defaultOwnerName: String = "Owner") {
        if (loaded) return
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val hasPin = !prefs.getString(KEY_PIN_HASH, null).isNullOrBlank()
        val cashier = prefs.getString(KEY_ACTIVE_CASHIER, null)?.takeIf { it.isNotBlank() } ?: defaultOwnerName
        _state.value = ShiftState(
            pinEnabled = hasPin,
            isLocked = false, // Start unlocked on fresh sign-in; user can lock anytime
            activeCashierName = cashier
        )
        loaded = true
    }

    fun setPin(context: Context, pin: String) {
        require(pin.length == 4 && pin.all { it.isDigit() }) { "PIN must be 4 digits." }
        val salt = ByteArray(16).apply { SecureRandom().nextBytes(this) }
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashB64 = hashPin(salt, pin)
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_PIN_SALT, saltB64)
            .putString(KEY_PIN_HASH, hashB64)
            .apply()
        _state.value = _state.value.copy(pinEnabled = true)
    }

    fun verifyPin(context: Context, pin: String): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saltB64 = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val savedHash = prefs.getString(KEY_PIN_HASH, null) ?: return false
        val salt = runCatching { Base64.decode(saltB64, Base64.NO_WRAP) }.getOrNull() ?: return false
        val candidate = hashPin(salt, pin)
        return MessageDigest.isEqual(candidate.toByteArray(), savedHash.toByteArray())
    }

    fun clearPin(context: Context) {
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_PIN_SALT)
            .remove(KEY_PIN_HASH)
            .apply()
        _state.value = _state.value.copy(pinEnabled = false, isLocked = false)
    }

    fun lockCounter() {
        if (_state.value.pinEnabled) {
            _state.value = _state.value.copy(isLocked = true)
        }
    }

    fun unlockCounter(context: Context, pin: String, cashierName: String? = null): Boolean {
        if (!verifyPin(context, pin)) return false
        val nextCashier = cashierName?.takeIf { it.isNotBlank() } ?: _state.value.activeCashierName
        setActiveCashier(context, nextCashier)
        _state.value = _state.value.copy(isLocked = false, activeCashierName = nextCashier)
        return true
    }

    fun unlockWithBiometric() {
        _state.value = _state.value.copy(isLocked = false)
    }

    fun setActiveCashier(context: Context, name: String) {
        val clean = name.trim().ifBlank { "Owner" }
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACTIVE_CASHIER, clean)
            .apply()
        _state.value = _state.value.copy(activeCashierName = clean)
    }

    private fun hashPin(salt: ByteArray, pin: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        md.update(pin.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(md.digest(), Base64.NO_WRAP)
    }
}
