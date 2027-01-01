package com.samratvsn.sankalpa.ui.vault

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samratvsn.sankalpa.ui.shell.AppViewModel
import com.samratvsn.sankalpa.ui.theme.SankalpaTheme
import dagger.hilt.android.AndroidEntryPoint

/**
 * Dedicated vault host.
 * - FLAG_SECURE is set before any vault UI composes (blocks screenshots, recording, recents previews).
 * - Auto-locks on onStop unless the stop is a configuration change (rotation).
 * - Never exported; launched only from Settings -> Vault.
 */
@AndroidEntryPoint
class VaultActivity : ComponentActivity() {

    private val viewModel: VaultViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            val appViewModel: AppViewModel = hiltViewModel()
            val themeMode by appViewModel.themeMode.collectAsStateWithLifecycle()
            SankalpaTheme(themeMode = themeMode) {
                VaultScreen(
                    viewModel = viewModel,
                    onClose = { finish() },
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            viewModel.lock()
        }
    }
}
