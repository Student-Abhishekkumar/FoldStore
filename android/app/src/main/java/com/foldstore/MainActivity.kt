package com.foldstore

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import com.foldstore.ui.StoreViewModel
import com.foldstore.ui.screens.StoreScreen
import com.foldstore.ui.theme.FoldStoreTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FoldStoreTheme {
                val vm: StoreViewModel = viewModel()
                val state by vm.state.collectAsState()
                StoreScreen(
                    state = state,
                    onSelectTab = vm::selectTab,
                    onSelectCategory = vm::selectCategory,
                    onQueryChange = vm::updateQuery,
                    onRefresh = { vm.refresh(forceRefresh = true) },
                    onOpenDetail = vm::openDetail,
                    onDismissDetail = vm::closeDetail,
                    onPrimaryAction = vm::openInstalledOrInstall,
                    onOpenGitHub = vm::openGitHub,
                    onDismissMessage = vm::clearMessage,
                )
            }
        }
    }
}
