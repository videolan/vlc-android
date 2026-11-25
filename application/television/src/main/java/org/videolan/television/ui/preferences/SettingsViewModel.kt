/*
 * ************************************************************************
 *  SettingsViewModel.kt
 * *************************************************************************
 * Copyright © 2026 VLC authors and VideoLAN
 * Author: Nicolas POMEPUY
 * This program is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program; if not, write to the Free Software
 * Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston MA 02110-1301, USA.
 * **************************************************************************
 *
 *
 */

package org.videolan.television.ui.preferences

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Color
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import org.videolan.medialibrary.Tools
import org.videolan.medialibrary.interfaces.Medialibrary
import org.videolan.resources.AppContextProvider
import org.videolan.resources.REMOTE_ACCESS_ONBOARDING
import org.videolan.resources.VLCInstance
import org.videolan.resources.util.restartRemoteAccess
import org.videolan.resources.util.startRemoteAccess
import org.videolan.resources.util.stopRemoteAccess
import org.videolan.television.di.LocalizedContext
import org.videolan.television.ui.COLOR_PICKER_SELECTED_COLOR
import org.videolan.television.ui.COLOR_PICKER_TITLE
import org.videolan.television.ui.ColorPickerActivity
import org.videolan.tools.*
import org.videolan.tools.LocaleUtils.getLocales
import org.videolan.tools.Settings.isPinCodeSet
import org.videolan.vlc.BuildConfig
import org.videolan.vlc.R
import org.videolan.vlc.gui.PinCodeActivity
import org.videolan.vlc.gui.PinCodeReason
import org.videolan.vlc.gui.dialogs.ConfirmPreferenceChangeDialog
import org.videolan.vlc.gui.dialogs.FeatureFlagWarningDialog
import org.videolan.vlc.gui.dialogs.FeatureTouchOnlyWarningDialog
import org.videolan.vlc.gui.helpers.restartMediaPlayer
import org.videolan.vlc.gui.preferences.PreferenceVisibilityManager
import org.videolan.vlc.gui.preferences.search.PreferenceItem
import org.videolan.vlc.gui.preferences.search.PreferenceParser
import org.videolan.vlc.util.FeatureFlagManager
import org.videolan.vlc.util.LocaleUtil
import org.videolan.vlc.util.TextUtils
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import javax.inject.Inject

/**
 * ViewModel for managing TV settings state and logic.
 *
 * This ViewModel serves as the central point for managing the list of available settings categories
 * and items, handling their visibility based on device capabilities and TV-specific rules,
 * and persisting changes to [SharedPreferences].
 *
 * @param application The application context.
 * @param localizedContext Localized context for strings.
 * @param settings SharedPreferences instance.
 * @param actionHandler Handler for complex setting actions.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    application: Application,
    @LocalizedContext private val localizedContext: Context,
    private val settings: SharedPreferences,
    private val actionHandler: SettingsActionHandler
) : AndroidViewModel(application), SettingsProvider {

    /**
     * Internal flow containing all possible categories and their items.
     */
    private val _allCategories = MutableStateFlow<List<SettingCategory>>(emptyList())

    /**
     * Internal flow of filtered categories based on their visibility.
     */
    private val _categories = MutableStateFlow<List<SettingCategory>>(emptyList())

    /**
     * Public flow of filtered categories that should be displayed in the UI.
     */
    override val categories: StateFlow<List<SettingCategory>> = _categories.asStateFlow()

    /**
     * Incremented on every preference change, wherever it comes from (dialogs, presets, other screens).
     * The [SharedPreferences] stay the single source of truth: the getters read this version through
     * [readPrefs] so that Compose recomposes them when a preference changes.
     */
    private var prefsVersion by mutableIntStateOf(0)

    // Kept in a field: SharedPreferences only keeps a weak reference to its listeners
    private val prefsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        prefsVersion++
        // The visibility of some settings depends on other ones
        refreshCategories()
    }

    /**
     * Internal flow of the currently selected category.
     */
    private val _selectedCategory = MutableStateFlow<SettingCategory?>(null)

    /**
     * Public flow of the currently selected category for the UI to observe.
     */
    override val selectedCategory: StateFlow<SettingCategory?> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    override val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _pendingFocusKey = MutableStateFlow<String?>(null)
    override val pendingFocusKey: StateFlow<String?> = _pendingFocusKey.asStateFlow()

    /**
     * Map of preference keys to their default boolean values.
     * Used to resolve dependencies when the value is not yet in SharedPreferences.
     */
    private val defaultBooleanValues = mutableMapOf<String, Boolean>()

    /**
     * Cache for all searchable settings items.
     */
    private var allPreferenceItems: List<PreferenceItem> = emptyList()

    /**
     * Reactive search results based on the current query.
     * Only the preferences shown in the TV settings are returned: the others can't be opened.
     * Computed off the main thread as the first search parses all the preference files.
     */
    override val searchResults: StateFlow<List<PreferenceItem>> = _searchQuery
        .combine(_categories) { query, categories ->
            if (query.length < 2) emptyList()
            else {
                if (allPreferenceItems.isEmpty()) {
                    allPreferenceItems = PreferenceParser.parsePreferences(localizedContext)
                }
                val tvKeys = categories.flatMap { category -> category.items.map { it.key } }.toSet()
                allPreferenceItems.filter {
                    it.key in tvKeys && (it.title.contains(query, ignoreCase = true) ||
                    it.summary.contains(query, ignoreCase = true))
                }
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    override fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    /**
     * Opens the settings at [extraEndPoint]: a preference XML (its category), a category key,
     * a preference key or a search result (its category, focusing the preference).
     *
     * The target is kept as state (selected category + [pendingFocusKey]) so that it's applied
     * whenever the screen is composed.
     */
    override fun init(extraEndPoint: Any?) {
        if (extraEndPoint == null) return
        val categories = _categories.value
        val targetKey = when (extraEndPoint) {
            is String -> extraEndPoint
            is PreferenceItem -> extraEndPoint.key
            else -> null
        }
        val categoryTitle = when (extraEndPoint) {
            R.xml.preferences_remote_access, "remote_access_category" -> R.string.remote_access
            R.xml.preferences_video -> R.string.video_prefs_category
            R.xml.preferences_audio -> R.string.audio_prefs_category
            R.xml.preferences_subtitles -> R.string.subtitles_prefs_category
            R.xml.preferences_ui -> R.string.interface_prefs_screen
            else -> null
        }
        val category = categoryTitle?.let { title -> categories.find { it.title == title } }
            ?: targetKey?.let { key -> categories.find { category -> category.items.any { it.key == key } } }
            ?: return
        // Only wait for a focus that can happen: the sidebar ignores the selections while a key is pending
        val canFocus = category.items.any { it.key == targetKey && it !is SettingItem.Header && isEnabled(it) }
        _pendingFocusKey.value = if (canFocus) targetKey else null
        selectCategory(category)
    }

    override fun consumeFocusKey() {
        _pendingFocusKey.value = null
    }

    init {
        // Load settings from factory
        val initialSettings = SettingsFactory.createSettings(localizedContext)
        
        // Populate dynamic lists
        val populatedSettings = populateDynamicSettings(initialSettings)
        
        setCategories(populatedSettings)
        settings.registerOnSharedPreferenceChangeListener(prefsListener)
    }

    override fun onCleared() {
        settings.unregisterOnSharedPreferenceChangeListener(prefsListener)
        super.onCleared()
    }

    /**
     * Reads the preferences, registering a read of [prefsVersion] so that the Compose callers
     * are recomposed when a preference changes.
     */
    private inline fun <T> readPrefs(read: SharedPreferences.() -> T): T {
        if (prefsVersion < 0) error("Invalid preferences version")
        return settings.read()
    }

    /**
     * Populates settings that require dynamic content (like language lists).
     *
     * @param categories The list of categories to populate.
     * @return A new list of categories with populated dynamic content.
     */
    private fun populateDynamicSettings(categories: List<SettingCategory>): List<SettingCategory> {
        val application = getApplication<Application>()
        
        val audioLocalePair = LocaleUtils.getLocalesUsedInProject(
            BuildConfig.TRANSLATION_ARRAY,
            localizedContext.getString(R.string.no_track_preference),
            application.getLocales()
        )

        val uiLocalePair = LocaleUtils.getLocalesUsedInProject(
            BuildConfig.TRANSLATION_ARRAY,
            localizedContext.getString(R.string.device_default)
        )

        return categories.map { category ->
            category.copy(
                items = category.items.map { item ->
                    when {
                        item is SettingItem.Options && item.key == KEY_AUDIO_PREFERRED_LANGUAGE -> {
                        SettingItem.Options(
                            key = item.key,
                            title = item.title,
                            summary = item.summary,
                            icon = item.icon,
                            entries = audioLocalePair.localeEntries.toList(),
                            entryValues = audioLocalePair.localeEntryValues.toList(),
                            defaultValue = item.defaultValue
                        )
                    }
                    item is SettingItem.Options && item.key == KEY_SUBTITLE_PREFERRED_LANGUAGE -> {
                        SettingItem.Options(
                            key = item.key,
                            title = item.title,
                            summary = item.summary,
                            icon = item.icon,
                            entries = audioLocalePair.localeEntries.toList(), // Same logic for subtitles
                            entryValues = audioLocalePair.localeEntryValues.toList(),
                            defaultValue = item.defaultValue
                        )
                    }
                    item is SettingItem.Options && item.key == KEY_SET_LOCALE -> {
                        SettingItem.Options(
                            key = item.key,
                            title = item.title,
                            summary = item.summary,
                            icon = item.icon,
                            entries = uiLocalePair.localeEntries.toList(),
                            entryValues = uiLocalePair.localeEntryValues.toList(),
                            defaultValue = item.defaultValue
                        )
                    }
                    else -> item
                }
            })
        }
    }

    /**
     * Refreshes the list of categories and items based on their visibility.
     *
     * Items are filtered using [PreferenceVisibilityManager.isPreferenceVisible].
     * Categories with no visible items are also filtered out.
     * If the current selection becomes invalid, it is reset to the first available category.
     */
    fun refreshCategories() {
        val filtered = _allCategories.value.map { category ->
            val visibleItems = category.items.filter { item ->
                // Headers don't have visibility rules themselves, they depend on items under them
                if (item is SettingItem.Header) true
                else PreferenceVisibilityManager.isPreferenceVisible(item.key, settings, true)
            }
            
            // Further filter to remove headers that have no visible items following them 
            // until the next header or the end of the list.
            val cleanedItems = mutableListOf<SettingItem>()
            var lastHeader: SettingItem.Header? = null
            
            for (item in visibleItems) {
                if (item is SettingItem.Header) {
                    lastHeader = item
                } else {
                    // We found a non-header item, so if we had a pending header, add it now
                    lastHeader?.let {
                        cleanedItems.add(it)
                        lastHeader = null
                    }
                    cleanedItems.add(item)
                }
            }
            
            category.copy(items = cleanedItems)
        }.filter { category ->
            // Category is visible only if it has at least one actual setting (non-header)
            // Or if it is the Search category (which has no items in the list)
            (category.title == R.string.search) || category.items.any { it !is SettingItem.Header }
        }
        
        _categories.value = filtered
        val currentSelection = _selectedCategory.value
        if (currentSelection == null || !filtered.any { it.title == currentSelection.title }) {
            // Default selection: General (not Search)
            val defaultCategory = filtered.find { it.title == R.string.general } ?: filtered.firstOrNull()
            defaultCategory?.let { selectCategory(it) }
        } else {
            // Update the selected category if items within it changed
            val updatedSelection = filtered.first { it.title == currentSelection.title }
            _selectedCategory.value = updatedSelection
        }
    }

    /**
     * Sets the list of available categories and triggers a visibility refresh.
     *
     * @param categories The list of [SettingCategory] to manage.
     */
    fun setCategories(categories: List<SettingCategory>) {
        _allCategories.value = categories
        
        // Build the default values map for boolean dependencies
        defaultBooleanValues.clear()
        categories.forEach { category ->
            category.items.forEach { item ->
                if (item is SettingItem.Toggle) {
                    defaultBooleanValues[item.getEffectiveKey()] = item.defaultValue
                }
            }
        }

        refreshCategories()
    }

    /**
     * Updates the currently selected category.
     *
     * @param category The [SettingCategory] that has been selected.
     */
    override fun selectCategory(category: SettingCategory) {
        _selectedCategory.value = category
    }

    /**
     * Called when the detail pane (second pane) receives focus.
     * Triggers side effects like the remote access onboarding.
     */
    override fun onDetailFocused(context: Context) {
        val category = _selectedCategory.value ?: return
        
        when (category.title) {
            R.string.remote_access -> {
                if (!settings.getBoolean(REMOTE_ACCESS_ONBOARDING, false)) {
                    settings.edit { putBoolean(REMOTE_ACCESS_ONBOARDING, true) }
                    val intent = Intent(Intent.ACTION_VIEW).apply {
                        setClassName(context, REMOTE_ACCESS_ONBOARDING)
                        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
            }
            R.string.parental_control -> {
                if (!context.isPinCodeSet()) {
                    val intent = PinCodeActivity.getIntent(context, PinCodeReason.FIRST_CREATION)
                    if (context !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                }
            }
        }
    }

    /**
     * Updates a boolean setting in [SharedPreferences].
     *
     * Triggers [refreshCategories] after the update, as some settings changes
     * may affect the visibility of other settings.
     *
     * @param context The context used for activity side effects.
     * @param item The toggle setting item.
     * @param value The new boolean value.
     */
    override fun updateBooleanSetting(context: Context, item: SettingItem.Toggle, value: Boolean) {
        val key = item.getEffectiveKey()

        // Optional features with a warning are only enabled once the warning is accepted
        FeatureFlagManager.getByKey(key)?.let { flag ->
            if (value && flag.warning != null) {
                (context as? FragmentActivity)?.let { activity ->
                    FeatureFlagWarningDialog.newInstance(flag) {
                        settings.edit { putBoolean(key, true) }
                        refreshCategories()
                    }.show(activity.supportFragmentManager, FeatureFlagWarningDialog::class.simpleName)
                }
                return
            }
        }

        // Side effects for boolean settings
        when (item.key) {
            PREF_TV_UI -> {
                if (!value && Settings.device.isTv) {
                    (context as? FragmentActivity)?.let { activity ->
                        val dialog = FeatureTouchOnlyWarningDialog.newInstance {
                            Settings.tvUI = false
                            settings.edit { putBoolean(PREF_TV_UI, false) }
                            (context as? PreferencesActivity)?.setRestartApp()
                            refreshCategories()
                        }
                        dialog.show(activity.supportFragmentManager, FeatureTouchOnlyWarningDialog::class.simpleName)
                    }
                    return
                }
                Settings.tvUI = value
                settings.edit { putBoolean(key, value) }
                (context as? PreferencesActivity)?.setRestartApp()
            }
            KEY_INCOGNITO -> {
                Settings.incognitoMode = value
                settings.edit { putBoolean(key, value) }
            }
            TV_FOLDERS_FIRST -> {
                Settings.tvFoldersFirst = value
                settings.edit { putBoolean(key, value) }
            }
            BROWSER_SHOW_HIDDEN_FILES -> {
                Settings.showHiddenFiles = value
                settings.edit { putBoolean(key, value) }
            }
            SHOW_VIDEO_THUMBNAILS -> {
                Settings.showVideoThumbs = value
                settings.edit { putBoolean(key, value) }
                (context as? PreferencesActivity)?.setRestart()
            }
            KEY_SHOW_HEADERS -> {
                Settings.showHeaders = value
                settings.edit { putBoolean(key, value) }
                (context as? PreferencesActivity)?.setRestart()
            }
            KEY_SUBTITLES_BACKGROUND, KEY_SUBTITLES_SHADOW, KEY_SUBTITLES_OUTLINE, KEY_ENABLE_FRAME_SKIP,
            KEY_SUBTITLES_AUTOLOAD, KEY_AUDIO_REPLAY_GAIN_ENABLE, KEY_AUDIO_REPLAY_GAIN_PEAK_PROTECTION,
            KEY_ENABLE_VERBOSE_MODE, KEY_SUBTITLES_BOLD, KEY_ENABLE_TIME_STRETCHING_AUDIO -> {
                settings.edit { putBoolean(key, value) }
                viewModelScope.launch { restartLibVLC() }
            }
            KEY_QUICK_PLAY -> {
                settings.edit { putBoolean(key, value) }
                if (!value) {
                    settings.edit { putBoolean(KEY_QUICK_PLAY_DEFAULT, false) }
                }
            }
            KEY_PREFER_SMBV1 -> {
                settings.edit { putBoolean(key, value) }
                viewModelScope.launch { VLCInstance.restart() }
            }
            KEY_ENABLE_REMOTE_ACCESS -> {
                settings.edit { putBoolean(key, value) }
                Settings.remoteAccessEnabled.postValue(value)
                if (value) context.startRemoteAccess() else context.stopRemoteAccess()
            }
            REMOTE_ACCESS_NETWORK_BROWSER_CONTENT -> {
                settings.edit { putBoolean(key, value) }
                context.restartRemoteAccess()
            }
            KEY_SAFE_MODE -> {
                settings.edit { putBoolean(key, value) }
                Settings.safeMode = value && getApplication<Application>().isPinCodeSet()
            }
            KEY_MEDIA_SEEN -> {
                settings.edit { putBoolean(key, value) }
                (context as? PreferencesActivity)?.setRestart()
            }
            PLAYBACK_HISTORY -> {
                settings.edit { putBoolean(key, value) }
                if (!value) Medialibrary.getInstance().clearHistory(Medialibrary.HISTORY_TYPE_GLOBAL)
                else {
                    // The resume settings can't be changed while the history is enabled: they are enabled
                    settings.edit {
                        putBoolean(AUDIO_RESUME_PLAYBACK, true)
                        putBoolean(VIDEO_RESUME_PLAYBACK, true)
                    }
                }
            }
            AUDIO_RESUME_PLAYBACK -> {
                if (!value) {
                    // Disabling it loses the saved audio play queue: ask first
                    (context as? FragmentActivity)?.let { activity ->
                        val dialog = ConfirmPreferenceChangeDialog.newInstance(
                            AUDIO_RESUME_PLAYBACK,
                            activity.getString(R.string.audio_resume_playback_title),
                            activity.getString(R.string.audio_resume_playback_warning)
                        )
                        dialog.setListener {
                            settings.edit {
                                putBoolean(key, false)
                                remove(KEY_AUDIO_LAST_PLAYLIST)
                                remove(KEY_MEDIA_LAST_PLAYLIST_RESUME)
                                remove(KEY_CURRENT_AUDIO_RESUME_TITLE)
                                remove(KEY_CURRENT_AUDIO_RESUME_ARTIST)
                                remove(KEY_CURRENT_AUDIO_RESUME_THUMB)
                                remove(KEY_CURRENT_AUDIO)
                                remove(KEY_CURRENT_MEDIA)
                                remove(KEY_CURRENT_MEDIA_RESUME)
                            }
                            (context as? PreferencesActivity)?.setRestart()
                            refreshCategories()
                        }
                        dialog.show(activity.supportFragmentManager, ConfirmPreferenceChangeDialog::class.simpleName)
                    }
                    return
                }
                settings.edit { putBoolean(key, true) }
            }
            VIDEO_RESUME_PLAYBACK -> {
                settings.edit {
                    putBoolean(key, value)
                    remove(KEY_MEDIA_LAST_PLAYLIST)
                    remove(KEY_MEDIA_LAST_PLAYLIST_RESUME)
                    remove(KEY_CURRENT_MEDIA_RESUME)
                    remove(KEY_CURRENT_MEDIA)
                }
                (context as? PreferencesActivity)?.setRestart()
            }
            KEY_AUDIO_SHOW_TRACK_NUMBERS -> {
                Settings.audioShowTrackNumbers.postValue(value)
                settings.edit { putBoolean(key, value) }
            }
            else -> {
                settings.edit { putBoolean(key, value) }
            }
        }

        Settings.onAudioControlsChanged()
        refreshCategories()
    }

    /**
     * Updates an integer setting (like sliders) in [SharedPreferences].
     */
    override fun updateIntSetting(item: SettingItem.Slider, value: Int) {
        val key = item.getEffectiveKey()
        settings.edit { putInt(key, value) }

        // Handle side effects
        when (item.key) {
            KEY_SUBTITLES_COLOR_OPACITY, KEY_SUBTITLES_BACKGROUND_COLOR_OPACITY,
            KEY_SUBTITLES_SHADOW_COLOR_OPACITY, KEY_SUBTITLES_OUTLINE_COLOR_OPACITY -> {
                viewModelScope.launch { restartLibVLC() }
            }
            KEY_AUDIO_JUMP_DELAY -> {
                Settings.audioJumpDelay = value
            }
            KEY_AUDIO_LONG_JUMP_DELAY -> {
                Settings.audioLongJumpDelay = value
            }
        }

        Settings.onAudioControlsChanged()
        refreshCategories()
    }

    /**
     * Updates a set of string settings in [SharedPreferences].
     *
     * @param item The multi-options setting item.
     * @param value The new set of string values.
     */
    override fun updateStringSetSetting(item: SettingItem.MultiOptions, value: Set<String>) {
        val key = item.getEffectiveKey()
        settings.edit { putStringSet(key, value) }
        refreshCategories()
    }

    /**
     * Updates a string setting in [SharedPreferences].
     *
     * @param context The context used for activity side effects.
     * @param item The setting item.
     * @param value The new string value.
     */
    override fun updateStringSetting(context: Context, item: SettingItem, value: String) {
        if (item.key == "network_caching") {
            val clamped = clampNetworkCaching(context, value)
            if (clamped != value) return updateStringSetting(context, item, clamped)
        }
        if (item.key == DAV1D_THREAD_NUMBER) {
            val threads = sanitizeDav1dThreads(context, value)
            if (threads != value) return updateStringSetting(context, item, threads)
        }
        if (item.key == KEY_AUDIO_REPLAY_GAIN_PREAMP || item.key == KEY_AUDIO_REPLAY_GAIN_DEFAULT) {
            val gain = normalizeReplayGain(value, if (item.key == KEY_AUDIO_REPLAY_GAIN_DEFAULT) "-7.0" else "0.0")
            if (gain != value) return updateStringSetting(context, item, gain)
        }
        val key = item.getEffectiveKey()

        // Handle specialized storage types based on SettingType
        when (item.type) {
            SettingType.INT -> {
                val intValue = value.toIntOrNull() ?: 0
                settings.edit { putInt(key, intValue) }
            }
            SettingType.LONG -> {
                val longValue = value.toLongOrNull() ?: 0L
                settings.edit { putLong(key, longValue) }
            }
            SettingType.BOOLEAN -> {
                val boolValue = value.toBoolean()
                settings.edit { putBoolean(key, boolValue) }
            }
            else -> {
                settings.edit { putString(key, value) }
            }
        }

        // Handle side effects based on UI key
        when (item.key) {
            KEY_PREFERRED_RESOLUTION, KEY_AUDIO_PREFERRED_LANGUAGE,
            KEY_SUBTITLE_PREFERRED_LANGUAGE, KEY_SUBTITLE_TEXT_ENCODING,
            KEY_SUBTITLES_SIZE, KEY_OPENGL, KEY_DEBLOCKING,
            KEY_AUDIO_REPLAY_GAIN_MODE, KEY_AUDIO_REPLAY_GAIN_PREAMP, KEY_AUDIO_REPLAY_GAIN_DEFAULT,
            KEY_HARDWARE_ACCELERATION, KEY_SUBTITLES_OUTLINE_SIZE,
            KEY_SUBTITLES_COLOR_OPACITY, KEY_SUBTITLES_BACKGROUND_COLOR_OPACITY,
            KEY_SUBTITLES_SHADOW_COLOR_OPACITY, KEY_SUBTITLES_OUTLINE_COLOR_OPACITY,
            DAV1D_THREAD_NUMBER, HTTP_USER_AGENT -> {
                viewModelScope.launch { restartLibVLC() }
            }
            "network_caching" -> {
                // Also keep the text value shown by the phone settings, like the old preference screens
                settings.edit { putString("network_caching", value) }
                viewModelScope.launch { restartLibVLC() }
            }
            KEY_AOUT -> {
                // This audio output doesn't support the digital output
                if (value == "2") {
                    settings.edit { putBoolean(KEY_AUDIO_DIGITAL_OUTPUT, false) }
                }
                viewModelScope.launch { restartLibVLC() }
            }
            KEY_ACTION_SUBTITLES_PRESETS -> applySubtitlePreset(value)
            KEY_APP_THEME -> (context as? PreferencesActivity)?.setRestartApp()
            KEY_SET_LOCALE -> {
                AppContextProvider.setLocale(value)
                (context as? PreferencesActivity)?.setRestartApp()
            }
            SCREEN_ORIENTATION -> (context as? Activity)?.requestedOrientation = value.toInt()
            KEY_CUSTOM_LIBVLC_OPTIONS -> {
                viewModelScope.launch {
                    try {
                        restartLibVLC()
                    } catch (e: IllegalStateException) {
                        // LibVLC can't start with these options: reset them so that playback keeps working
                        Log.e("SettingsViewModel", "Invalid custom options", e)
                        Toast.makeText(context, R.string.custom_libvlc_options_invalid, Toast.LENGTH_LONG).show()
                        settings.edit { putString(key, "") }
                        refreshCategories()
                        restartLibVLC()
                    }
                }
            }
        }
        
        refreshCategories()
    }

    /**
     * Keeps the network caching in [0, 60000] ms, warning the user when the value is changed.
     */
    private fun clampNetworkCaching(context: Context, value: String): String {
        val parsed = value.toIntOrNull()
        val clamped = parsed?.coerceIn(0, 60000) ?: 0
        if (parsed != clamped) Toast.makeText(context, R.string.network_caching_popup, Toast.LENGTH_SHORT).show()
        return clamped.toString()
    }

    /**
     * Keeps the dav1d thread number empty (automatic) or a positive integer, warning the user and
     * resetting it otherwise.
     */
    private fun sanitizeDav1dThreads(context: Context, value: String): String {
        val threads = value.trim()
        if (threads.isEmpty()) return threads
        val valid = threads.all { it in '0'..'9' } && (threads.toIntOrNull() ?: 0) >= 1
        if (valid) return threads
        Toast.makeText(context, R.string.dav1d_thread_number_invalid, Toast.LENGTH_SHORT).show()
        return ""
    }

    /**
     * Updates a color setting by its key.
     *
     * Used mainly for [onActivityResult] where only the key/request code is known.
     */
    override fun updateColorSetting(key: String, value: Int) {
        val item = _allCategories.value.flatMap { it.items }.filterIsInstance<SettingItem.Color>().firstOrNull { it.key == key }
        if (item != null) {
            updateColorSetting(item, value)
        } else {
            // Fallback if item not found in categories
            settings.edit { putInt(key, value) }
            viewModelScope.launch { restartLibVLC() }
            refreshCategories()
        }
    }

    /**
     * Updates a color setting.
     *
     * @param item The color setting item.
     * @param value The new color value as an ARGB integer.
     */
    override fun updateColorSetting(item: SettingItem.Color, value: Int) {
        val key = item.getEffectiveKey()
        settings.edit { putInt(key, value) }
        viewModelScope.launch { restartLibVLC() }
        refreshCategories()
    }

    /**
     * Applies a subtitle preset.
     */
    private fun applySubtitlePreset(preset: String) {
        val application = getApplication<Application>()
        settings.edit {
            // Reset to defaults first
            putString(KEY_SUBTITLES_SIZE, "16")
            putBoolean(KEY_SUBTITLES_BOLD, false)
            putInt(KEY_SUBTITLES_COLOR, ContextCompat.getColor(application, R.color.white))
            putInt(KEY_SUBTITLES_COLOR_OPACITY, 255)
            putBoolean(KEY_SUBTITLES_BACKGROUND, false)
            putInt(KEY_SUBTITLES_BACKGROUND_COLOR, ContextCompat.getColor(application, R.color.black))
            putInt(KEY_SUBTITLES_BACKGROUND_COLOR_OPACITY, 255)
            putBoolean(KEY_SUBTITLES_SHADOW, true)
            putInt(KEY_SUBTITLES_SHADOW_COLOR, ContextCompat.getColor(application, R.color.black))
            putInt(KEY_SUBTITLES_SHADOW_COLOR_OPACITY, 128)
            putBoolean(KEY_SUBTITLES_OUTLINE, true)
            putInt(KEY_SUBTITLES_OUTLINE_COLOR, ContextCompat.getColor(application, R.color.black))
            putInt(KEY_SUBTITLES_OUTLINE_COLOR_OPACITY, 255)

            when (preset) {
                "1" -> putString(KEY_SUBTITLES_SIZE, "13")
                "2" -> {
                    putString(KEY_SUBTITLES_SIZE, "10")
                    putBoolean(KEY_SUBTITLES_BACKGROUND, true)
                    putInt(KEY_SUBTITLES_BACKGROUND_COLOR_OPACITY, 255)
                    putBoolean(KEY_SUBTITLES_SHADOW, false)
                    putBoolean(KEY_SUBTITLES_OUTLINE, false)
                }
                "3" -> {
                    putBoolean(KEY_SUBTITLES_BACKGROUND, true)
                    putInt(KEY_SUBTITLES_BACKGROUND_COLOR_OPACITY, 128)
                    putBoolean(KEY_SUBTITLES_SHADOW, false)
                }
                "4" -> putInt(KEY_SUBTITLES_COLOR, Color.YELLOW)
                "5" -> {
                    putInt(KEY_SUBTITLES_COLOR, Color.YELLOW)
                    putBoolean(KEY_SUBTITLES_BACKGROUND, true)
                    putInt(KEY_SUBTITLES_BACKGROUND_COLOR_OPACITY, 128)
                    putBoolean(KEY_SUBTITLES_SHADOW, false)
                }
            }
        }
        viewModelScope.launch { restartLibVLC() }
    }

    /**
     * Restarts LibVLC and the media player.
     */
    private suspend fun restartLibVLC() {
        VLCInstance.restart()
        restartMediaPlayer()
    }

    /**
     * Retrieves the current boolean value for a specific key.
     *
     * @param key The preference key.
     * @return The current boolean value.
     */
    fun getBooleanValue(key: String): Boolean {
        val defaultValue = defaultBooleanValues[key] ?: false
        return readPrefs { getBoolean(key, defaultValue) }
    }

    /**
     * Checks if a setting item is enabled based on its dependency.
     *
     * @param item The setting item to check.
     * @return True if the item is enabled.
     */
    override fun isEnabled(item: SettingItem): Boolean {
        // The restrictions can't be enabled without a PIN: the PIN creation can be cancelled
        if ((item.key == KEY_RESTRICT_SETTINGS || item.key == KEY_SAFE_MODE) && !isPinSet()) return false
        val depKey = item.dependencyKey ?: return true
        val depValue = getBooleanValue(depKey)
        return if (item.disableIfDependencyIsSet) !depValue else depValue
    }

    private fun isPinSet() = readPrefs { getString(KEY_SAFE_MODE_PIN, "")?.isNotBlank() == true }

    /**
     * Retrieves the current integer value for a specific slider item.
     *
     * @param item The slider setting item.
     * @return The current integer value.
     */
    override fun getIntValue(item: SettingItem.Slider): Int {
        val key = item.getEffectiveKey()
        return readPrefs { getInt(key, item.defaultValue) }
    }

    /**
     * Retrieves the current set of string values for a multi-options item.
     *
     * @param item The multi-options setting item.
     * @return The current set of string values.
     */
    override fun getStringSetValue(item: SettingItem.MultiOptions): Set<String> {
        val key = item.getEffectiveKey()
        @Suppress("UNCHECKED_CAST")
        return readPrefs { getStringSet(key, item.defaultValues) } ?: emptySet()
    }

    /**
     * Retrieves the current boolean value for a specific toggle item.
     *
     * @param item The toggle setting item.
     * @return The current boolean value.
     */
    override fun getBooleanValue(item: SettingItem.Toggle): Boolean {
        val key = item.getEffectiveKey()
        return readPrefs { getBoolean(key, item.defaultValue) }
    }

    /**
     * Retrieves the current string value for a specific setting item.
     *
     * Handles type-safe conversion from stored primitives (Int, Long) if required by [item.type].
     *
     * @param item The setting item.
     * @return The current string representation of the value.
     */
    override fun getStringValue(item: SettingItem): String? {
        val key = item.getEffectiveKey()
        val defaultValue = when (item) {
            is SettingItem.Options -> item.defaultValue
            is SettingItem.Input -> item.defaultValue
            else -> null
        }

        return readPrefs {
            when (item.type) {
                SettingType.INT -> getInt(key, defaultValue?.toIntOrNull() ?: 0).toString()
                SettingType.LONG -> getLong(key, defaultValue?.toLongOrNull() ?: 0L).toString()
                SettingType.BOOLEAN -> getBoolean(key, defaultValue?.toBoolean() ?: false).toString()
                else -> getString(key, defaultValue)
            }
        }
    }

    /**
     * Retrieves the current color value for a specific color item.
     *
     * @param item The color setting item.
     * @return The current color value as an ARGB integer.
     */
    override fun getColorValue(item: SettingItem.Color): Int {
        val key = item.getEffectiveKey()
        return readPrefs { getInt(key, item.defaultColor) }
    }

    /**
     * Retrieves the summary for a setting item, handling dynamic values if necessary.
     *
     * @param item The setting item.
     * @return The summary string, or null if none.
     */
    override fun getSummary(item: SettingItem): String? {
        return when (item.key) {
            KEY_AUDIO_DIGITAL_OUTPUT -> {
                val pt = if (item is SettingItem.Toggle) getBooleanValue(item) else getBooleanValue(KEY_AUDIO_DIGITAL_OUTPUT)
                localizedContext.getString(if (pt) R.string.audio_digital_output_enabled else R.string.audio_digital_output_disabled)
            }
            KEY_AUDIO_PREFERRED_LANGUAGE -> {
                val value = getStringValue(item)
                if (value.isNullOrEmpty()) localizedContext.getString(R.string.no_track_preference)
                else localizedContext.getString(R.string.track_preference, LocaleUtil.getLocaleName(value))
            }
            KEY_SUBTITLE_PREFERRED_LANGUAGE -> {
                val value = getStringValue(item)
                if (value.isNullOrEmpty()) localizedContext.getString(R.string.no_track_preference)
                else localizedContext.getString(R.string.track_preference, value)
            }
            KEY_REMOTE_ACCESS_ML_CONTENT -> (item as? SettingItem.MultiOptions)?.let { options ->
                val values = getStringSetValue(options)
                val (enabled, disabled) = options.entryValues.indices.partition { options.entryValues[it] in values }
                fun List<Int>.labels() = if (isEmpty()) "-" else TextUtils.separatedString(*map { options.entries[it] }.toTypedArray())
                localizedContext.getString(R.string.remote_access_medialibrary_content_summary, enabled.labels(), disabled.labels())
            }
            KEY_ACTION_SLEEP_TIMER -> {
                val interval = readPrefs { getLong(SLEEP_TIMER_DEFAULT_INTERVAL, -1L) }
                if (interval == -1L) localizedContext.getString(R.string.disabled)
                else {
                    val wait = readPrefs { getBoolean(SLEEP_TIMER_DEFAULT_WAIT, false) }
                    val reset = readPrefs { getBoolean(SLEEP_TIMER_DEFAULT_RESET_INTERACTION, false) }
                    localizedContext.getString(R.string.default_sleep_timer_summary, Tools.millisToString(interval), wait.toString(), reset.toString())
                }
            }
            else -> when (item) {
                is SettingItem.Slider -> {
                    val value = getIntValue(item)
                    if (item.valueDisplay == SliderValueDisplay.PERCENT) {
                        "${(value * 100 / item.max)}%"
                    } else {
                        value.toString()
                    }
                }
                is SettingItem.MultiOptions -> {
                    val values = getStringSetValue(item)
                    val selectedEntries = item.entryValues.mapIndexedNotNull { index, value ->
                        if (values.contains(value)) item.entries[index] else null
                    }
                    if (selectedEntries.isEmpty()) "-" else selectedEntries.joinToString(", ")
                }
                else -> item.summary?.let { localizedContext.getString(it) }
            }
        }
    }

    /**
     * Executes the action associated with a [SettingItem.Action].
     *
     * @param context The context used to start activities or show toasts.
     * @param item The action item to execute.
     */
    override fun executeAction(context: Context, item: SettingItem.Action) {
        actionHandler.execute(
            context = context,
            scope = viewModelScope,
            item = item,
            onRefresh = {
                refreshCategories()
            }
        )
    }

    /**
     * Handles color picking.
     */
    override fun pickColor(context: Context, item: SettingItem.Color) {
        val currentColor = getColorValue(item)
        val intent = Intent(context, ColorPickerActivity::class.java).apply {
            putExtra(COLOR_PICKER_SELECTED_COLOR, currentColor)
            putExtra(COLOR_PICKER_TITLE, context.getString(item.title))
        }
        val requestCode = when (item.key) {
            KEY_SUBTITLES_COLOR -> REQUEST_CODE_COLOR_SUBTITLES
            KEY_SUBTITLES_SHADOW_COLOR -> REQUEST_CODE_COLOR_SHADOW
            KEY_SUBTITLES_OUTLINE_COLOR -> REQUEST_CODE_COLOR_OUTLINE
            KEY_SUBTITLES_BACKGROUND_COLOR -> REQUEST_CODE_COLOR_BACKGROUND
            else -> {
                Log.w("VLC/SettingsViewModel", "No color request code for ${item.key}")
                return
            }
        }
        (context as? Activity)?.startActivityForResult(intent, requestCode)
    }
}

/**
 * Formats a replay gain value (dB) the way LibVLC expects it (e.g. "-7.0", "1.25"), like the phone settings.
 *
 * @param value the value typed by the user
 * @param default the value used when [value] isn't a finite number
 */
internal fun normalizeReplayGain(value: String, default: String): String {
    val number = value.trim().toDoubleOrNull()?.takeIf { it.isFinite() } ?: return default
    return DecimalFormat("###0.0###", DecimalFormatSymbols(Locale.ENGLISH)).format(number)
}
