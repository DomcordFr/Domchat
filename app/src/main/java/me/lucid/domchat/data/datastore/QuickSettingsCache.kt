package me.lucid.domchat.data.datastore

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlin.uuid.Uuid

/**
 * Quick settings cache using SharedPreferences for synchronous initial load.
 * This caches key settings values so the app can show the correct UI immediately
 * on startup without waiting for DataStore to load.
 */
class QuickSettingsCache(context: Context) {
    
    companion object {
        private const val PREFS_NAME = "quick_settings_cache"
        
        // Cache keys
        private const val KEY_ASSISTANT_ID = "cached_assistant_id"
        private const val KEY_NEW_CHAT_HEADER_STYLE = "cached_new_chat_header"
        private const val KEY_NEW_CHAT_CONTENT_STYLE = "cached_new_chat_content"
        private const val KEY_DISPLAY_SETTING_JSON = "cached_display_setting_json"
        private const val KEY_HAS_CACHED_VALUES = "has_cached_values"
    }
    
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    
    /**
     * Check if we have cached values available
     */
    val hasCachedValues: Boolean
        get() = prefs.getBoolean(KEY_HAS_CACHED_VALUES, false)
    
    /**
     * Get cached assistant ID, or null if not cached
     */
    val assistantId: Uuid?
        get() = prefs.getString(KEY_ASSISTANT_ID, null)?.let { 
            try { Uuid.parse(it) } catch (e: Exception) { null }
        }
    
    /**
     * Get cached new chat header style, or null if not cached
     */
    val newChatHeaderStyle: NewChatHeaderStyle?
        get() = prefs.getString(KEY_NEW_CHAT_HEADER_STYLE, null)?.let {
            try { NewChatHeaderStyle.valueOf(it) } catch (e: Exception) { null }
        }
    
    /**
     * Get cached new chat content style, or null if not cached
     */
    val newChatContentStyle: NewChatContentStyle?
        get() = prefs.getString(KEY_NEW_CHAT_CONTENT_STYLE, null)?.let {
            try { NewChatContentStyle.valueOf(it) } catch (e: Exception) { null }
        }
    
    @Volatile
    private var lastCachedAssistantId: kotlin.uuid.Uuid? = null
    @Volatile
    private var lastCachedDisplaySetting: DisplaySetting? = null

    /**
     * Update the cache with current settings values.
     * Call this whenever settings are updated.
     */
    fun updateCache(settings: Settings) {
        if (settings.init) return // Don't cache dummy settings
        // Strip heavy prompt presets and regex packs (e.g. Vexa ~680 KB+) from the synchronous
        // SharedPreferences cold-start cache so frame-1 UI appearance loads instantly without XML bloat.
        val lightweightDisplay = settings.displaySetting.copy(
            chatPresets = emptyList(),
            globalRegexes = emptyList(),
            promptPresets = emptyList(),
        )
        val assistantChanged = lastCachedAssistantId != settings.assistantId
        val displayChanged = lastCachedDisplaySetting != lightweightDisplay
        if (!assistantChanged && !displayChanged) return
        lastCachedAssistantId = settings.assistantId
        lastCachedDisplaySetting = lightweightDisplay

        prefs.edit {
            if (assistantChanged) {
                putString(KEY_ASSISTANT_ID, settings.assistantId.toString())
            }
            if (displayChanged) {
                putString(KEY_NEW_CHAT_HEADER_STYLE, lightweightDisplay.newChatHeaderStyle.name)
                putString(KEY_NEW_CHAT_CONTENT_STYLE, lightweightDisplay.newChatContentStyle.name)
                putString(KEY_DISPLAY_SETTING_JSON, me.lucid.domchat.utils.JsonInstant.encodeToString(lightweightDisplay))
            }
            putBoolean(KEY_HAS_CACHED_VALUES, true)
        }
    }
    
    fun resetAssistantToDefault() {
        lastCachedAssistantId = DEFAULT_ASSISTANT_ID
        prefs.edit {
            putString(KEY_ASSISTANT_ID, DEFAULT_ASSISTANT_ID.toString())
        }
    }

    /**
     * Create a Settings object with cached values merged into defaults.
     * This provides a better initial state than dummy() while DataStore loads.
     */
    fun createCachedSettings(): Settings {
        val cachedAssistantId = assistantId ?: DEFAULT_ASSISTANT_ID
        val cachedHeaderStyle = newChatHeaderStyle ?: NewChatHeaderStyle.GREETING
        val cachedContentStyle = newChatContentStyle ?: NewChatContentStyle.ACTIONS
        val cachedDisplaySetting = prefs.getString(KEY_DISPLAY_SETTING_JSON, null)?.let {
            runCatching { me.lucid.domchat.utils.JsonInstant.decodeFromString<DisplaySetting>(it) }.getOrNull()
        } ?: DisplaySetting(
            newChatHeaderStyle = cachedHeaderStyle,
            newChatContentStyle = cachedContentStyle
        )
        
        return Settings(
            init = true, // Still marked as init so updates don't save it
            assistantId = cachedAssistantId,
            displaySetting = cachedDisplaySetting
        )
    }
}
