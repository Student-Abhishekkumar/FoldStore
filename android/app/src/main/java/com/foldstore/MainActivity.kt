package com.foldstore

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.foldstore.ui.StoreViewModel
import com.foldstore.ui.screens.StoreScreen
import com.foldstore.ui.theme.FoldStoreTheme

class MainActivity : ComponentActivity() {
    private val vm: StoreViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FoldStoreTheme {
                val state by vm.state.collectAsState()
                StoreScreen(
                    state = state,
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
