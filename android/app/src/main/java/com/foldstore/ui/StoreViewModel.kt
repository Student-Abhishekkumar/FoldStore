package com.foldstore.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.foldstore.data.ApkInstaller
import com.foldstore.data.AppInstallState
import com.foldstore.data.CatalogLogic
import com.foldstore.data.CatalogRepository
import com.foldstore.data.StoreApp
import com.foldstore.data.StoreAppUi
import com.foldstore.data.StoreTab
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StoreUiState(
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val generatedAt: String = "",
    val allApps: List<StoreAppUi> = emptyList(),
    val visibleApps: List<StoreAppUi> = emptyList(),
    val categories: List<String> = listOf("All"),
    val selectedTab: StoreTab = StoreTab.DISCOVER,
    val selectedCategory: String = "All",
    val query: String = "",
    val selectedApp: StoreAppUi? = null,
    val downloadProgress: Map<String, Float> = emptyMap(),
    val statusMessage: String? = null,
)

class StoreViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = CatalogRepository(application)
    private val installer = ApkInstaller(application)

    private val _state = MutableStateFlow(StoreUiState())
    val state: StateFlow<StoreUiState> = _state.asStateFlow()

    init {
        refresh(forceRefresh = false)
    }

    fun refresh(forceRefresh: Boolean = true) {
        viewModelScope.launch {
            _state.update {
                it.copy(
                    isLoading = it.allApps.isEmpty(),
                    isRefreshing = it.allApps.isNotEmpty(),
                    error = null,
                )
            }
            val result = repository.loadCatalog(forceRefresh = forceRefresh)
            result.onSuccess { catalog ->
                val decorated = repository.decorateWithInstallState(catalog.apps)
                val cats = listOf("All") + decorated.map { it.app.category }.distinct().sorted()
                _state.update { current ->
                    val filtered = CatalogLogic.filterApps(
                        items = decorated,
                        tab = current.selectedTab,
                        category = current.selectedCategory,
                        query = current.query,
                    )
                    current.copy(
                        isLoading = false,
                        isRefreshing = false,
                        generatedAt = catalog.generatedAt,
                        allApps = decorated,
                        visibleApps = filtered,
                        categories = cats,
                        error = null,
                    )
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        error = err.message ?: "Failed to load catalog",
                    )
                }
            }
        }
    }

    fun selectTab(tab: StoreTab) {
        _state.update { current ->
            current.copy(
                selectedTab = tab,
                visibleApps = CatalogLogic.filterApps(
                    current.allApps,
                    tab,
                    current.selectedCategory,
                    current.query,
                ),
            )
        }
    }

    fun selectCategory(category: String) {
        _state.update { current ->
            current.copy(
                selectedCategory = category,
                visibleApps = CatalogLogic.filterApps(
                    current.allApps,
                    current.selectedTab,
                    category,
                    current.query,
                ),
            )
        }
    }

    fun updateQuery(query: String) {
        _state.update { current ->
            current.copy(
                query = query,
                visibleApps = CatalogLogic.filterApps(
                    current.allApps,
                    current.selectedTab,
                    current.selectedCategory,
                    query,
                ),
            )
        }
    }

    fun openDetail(item: StoreAppUi) {
        _state.update { it.copy(selectedApp = item) }
    }

    fun closeDetail() {
        _state.update { it.copy(selectedApp = null) }
    }

    fun clearMessage() {
        _state.update { it.copy(statusMessage = null) }
    }

    fun installApp(app: StoreApp) {
        if (_state.value.downloadProgress.containsKey(app.id)) return
        viewModelScope.launch {
            _state.update { it.copy(downloadProgress = it.downloadProgress + (app.id to 0f)) }
            val result = installer.downloadAndInstall(app) { progress ->
                _state.update { it.copy(downloadProgress = it.downloadProgress + (app.id to progress)) }
            }
            _state.update { current ->
                current.copy(
                    downloadProgress = current.downloadProgress - app.id,
                    statusMessage = result.exceptionOrNull()?.message,
                )
            }
        }
    }

    fun openInstalledOrInstall(item: StoreAppUi) {
        // An available update must always download the new APK — never just launch the
        // currently installed (old) version.
        if (item.installState == AppInstallState.UPDATE_AVAILABLE) {
            installApp(item.app)
            return
        }
        val pkg = item.app.packageName
        if (!pkg.isNullOrBlank()) {
            val launch = getApplication<Application>().packageManager.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                getApplication<Application>().startActivity(launch)
                return
            }
        }
        installApp(item.app)
    }

    fun openGitHub(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        getApplication<Application>().startActivity(intent)
    }
}
