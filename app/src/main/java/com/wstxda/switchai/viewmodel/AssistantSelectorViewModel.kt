package com.wstxda.switchai.viewmodel

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Build
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import androidx.preference.PreferenceManager
import com.wstxda.switchai.R
import com.wstxda.switchai.data.AssistantItem
import com.wstxda.switchai.logic.AssistantSearch
import com.wstxda.switchai.logic.PackageChecker
import com.wstxda.switchai.ui.adapter.AssistantSelectorRecyclerView
import com.wstxda.switchai.ui.utils.AssistantResourcesManager
import com.wstxda.switchai.utils.AssistantsMap
import com.wstxda.switchai.utils.Constants
import com.wstxda.switchai.widget.utils.AssistantWidgetUpdater
import com.wstxda.switchai.widget.utils.WidgetAssistants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AssistantSelectorViewModel(application: Application) : AndroidViewModel(application),
    SharedPreferences.OnSharedPreferenceChangeListener {

    private val _assistantItems = MutableLiveData<List<AssistantSelectorRecyclerView>>()
    val assistantItems: LiveData<List<AssistantSelectorRecyclerView>> = _assistantItems

    enum class EmptyState { NONE, NO_ASSISTANTS, NO_SEARCH_RESULTS }

    private val _emptyState = MutableLiveData(EmptyState.NONE)
    val emptyState: LiveData<EmptyState> = _emptyState

    // Only touched on the main thread.
    private var visibleAssistants: List<AssistantItem> = emptyList()
    private var pinnedAssistantKeys: List<String> = emptyList()
    private var searchQuery: String = ""

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val assistantStatePreferences by lazy {
        getApplication<Application>().getSharedPreferences(
            Constants.PREFS_NAME, Application.MODE_PRIVATE
        )
    }

    private val defaultSharedPreferences: SharedPreferences =
        PreferenceManager.getDefaultSharedPreferences(application.applicationContext)

    private val assistantResourcesManager: AssistantResourcesManager =
        AssistantResourcesManager(application.applicationContext)

    private val packageChecker: PackageChecker = PackageChecker(application.applicationContext)

    private val packageChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            loadAssistants()
        }
    }

    init {
        defaultSharedPreferences.registerOnSharedPreferenceChangeListener(this)

        val intentFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addDataScheme("package")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getApplication<Application>().registerReceiver(
                packageChangeReceiver, intentFilter, Context.RECEIVER_NOT_EXPORTED
            )
        } else {
            getApplication<Application>().registerReceiver(packageChangeReceiver, intentFilter)
        }

        loadAssistants()
    }

    private fun loadAssistants() {
        viewModelScope.launch {
            _isLoading.value = true
            val (storedPins, installedKeys) = withContext(Dispatchers.IO) {
                readPinnedKeys() to packageChecker.installedAssistants()
            }
            pinnedAssistantKeys = storedPins
            visibleAssistants = getVisibleAssistantDetails(installedKeys)
            publish()
            _isLoading.value = false
        }
    }

    /** True while a search narrows the list; pinned assistants can't be reordered then. */
    val isSearching: Boolean get() = searchQuery.isNotBlank()

    fun searchAssistants(query: String?) {
        searchQuery = query.orEmpty().trim()
        publish()
    }

    /** Shows the current assistants: every category, or only the matches while searching. */
    private fun publish() {
        val items = if (isSearching) {
            AssistantSearch.filter(visibleAssistants, searchQuery)
                .map { AssistantSelectorRecyclerView.AssistantSelector(it) }
        } else {
            buildCategorizedList(foldModes(visibleAssistants))
        }
        _assistantItems.value = items
        _emptyState.value = when {
            items.isNotEmpty() -> EmptyState.NONE
            isSearching -> EmptyState.NO_SEARCH_RESULTS
            else -> EmptyState.NO_ASSISTANTS
        }
    }

    fun togglePinAssistant(assistantKey: String) {
        val isCurrentlyPinned = assistantKey in pinnedAssistantKeys
        pinnedAssistantKeys = if (isCurrentlyPinned) {
            pinnedAssistantKeys - assistantKey
        } else {
            pinnedAssistantKeys + assistantKey
        }
        visibleAssistants = visibleAssistants.map { item ->
            if (item.key == assistantKey) item.copy(isPinned = !isCurrentlyPinned) else item
        }
        publish()
        savePinnedAssistantsOrder()
    }

    fun updatePinnedAssistantsOrder(newOrder: List<AssistantItem>) {
        val reordered = AssistantSearch.mergeOrder(pinnedAssistantKeys, newOrder.map { it.key })
        if (reordered == pinnedAssistantKeys) return
        pinnedAssistantKeys = reordered
        publish()
        savePinnedAssistantsOrder()
    }

    /**
     * Puts each mode on its app's row as a round button, such as New chat on Claude's row,
     * wherever the app is listed. A mode whose app isn't listed keeps a row of its own, and so
     * does a pinned mode of an app that isn't pinned, so it shows in the Pinned section.
     */
    private fun foldModes(items: List<AssistantItem>): List<AssistantItem> {
        val byKey = items.associateBy { it.key }
        fun appOf(item: AssistantItem) = AssistantsMap.assistantMode[item.key]?.first
            ?.takeIf { app -> byKey[app]?.isInstalled == item.isInstalled }
            ?.takeUnless { app -> item.isPinned && byKey[app]?.isPinned != true }
        val modesByApp = items.filter { appOf(it) != null && it.badgeRes != null }
            .groupBy { appOf(it)!! }
        val folded = modesByApp.values.flatten().map { it.key }.toSet()
        return items.filterNot { it.key in folded }.map { item ->
            modesByApp[item.key]?.let { modes ->
                item.copy(modes = modes.sortedBy { it.mode.orEmpty().lowercase() })
            } ?: item
        }
    }

    private fun savePinnedAssistantsOrder() {
        val keys = pinnedAssistantKeys
        viewModelScope.launch(Dispatchers.IO) { writePinnedKeys(keys) }
    }

    private fun writePinnedKeys(keys: List<String>) {
        assistantStatePreferences.edit {
            putString(Constants.CAT_PINNED_ASSISTANTS_KEY, keys.joinToString(","))
        }
        AssistantWidgetUpdater.updateAllWidgets(getApplication())
    }

    private fun readPinnedKeys(): List<String> {
        WidgetAssistants.migrateWidgetList(getApplication())
        // Recently used was removed; forget what older versions stored.
        assistantStatePreferences.edit { remove(Constants.CAT_RECENTLY_USED_ASSISTANTS_KEY) }

        return when (val stored = assistantStatePreferences.all[Constants.CAT_PINNED_ASSISTANTS_KEY]) {
            // Older versions stored an unordered set.
            is Set<*> -> stored.filterIsInstance<String>().also { writePinnedKeys(it) }
            is String -> stored.split(',').filter { it.isNotEmpty() }
            else -> WidgetAssistants.pinned(getApplication())
        }.distinct()
    }

    private fun getVisibleAssistantDetails(installedKeys: Set<String>): List<AssistantItem> {
        val context = getApplication<Application>().applicationContext

        // The picker shows only what has Picker turned on, on the Assistants screen.
        val keysToShow = installedKeys.filter { it in pinnedAssistantKeys }.toSet()

        return AssistantsMap.assistantActivity.filterKeys { it in keysToShow }.map { (key, _) ->
            AssistantItem(
                key = key,
                name = assistantResourcesManager.getAssistantName(key),
                mode = assistantResourcesManager.getAssistantMode(key),
                iconRes = assistantResourcesManager.getAssistantIcon(key),
                badgeRes = assistantResourcesManager.getModeBadge(key),
                note = assistantResourcesManager.getAssistantNote(key),
                isInstalled = key in installedKeys,
                isPinned = key in pinnedAssistantKeys
            )
        }
    }

    /** The chosen assistants in their order, without section headers. */
    private fun buildCategorizedList(assistants: List<AssistantItem>): List<AssistantSelectorRecyclerView> {
        val byKey = assistants.associateBy { it.key }
        return pinnedAssistantKeys.mapNotNull { byKey[it] }
            .map { AssistantSelectorRecyclerView.AssistantSelector(it) }
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        if (key == Constants.CAT_PINNED_ASSISTANTS_KEY) loadAssistants()
    }

    override fun onCleared() {
        super.onCleared()
        defaultSharedPreferences.unregisterOnSharedPreferenceChangeListener(this)
        getApplication<Application>().unregisterReceiver(packageChangeReceiver)
    }

    fun dismissReorderTip() {
        assistantStatePreferences.edit {
            putBoolean(Constants.REORDER_TIP_DISMISSED_KEY, true)
        }
        publish()
    }
}
