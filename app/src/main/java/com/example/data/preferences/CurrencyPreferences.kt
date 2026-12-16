package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

private val Context.ledgerSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ledgerly_settings"
)

enum class LedgerCurrency(
    val code: String,
    val symbol: String,
    val displayName: String,
    val regionLabel: String,
    val formattingLocale: Locale,
    val overallBudgetPresets: List<String>,
    val categoryBudgetPresets: List<String>,
    val savingsTargetPresets: List<String>,
    val depositPresets: List<String>
) {
    USD(
        code = "USD",
        symbol = "$",
        displayName = "US Dollar",
        regionLabel = "United States",
        formattingLocale = Locale.US,
        overallBudgetPresets = listOf("1500", "2500", "4000", "6000"),
        categoryBudgetPresets = listOf("150", "300", "500", "1000"),
        savingsTargetPresets = listOf("250", "500", "1000", "1500"),
        depositPresets = listOf("25", "50", "100")
    ),
    INR(
        code = "INR",
        symbol = "₹",
        displayName = "Indian Rupee",
        regionLabel = "India",
        formattingLocale = Locale.Builder().setLanguage("en").setRegion("IN").build(),
        overallBudgetPresets = listOf("25000", "50000", "100000", "150000"),
        categoryBudgetPresets = listOf("2000", "5000", "15000", "30000"),
        savingsTargetPresets = listOf("5000", "10000", "25000", "50000"),
        depositPresets = listOf("500", "1000", "2500")
    ),
    EUR(
        code = "EUR",
        symbol = "€",
        displayName = "Euro",
        regionLabel = "Eurozone",
        formattingLocale = Locale.US,
        overallBudgetPresets = listOf("1500", "2500", "4000", "6000"),
        categoryBudgetPresets = listOf("150", "300", "500", "1000"),
        savingsTargetPresets = listOf("250", "500", "1000", "1500"),
        depositPresets = listOf("25", "50", "100")
    ),
    GBP(
        code = "GBP",
        symbol = "£",
        displayName = "British Pound",
        regionLabel = "United Kingdom",
        formattingLocale = Locale.UK,
        overallBudgetPresets = listOf("1200", "2000", "3500", "5000"),
        categoryBudgetPresets = listOf("100", "250", "400", "800"),
        savingsTargetPresets = listOf("200", "500", "1000", "1500"),
        depositPresets = listOf("25", "50", "100")
    ),
    CAD(
        code = "CAD",
        symbol = "CA$",
        displayName = "Canadian Dollar",
        regionLabel = "Canada",
        formattingLocale = Locale.US,
        overallBudgetPresets = listOf("2000", "3000", "5000", "7500"),
        categoryBudgetPresets = listOf("200", "400", "600", "1200"),
        savingsTargetPresets = listOf("300", "600", "1200", "2000"),
        depositPresets = listOf("25", "50", "100")
    ),
    AUD(
        code = "AUD",
        symbol = "A$",
        displayName = "Australian Dollar",
        regionLabel = "Australia",
        formattingLocale = Locale.US,
        overallBudgetPresets = listOf("2000", "3500", "5500", "8000"),
        categoryBudgetPresets = listOf("200", "400", "700", "1200"),
        savingsTargetPresets = listOf("300", "600", "1200", "2000"),
        depositPresets = listOf("25", "50", "100")
    ),
    SGD(
        code = "SGD",
        symbol = "S$",
        displayName = "Singapore Dollar",
        regionLabel = "Singapore",
        formattingLocale = Locale.US,
        overallBudgetPresets = listOf("2000", "3500", "5000", "8000"),
        categoryBudgetPresets = listOf("200", "400", "700", "1200"),
        savingsTargetPresets = listOf("300", "600", "1200", "2500"),
        depositPresets = listOf("25", "50", "100")
    ),
    JPY(
        code = "JPY",
        symbol = "¥",
        displayName = "Japanese Yen",
        regionLabel = "Japan",
        formattingLocale = Locale.JAPAN,
        overallBudgetPresets = listOf("150000", "250000", "400000", "600000"),
        categoryBudgetPresets = listOf("15000", "30000", "50000", "100000"),
        savingsTargetPresets = listOf("25000", "50000", "100000", "150000"),
        depositPresets = listOf("2500", "5000", "10000")
    ),
    AED(
        code = "AED",
        symbol = "AED",
        displayName = "UAE Dirham",
        regionLabel = "United Arab Emirates",
        formattingLocale = Locale.US,
        overallBudgetPresets = listOf("5000", "10000", "15000", "25000"),
        categoryBudgetPresets = listOf("500", "1000", "2000", "4000"),
        savingsTargetPresets = listOf("1000", "2000", "5000", "10000"),
        depositPresets = listOf("100", "250", "500")
    ),
    CHF(
        code = "CHF",
        symbol = "CHF",
        displayName = "Swiss Franc",
        regionLabel = "Switzerland",
        formattingLocale = Locale.US,
        overallBudgetPresets = listOf("1500", "2500", "4000", "6000"),
        categoryBudgetPresets = listOf("150", "300", "500", "1000"),
        savingsTargetPresets = listOf("250", "500", "1000", "2000"),
        depositPresets = listOf("25", "50", "100")
    );

    companion object {
        fun fromCode(code: String?): LedgerCurrency {
            return entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: USD
        }
    }
}

class CurrencyPreferencesRepository(context: Context) {
    private val dataStore = context.applicationContext.ledgerSettingsDataStore

    val currencyFlow: Flow<LedgerCurrency> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            LedgerCurrency.fromCode(prefs[KEY_CURRENCY_CODE])
        }

    val themeModeFlow: Flow<AppThemeMode> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            AppThemeMode.fromRaw(prefs[KEY_THEME_MODE])
        }

    val pinEnabledFlow: Flow<Boolean> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            !prefs[KEY_PIN_HASH].isNullOrBlank() && !prefs[KEY_PIN_SALT].isNullOrBlank()
        }

    suspend fun setCurrency(currency: LedgerCurrency) {
        dataStore.edit { prefs ->
            prefs[KEY_CURRENCY_CODE] = currency.code
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        dataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = mode.name
        }
    }

    suspend fun setPin(pin: String) {
        require(pin.length == 4 && pin.all { it.isDigit() }) { "PIN must be 4 digits." }
        val salt = PinHasher.generateSaltHex()
        val hash = PinHasher.hashPin(pin, salt)
        dataStore.edit { prefs ->
            prefs[KEY_PIN_SALT] = salt
            prefs[KEY_PIN_HASH] = hash
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val prefs = dataStore.data.first()
        val salt = prefs[KEY_PIN_SALT] ?: return false
        val expectedHash = prefs[KEY_PIN_HASH] ?: return false
        return PinHasher.verify(pin, salt, expectedHash)
    }

    suspend fun clearPin() {
        dataStore.edit { prefs ->
            prefs.remove(KEY_PIN_SALT)
            prefs.remove(KEY_PIN_HASH)
        }
    }

    private companion object {
        val KEY_CURRENCY_CODE = stringPreferencesKey("selected_currency_code")
        val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        val KEY_PIN_SALT = stringPreferencesKey("pin_salt")
        val KEY_PIN_HASH = stringPreferencesKey("pin_hash")
    }
}

object PinHasher {
    private val secureRandom = SecureRandom()

    fun generateSaltHex(): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPin(pin: String, saltHex: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val input = "$saltHex:$pin".toByteArray(Charsets.UTF_8)
        return digest.digest(input).joinToString("") { "%02x".format(it) }
    }

    fun verify(pin: String, saltHex: String, expectedHashHex: String): Boolean {
        if (pin.length != 4 || !pin.all { it.isDigit() }) return false
        val actual = hashPin(pin, saltHex).toByteArray(Charsets.UTF_8)
        val expected = expectedHashHex.toByteArray(Charsets.UTF_8)
        return MessageDigest.isEqual(actual, expected)
    }
}
