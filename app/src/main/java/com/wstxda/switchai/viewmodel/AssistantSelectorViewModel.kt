package com.wstxda.switchai.viewmodel

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import com.wstxda.switchai.data.AssistantItem
import com.wstxda.switchai.ui.adapter.AssistantSelectorRecyclerView
import com.wstxda.switchai.ui.utils.AssistantResourcesManager
import com.wstxda.switchai.utils.AssistantsMap
import com.wstxda.switchai.utils.Constants
import com.wstxda.switchai.widget.utils.WidgetAssistants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AssistantSelectorViewModel(application: Application) : AndroidViewModel(application),
    SharedPreferences.OnSharedPreferenceChangeListener {

    private val _assistantItems = MutableLiveData<List<AssistantSelectorRecyclerView>>()
    val assistantItems: LiveData<List<AssistantSelectorRecyclerView>> = _assistantItems

    private val _isEmpty = MutableLiveData(false)
    val isEmpty: LiveData<Boolean> = _isEmpty

    // Only touched on the main thread.
    private var visibleAssistants: List<AssistantItem> = emptyList()
    private var pinnedAssistantKeys: List<String> = emptyList()
    private var loadJob: Job? = null

    private val _isLoading = MutableLiveData<Boolean>()
    val isLoading: LiveData<Boolean> = _isLoading

    private val assistantStatePreferences by lazy {
        getApplication<Application>().getSharedPreferences(
            Constants.PREFS_NAME, Application.MODE_PRIVATE
        )
    }

    private val assistantResourcesManager: AssistantResourcesManager =
        AssistantResourcesManager(application.applicationContext)

    private val packageChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            loadAssistants()
        }
    }

    init {
        assistantStatePreferences.registerOnSharedPreferenceChangeListener(this)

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
        // Only the latest load may show its result.
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _isLoading.value = true
            val selection = withContext(Dispatchers.IO) { WidgetAssistants.load(getApplication()) }
            pinnedAssistantKeys = selection.picker
            visibleAssistants = selection.picker.map(::assistantItem)
            publish()
            _isLoading.value = false
        }
    }

    private fun publish() {
        val items = buildCategorizedList(foldModes(visibleAssistants))
        _assistantItems.value = items
        _isEmpty.value = items.isEmpty()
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

    private fun assistantItem(key: String) = AssistantItem(
        key = key,
        name = assistantResourcesManager.getAssistantName(key),
        mode = assistantResourcesManager.getAssistantMode(key),
        iconRes = assistantResourcesManager.getAssistantIcon(key),
        badgeRes = assistantResourcesManager.getModeBadge(key),
        note = assistantResourcesManager.getAssistantNote(key),
        isInstalled = true,
        isPinned = true,
    )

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
        assistantStatePreferences.unregisterOnSharedPreferenceChangeListener(this)
        getApplication<Application>().unregisterReceiver(packageChangeReceiver)
    }
}
