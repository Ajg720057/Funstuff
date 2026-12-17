package com.funstuff.pricecheck.data

import android.content.Context

/** Everything the app remembers between launches, kept in SharedPreferences. */
class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("pricecheck", Context.MODE_PRIVATE)

    var zip: String
        get() = prefs.getString("zip", "").orEmpty()
        set(v) = prefs.edit().putString("zip", v.trim()).apply()

    var krogerClientId: String
        get() = prefs.getString("kroger_id", "").orEmpty()
        set(v) = prefs.edit().putString("kroger_id", v.trim()).apply()

    var krogerClientSecret: String
        get() = prefs.getString("kroger_secret", "").orEmpty()
        set(v) = prefs.edit().putString("kroger_secret", v.trim()).apply()

    /** The Mariano's found for [krogerLocationZip], so the lookup runs once per ZIP. */
    var krogerLocationId: String
        get() = prefs.getString("kroger_loc", "").orEmpty()
        set(v) = prefs.edit().putString("kroger_loc", v).apply()

    var krogerLocationName: String
        get() = prefs.getString("kroger_loc_name", "").orEmpty()
        set(v) = prefs.edit().putString("kroger_loc_name", v).apply()

    var krogerLocationZip: String
        get() = prefs.getString("kroger_loc_zip", "").orEmpty()
        set(v) = prefs.edit().putString("kroger_loc_zip", v).apply()

    var pickedStores: Set<String>
        get() {
            val saved = prefs.getStringSet("stores", null)?.toSet() ?: return Stores.DEFAULT_PICKED
            // Target became a default store in version 2: turn it on once for earlier picks.
            if (!prefs.getBoolean("target_added", false)) {
                prefs.edit().putBoolean("target_added", true).putStringSet("stores", saved + Stores.TARGET).apply()
                return saved + Stores.TARGET
            }
            return saved
        }
        set(v) = prefs.edit().putStringSet("stores", v).putBoolean("target_added", true).apply()

    /** Also list stores that were not picked, below the picked ones. */
    var showOtherStores: Boolean
        get() = prefs.getBoolean("show_other", true)
        set(v) = prefs.edit().putBoolean("show_other", v).apply()

    var recentSearches: List<String>
        get() = prefs.getString("recent", "").orEmpty().split('\n').filter { it.isNotBlank() }
        set(v) = prefs.edit().putString("recent", v.take(8).joinToString("\n")).apply()

    val hasKroger: Boolean get() = krogerClientId.isNotBlank() && krogerClientSecret.isNotBlank()
}
