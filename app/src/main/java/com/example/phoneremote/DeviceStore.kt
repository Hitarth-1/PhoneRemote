package com.example.phoneremote

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ShortcutItem(
    val id: String,
    val group: String,
    val label: String,
    val keyCode: Int,
    val modifiers: Int
)

class DeviceStore(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("phone_remote_store", Context.MODE_PRIVATE)

    fun getLastAddress(): String? = prefs.getString("last_address", null)
    fun setLastAddress(address: String?) {
        prefs.edit().apply {
            if (address == null) remove("last_address") else putString("last_address", address)
        }.apply()
    }

    fun getFavouriteAddress(): String? = prefs.getString("fav_address", null)
    fun setFavouriteAddress(address: String?) {
        prefs.edit().apply {
            if (address == null) remove("fav_address") else putString("fav_address", address)
        }.apply()
    }

    fun getCustomNames(): Map<String, String> {
        val raw = prefs.getString("custom_names", null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                obj.keys().forEach { k -> put(k, obj.getString(k)) }
            }
        }.getOrDefault(emptyMap())
    }

    fun setCustomName(address: String, name: String) {
        val map = getCustomNames().toMutableMap()
        val trimmed = name.trim()
        if (trimmed.isEmpty()) map.remove(address) else map[address] = trimmed
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString("custom_names", obj.toString()).apply()
    }

    fun getRemovedAddresses(): Set<String> =
        prefs.getStringSet("removed_addresses", emptySet())?.toSet() ?: emptySet()

    fun setRemovedAddresses(set: Set<String>) {
        prefs.edit().putStringSet("removed_addresses", set).apply()
    }

    fun isAutoConnect(): Boolean = prefs.getBoolean("auto_connect", true)
    fun setAutoConnect(enabled: Boolean) {
        prefs.edit().putBoolean("auto_connect", enabled).apply()
    }

    fun isHapticsEnabled(): Boolean = prefs.getBoolean("haptics", true)
    fun setHapticsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("haptics", enabled).apply()
    }

    fun isVolumeSlideEnabled(): Boolean = prefs.getBoolean("volume_slide", true)
    fun setVolumeSlideEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("volume_slide", enabled).apply()
    }

    fun getShortcuts(): List<ShortcutItem> {
        val raw = prefs.getString("shortcuts_v1", null) ?: return defaultShortcuts()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                ShortcutItem(
                    id = o.getString("id"),
                    group = o.getString("group"),
                    label = o.getString("label"),
                    keyCode = o.getInt("keyCode"),
                    modifiers = o.getInt("modifiers")
                )
            }
        }.getOrElse { defaultShortcuts() }
    }

    fun saveShortcuts(items: List<ShortcutItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("group", item.group)
                put("label", item.label)
                put("keyCode", item.keyCode)
                put("modifiers", item.modifiers)
            })
        }
        prefs.edit().putString("shortcuts_v1", arr.toString()).apply()
    }

    fun defaultShortcuts(): List<ShortcutItem> = listOf(
        // Editing
        ShortcutItem("ed_c", "Editing", "Ctrl+C", 0x06, 1),
        ShortcutItem("ed_v", "Editing", "Ctrl+V", 0x19, 1),
        ShortcutItem("ed_x", "Editing", "Ctrl+X", 0x1B, 1),
        ShortcutItem("ed_z", "Editing", "Ctrl+Z", 0x1D, 1),
        ShortcutItem("ed_y", "Editing", "Ctrl+Y", 0x1C, 1),
        ShortcutItem("ed_a", "Editing", "Ctrl+A", 0x04, 1),
        // Files and tabs
        ShortcutItem("ft_s", "Files & Tabs", "Ctrl+S", 0x16, 1),
        ShortcutItem("ft_f", "Files & Tabs", "Ctrl+F", 0x09, 1),
        ShortcutItem("ft_p", "Files & Tabs", "Ctrl+P", 0x13, 1),
        ShortcutItem("ft_n", "Files & Tabs", "Ctrl+N", 0x11, 1),
        ShortcutItem("ft_t", "Files & Tabs", "Ctrl+T", 0x17, 1),
        ShortcutItem("ft_w", "Files & Tabs", "Ctrl+W", 0x1A, 1),
        // Windows
        ShortcutItem("wn_tab", "Windows", "Alt+Tab", 0x2B, 4),
        ShortcutItem("wn_f4", "Windows", "Alt+F4", 0x3D, 4),
        ShortcutItem("wn_d", "Windows", "Win+D", 0x07, 8),
        ShortcutItem("wn_e", "Windows", "Win+E", 0x08, 8),
        ShortcutItem("wn_l", "Windows", "Win+L", 0x0F, 8),
        // Tools
        ShortcutItem("tl_v", "Tools", "Win+V", 0x19, 8),
        ShortcutItem("tl_ss", "Tools", "Win+Shift+S", 0x16, 10),
        ShortcutItem("tl_tm", "Tools", "Ctrl+Shift+Esc", 0x29, 3)
    )
}
