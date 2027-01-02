package com.samratvsn.sankalpa.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samratvsn.sankalpa.BuildConfig
import com.samratvsn.sankalpa.R
import com.samratvsn.sankalpa.domain.model.AuthFailure
import com.samratvsn.sankalpa.domain.model.ThemeMode
import com.samratvsn.sankalpa.domain.model.TodoPriority
import com.samratvsn.sankalpa.ui.vault.VaultActivity
import com.samratvsn.sankalpa.worker.SyncState

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var permissionDenied by rememberSaveable { mutableStateOf(false) }
    val currentNotificationsEnabled = rememberUpdatedState(uiState.notificationsEnabled)
    val lifecycleOwner = LocalLifecycleOwner.current

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            permissionDenied = false
            viewModel.setNotificationsEnabled(true)
        } else {
            permissionDenied = true
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val granted = Build.VERSION.SDK_INT < 33 ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                    PackageManager.PERMISSION_GRANTED
                if (granted) {
                    permissionDenied = false
                } else if (currentNotificationsEnabled.value) {
                    viewModel.setNotificationsEnabled(false)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = stringResource(R.string.settings_title),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(10.dp))

        SectionTitle(stringResource(R.string.section_account_sync))
        AccountSyncContent(
            uiState = uiState,
            onEmailChange = viewModel::onEmailChange,
            onPasswordChange = viewModel::onPasswordChange,
            onSignIn = viewModel::signIn,
            onSignUp = viewModel::signUp,
            onSyncNow = viewModel::syncNow,
            onSignOut = viewModel::signOut,
        )

        Spacer(Modifier.height(14.dp))
        SectionTitle(stringResource(R.string.section_preferences))
        Text(
            text = stringResource(R.string.theme_label),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = uiState.themeMode == mode,
                    onClick = { viewModel.setThemeMode(mode) },
                    label = {
                        Text(
                            when (mode) {
                                ThemeMode.SYSTEM -> stringResource(R.string.theme_system)
                                ThemeMode.LIGHT -> stringResource(R.string.theme_light)
                                ThemeMode.DARK -> stringResource(R.string.theme_dark)
                            },
                        )
                    },
                )
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.notifications_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.notifications_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = uiState.notificationsEnabled,
                onCheckedChange = { enabled ->
                    if (enabled) {
                        val needsPermission = Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS,
                            ) != PackageManager.PERMISSION_GRANTED
                        if (needsPermission) {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            permissionDenied = false
                            viewModel.setNotificationsEnabled(true)
                        }
                    } else {
                        permissionDenied = false
                        viewModel.setNotificationsEnabled(false)
                    }
                },
            )
        }
        if (permissionDenied) {
            Text(
                text = stringResource(R.string.notifications_permission_denied),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
            TextButton(onClick = { openNotificationSettings(context) }) {
                Text(stringResource(R.string.open_settings))
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.18f),
        )
        Text(
            text = stringResource(R.string.default_priority_label),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.default_priority_desc),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TodoPriority.entries.forEach { priority ->
                FilterChip(
                    selected = uiState.defaultTaskPriority == priority,
                    onClick = { viewModel.setDefaultTaskPriority(priority) },
                    label = {
                        Text(
                            stringResource(
                                when (priority) {
                                    TodoPriority.LOW -> R.string.priority_low
                                    TodoPriority.MEDIUM -> R.string.priority_medium
                                    TodoPriority.HIGH -> R.string.priority_high
                                },
                            ),
                        )
                    },
                )
            }
        }

        Spacer(Modifier.height(18.dp))
        SectionTitle(stringResource(R.string.section_security))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { context.startActivity(Intent(context, VaultActivity::class.java)) }
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.vault_label),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.vault_tagline),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = stringResource(R.string.open),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        Spacer(Modifier.height(18.dp))
        SectionTitle(stringResource(R.string.section_about))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Column {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(6.dp))
    }
}

@Composable
private fun AccountSyncContent(
    uiState: SettingsUiState,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSignIn: () -> Unit,
    onSignUp: () -> Unit,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
) {
    if (!uiState.syncAvailable) {
        Text(
            text = stringResource(R.string.sync_not_configured),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = stringResource(R.string.sync_not_configured_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }

    val session = uiState.session
    if (session == null) {
        OutlinedTextField(
            value = uiState.email,
            onValueChange = onEmailChange,
            enabled = !uiState.authBusy,
            singleLine = true,
            label = { Text(stringResource(R.string.account_email)) },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = uiState.password,
            onValueChange = onPasswordChange,
            enabled = !uiState.authBusy,
            singleLine = true,
            label = { Text(stringResource(R.string.account_password)) },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onSignIn,
                enabled = !uiState.authBusy,
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(stringResource(R.string.account_sign_in))
            }
            OutlinedButton(
                onClick = onSignUp,
                enabled = !uiState.authBusy,
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(stringResource(R.string.account_sign_up))
            }
        }
        uiState.authMessage?.let { message ->
            Spacer(Modifier.height(8.dp))
            val isError = message == AuthMessage.EmptyFields || message is AuthMessage.Failed
            Text(
                text = authMessageText(message),
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
    } else {
        Text(
            text = session.email?.let { stringResource(R.string.account_signed_in_as, it) }
                ?: stringResource(R.string.account_signed_in),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = onSyncNow,
                enabled = uiState.syncState != SyncState.RUNNING && uiState.syncState != SyncState.QUEUED,
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(stringResource(R.string.account_sync_now))
            }
            OutlinedButton(
                onClick = onSignOut,
                shape = RoundedCornerShape(10.dp),
            ) {
                Text(stringResource(R.string.account_sign_out))
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = when (uiState.syncState) {
                SyncState.IDLE -> stringResource(R.string.sync_idle)
                SyncState.QUEUED -> stringResource(R.string.sync_queued)
                SyncState.RUNNING -> stringResource(R.string.sync_running)
                SyncState.SUCCEEDED -> stringResource(R.string.sync_succeeded)
                SyncState.FAILED -> stringResource(R.string.sync_failed)
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (uiState.syncState == SyncState.FAILED) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        Text(
            text = stringResource(R.string.sync_cards_only_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun openNotificationSettings(context: Context) {
    val detailsIntent = Intent(
        AndroidSettings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.parse("package:${context.packageName}"),
    )
    val primaryIntent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName)
        }
    } else {
        detailsIntent
    }
    runCatching { context.startActivity(primaryIntent) }.onFailure {
        runCatching { context.startActivity(detailsIntent) }
    }
}

@Composable
private fun authMessageText(message: AuthMessage): String = when (message) {
    AuthMessage.EmptyFields -> stringResource(R.string.auth_err_empty)
    AuthMessage.ConfirmationRequired -> stringResource(R.string.auth_confirmation_required)
    is AuthMessage.Failed -> when (message.reason) {
        AuthFailure.UNAVAILABLE -> stringResource(R.string.auth_err_unavailable)
        AuthFailure.INVALID_CREDENTIALS -> stringResource(R.string.auth_err_invalid_credentials)
        AuthFailure.EMAIL_IN_USE -> stringResource(R.string.auth_err_email_in_use)
        AuthFailure.EMAIL_NOT_CONFIRMED -> stringResource(R.string.auth_err_email_not_confirmed)
        AuthFailure.WEAK_PASSWORD -> stringResource(R.string.auth_err_weak_password)
        AuthFailure.RATE_LIMITED -> stringResource(R.string.auth_err_rate_limited)
        AuthFailure.SIGNUP_DISABLED -> stringResource(R.string.auth_err_signup_disabled)
        AuthFailure.INVALID_EMAIL -> stringResource(R.string.auth_err_invalid_email)
        AuthFailure.NETWORK -> stringResource(R.string.auth_err_network)
        AuthFailure.UNKNOWN -> stringResource(R.string.auth_err_unknown)
    }
}
