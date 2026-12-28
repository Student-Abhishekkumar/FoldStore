package com.foldstore

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.foldstore.ui.StoreViewModel
import com.foldstore.ui.screens.StoreScreen
import com.foldstore.ui.theme.FoldStoreTheme

class MainActivity : ComponentActivity() {
    private val vm: StoreViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val prefs = getSharedPreferences("foldstore_prefs", Context.MODE_PRIVATE)
        setContent {
            // 0 = follow system, 1 = forced light, 2 = forced dark (header toggle)
            var themeMode by remember { mutableIntStateOf(prefs.getInt("theme_mode", 0)) }
            val systemDark = isSystemInDarkTheme()
            val dark = when (themeMode) {
                1 -> false
                2 -> true
                else -> systemDark
            }
            FoldStoreTheme(darkTheme = dark) {
                val state by vm.state.collectAsState()
                StoreScreen(
                    state = state,
                    isDarkTheme = dark,
                    onToggleTheme = {
                        themeMode = if (dark) 1 else 2
                        prefs.edit().putInt("theme_mode", themeMode).apply()
                    },
                    onSelectTab = vm::selectTab,
                    onSelectCategory = vm::selectCategory,
                    onSelectSortMode = vm::selectSortMode,
                    onQueryChange = vm::updateQuery,
                    onRefresh = { vm.refresh(forceRefresh = true) },
                    onOpenDetail = vm::openDetail,
                    onDismissDetail = vm::closeDetail,
                    onPrimaryAction = vm::openInstalledOrInstall,
                    onOpenGitHub = vm::openGitHub,
                    onDismissMessage = vm::clearMessage,
                    onUpdateFoldStore = vm::updateFoldStore,
                    onDismissSelfUpdate = vm::dismissSelfUpdate,
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        vm.refresh(forceRefresh = false)
    }
}
