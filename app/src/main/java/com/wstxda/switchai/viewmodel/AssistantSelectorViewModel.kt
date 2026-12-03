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
import com.wstxda.switchai.logic.PreferenceHelper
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

    private val _isDynamicModeEnabled = MutableLiveData<Boolean>()
    val isDynamicModeEnabled: LiveData<Boolean> = _isDynamicModeEnabled

    private val assistantStatePreferences by lazy {
        getApplication<Application>().getSharedPreferences(
            Constants.PREFS_NAME, Application.MODE_PRIVATE
        )
    }

    private val preferenceHelper: PreferenceHelper =
        PreferenceHelper(application.applicationContext)

    private val defaultSharedPreferences: SharedPreferences =
        PreferenceManager.getDefaultSharedPreferences(application.applicationContext)

    private val assistantResourcesManager: AssistantResourcesManager =
        AssistantResourcesManager(application.applicationContext)

    private val packageChecker: PackageChecker = PackageChecker(application.applicationContext)

    private val packageChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (isDynamicMode) {
                loadAssistants()
            }
        }
    }

    private val isDynamicMode: Boolean
        get() = defaultSharedPreferences.getBoolean(
            Constants.SELECTOR_MANAGER_DYNAMIC_PREF_KEY, false
        )

    init {
        defaultSharedPreferences.registerOnSharedPreferenceChangeListener(this)
        _isDynamicModeEnabled.value = isDynamicMode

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
     * wherever the app is listed. A mode whose app isn't listed keeps a row of its own.
     */
    private fun foldModes(items: List<AssistantItem>): List<AssistantItem> {
        val byKey = items.associateBy { it.key }
        fun appOf(item: AssistantItem) = AssistantsMap.assistantMode[item.key]?.first
            ?.takeIf { app -> byKey[app]?.isInstalled == item.isInstalled }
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

        val keysToShow: Set<String> = if (isDynamicMode) {
            installedKeys
        } else {
            val defaultVisibleAssistants =
                context.resources.getStringArray(R.array.assistant_values).toSet()
            preferenceHelper.getStringSet(
                Constants.SELECTOR_MANAGER_MANUAL_PREF_KEY, defaultVisibleAssistants
            )
        }

        return AssistantsMap.assistantActivity.filterKeys { it in keysToShow }.map { (key, _) ->
            AssistantItem(
                key = key,
                name = assistantResourcesManager.getAssistantName(key),
                mode = assistantResourcesManager.getAssistantMode(key),
                iconRes = assistantResourcesManager.getAssistantIcon(key),
                badgeRes = assistantResourcesManager.getModeBadge(key),
                isInstalled = key in installedKeys,
                isPinned = key in pinnedAssistantKeys
            )
        }
    }

    private fun buildCategorizedList(assistants: List<AssistantItem>): List<AssistantSelectorRecyclerView> {
        val context = getApplication<Application>().applicationContext
        val (installedAssistants, notInstalledAssistants) = assistants.partition { it.isInstalled }
        val nameComparator =
            compareBy(String.CASE_INSENSITIVE_ORDER) { it: AssistantItem -> it.name }
                .thenBy(nullsFirst(String.CASE_INSENSITIVE_ORDER)) { it.mode }

        return buildList {
            val pinnedAssistants = installedAssistants.filter { it.isPinned }
            val otherItems = installedAssistants.filterNot { it.isPinned }

            val pinnedItems =
                pinnedAssistantKeys.mapNotNull { key -> pinnedAssistants.find { it.key == key } }
                    .map { AssistantSelectorRecyclerView.AssistantSelector(it) }


            if (pinnedItems.isNotEmpty()) {
                add(
                    AssistantSelectorRecyclerView.CategoryHeader(
                        title = context.getString(R.string.selector_category_pin),
                        count = pinnedItems.size
                    )
                )
                val tipDismissed = assistantStatePreferences.getBoolean(
                    Constants.REORDER_TIP_DISMISSED_KEY, false
                )
                if (pinnedItems.size >= 2 && !tipDismissed) {
                    add(AssistantSelectorRecyclerView.ReorderTip)
                }
                addAll(pinnedItems)
            }
            if (otherItems.isNotEmpty()) {
                add(
                    AssistantSelectorRecyclerView.CategoryHeader(
                        title = context.getString(R.string.selector_category_all),
                        count = otherItems.size
                    )
                )
                val sortedOthers = otherItems.sortedWith(nameComparator)
                    .map { AssistantSelectorRecyclerView.AssistantSelector(it) }
                addAll(sortedOthers)
            }
            if (notInstalledAssistants.isNotEmpty()) {
                add(
                    AssistantSelectorRecyclerView.CategoryHeader(
                        title = context.getString(R.string.selector_category_not_installed),
                        count = notInstalledAssistants.size
                    )
                )
                val sortedNotInstalled = notInstalledAssistants.sortedWith(nameComparator)
                    .map { AssistantSelectorRecyclerView.AssistantSelector(it) }
                addAll(sortedNotInstalled)
            }
        }
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        when (key) {
            Constants.SELECTOR_MANAGER_MANUAL_PREF_KEY -> loadAssistants()
            Constants.SELECTOR_MANAGER_DYNAMIC_PREF_KEY -> {
                _isDynamicModeEnabled.value = isDynamicMode
                loadAssistants()
            }
        }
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
