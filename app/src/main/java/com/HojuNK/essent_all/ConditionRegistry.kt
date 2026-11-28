package com.HojuNK.essent_all

import android.content.Context
import com.HojuNK.essent_all.R

enum class ConditionCategory(val titleRes: Int) {
    SYSTEM(R.string.group_quick_system),
    ENVIRONMENT(R.string.cond_light_label),
    DEVICE(R.string.cond_battery_label),
    APPS_TIME(R.string.cond_app_label)
}

data class ConditionItem(
    val id: String,
    val titleRes: Int,
    val category: ConditionCategory,
    val conditionType: ConditionType,
    val pickerType: String? = null
)

object ConditionRegistry {
    val allConditions = listOf(
        ConditionItem("condition:always", R.string.always, ConditionCategory.SYSTEM, ConditionType.ALWAYS),
        ConditionItem("condition:app", R.string.cond_app_label, ConditionCategory.APPS_TIME, ConditionType.APP, "app"),
        ConditionItem("condition:time", R.string.cond_time_label, ConditionCategory.APPS_TIME, ConditionType.TIME, "time"),
        ConditionItem("condition:rotation", R.string.cond_rotation_label, ConditionCategory.ENVIRONMENT, ConditionType.ROTATION, "rotation"),
        ConditionItem("condition:light", R.string.cond_light_label, ConditionCategory.ENVIRONMENT, ConditionType.LIGHT, "light"),
        ConditionItem("condition:brightness", R.string.cond_brightness_label, ConditionCategory.ENVIRONMENT, ConditionType.BRIGHTNESS, "brightness"),
        ConditionItem("condition:battery", R.string.cond_battery_label, ConditionCategory.DEVICE, ConditionType.BATTERY, "battery"),
        ConditionItem("condition:wifi", R.string.cond_wifi_label, ConditionCategory.SYSTEM, ConditionType.WIFI, "wifi"),
        ConditionItem("condition:bluetooth", R.string.cond_bt_label, ConditionCategory.SYSTEM, ConditionType.BLUETOOTH, "bluetooth"),
        ConditionItem("condition:location", R.string.cond_loc_label, ConditionCategory.SYSTEM, ConditionType.LOCATION, "location"),
        ConditionItem("condition:mobile_data", R.string.cond_data_label, ConditionCategory.SYSTEM, ConditionType.MOBILE_DATA, "mobile_data"),
        ConditionItem("condition:charging", R.string.cond_charging_label, ConditionCategory.DEVICE, ConditionType.CHARGING, "charging"),
        ConditionItem("condition:screen_lock", R.string.cond_lock_label, ConditionCategory.DEVICE, ConditionType.SCREEN_LOCK, "screen_lock"),
        ConditionItem("condition:airplane_mode", R.string.cond_airplane_label, ConditionCategory.SYSTEM, ConditionType.AIRPLANE_MODE, "airplane_mode"),
        ConditionItem("condition:nfc", R.string.cond_nfc_label, ConditionCategory.SYSTEM, ConditionType.NFC, "nfc"),
        ConditionItem("condition:auto_rotate", R.string.cond_auto_rotate_label, ConditionCategory.SYSTEM, ConditionType.AUTO_ROTATE, "auto_rotate"),
        ConditionItem("condition:headphones", R.string.cond_headphones_label, ConditionCategory.DEVICE, ConditionType.HEADPHONES, "headphones"),
        ConditionItem("condition:dnd", R.string.cond_dnd_label, ConditionCategory.SYSTEM, ConditionType.DND, "dnd"),
        ConditionItem("condition:motion", R.string.cond_motion_label, ConditionCategory.ENVIRONMENT, ConditionType.MOTION, "motion"),
        ConditionItem("condition:dark_mode", R.string.cond_dark_mode_label, ConditionCategory.SYSTEM, ConditionType.DARK_MODE, "dark_mode"),
        ConditionItem("condition:silent_mode", R.string.cond_silent_label, ConditionCategory.SYSTEM, ConditionType.SILENT_MODE, "silent_mode"),
        ConditionItem("condition:vibrate_mode", R.string.cond_vibrate_label, ConditionCategory.SYSTEM, ConditionType.VIBRATE_MODE, "vibrate_mode"),
        ConditionItem("condition:hotspot", R.string.cond_hotspot_label, ConditionCategory.SYSTEM, ConditionType.HOTSPOT, "hotspot")
    )
}

object ConditionHistory {
    private const val PREF_KEY = "recent_condition_history"

    fun getRecentConditions(ctx: Context): List<String> {
        val prefs = ctx.getSharedPreferences("condition_history_pref", Context.MODE_PRIVATE)
        val saved = prefs.getString(PREF_KEY, "") ?: ""
        return if (saved.isEmpty()) emptyList() else saved.split(",").filter { it.isNotEmpty() }
    }

    fun addCondition(ctx: Context, conditionId: String) {
        val current = getRecentConditions(ctx).toMutableList()
        current.remove(conditionId)
        current.add(0, conditionId)
        val updated = current.take(5)
        val prefs = ctx.getSharedPreferences("condition_history_pref", Context.MODE_PRIVATE)
        prefs.edit().putString(PREF_KEY, updated.joinToString(",")).apply()
    }
}
