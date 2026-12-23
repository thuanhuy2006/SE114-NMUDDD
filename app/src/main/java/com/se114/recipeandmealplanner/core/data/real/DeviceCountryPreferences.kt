package com.se114.recipeandmealplanner.core.data.real

import android.content.Context
import android.content.res.Resources
import android.telephony.TelephonyManager
import com.se114.recipeandmealplanner.core.data.CountryPreferences
import com.se114.recipeandmealplanner.core.domain.CountryCatalog
import com.se114.recipeandmealplanner.core.model.Country

/** Đoán quốc gia từ SIM, mạng di động rồi tới vùng của điện thoại (không cần quyền vị trí). */
class DeviceCountryPreferences(context: Context) : CountryPreferences {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override val home: Country? by lazy {
        val telephony = appContext.getSystemService(TelephonyManager::class.java)
        sequenceOf(
            telephony?.simCountryIso,
            telephony?.networkCountryIso,
            Resources.getSystem().configuration.locales[0]?.country
        ).firstNotNullOfOrNull(CountryCatalog::fromCode)
    }

    override fun loadSelected(): String? = prefs.getString(KEY_SELECTED, null)

    override fun saveSelected(apiName: String) {
        prefs.edit().putString(KEY_SELECTED, apiName).apply()
    }

    private companion object {
        const val PREFS_NAME = "country_preferences"
        const val KEY_SELECTED = "selected_country"
    }
}
