package com.samratvsn.sankalpa.ui.vault

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.samratvsn.sankalpa.R
import com.samratvsn.sankalpa.domain.model.VaultPlainItem
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val VaultInk = Color(0xFF111A15)
private val VaultInkTop = Color(0xFF1A2A20)
private val VaultSurface = Color(0xFF1D2C23)
private val VaultCream = Color(0xFFF0E8D8)
private val VaultMuted = Color(0xFFA9B6A9)
private val VaultBrass = Color(0xFFD2AE70)
private val VaultLine = Color(0xFF33473A)
private val VaultDanger = Color(0xFFE6A497)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultScreen(
    viewModel: VaultViewModel,
    onClose: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = VaultInk,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = VaultInk,
                    titleContentColor = VaultCream,
                    navigationIconContentColor = VaultMuted,
                    actionIconContentColor = VaultBrass,
                ),
                title = {
                    Text(
                        text = stringResource(R.string.vault_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.close))
                    }
                },
                actions = {
                    if (state.unlocked) {
                        TextButton(onClick = viewModel::lock) {
                            Text(stringResource(R.string.vault_lock), color = VaultBrass)
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(VaultInkTop, VaultInk)))
                .padding(innerPadding)
                .imePadding(),
        ) {
            val initialized = state.initialized
            when {
                initialized == null -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = VaultBrass,
                )
                !initialized -> VaultSetupContent(state = state, viewModel = viewModel)
                !state.unlocked -> VaultUnlockContent(state = state, viewModel = viewModel)
                else -> VaultUnlockedContent(state = state, viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun VaultEmblem() {
    Surface(
        modifier = Modifier.size(72.dp),
        shape = CircleShape,
        color = VaultSurface,
        border = BorderStroke(1.dp, VaultLine),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = VaultBrass,
                modifier = Modifier.size(28.dp),
            )
        }
    }
}

@Composable
private fun VaultSetupContent(state: VaultUiState, viewModel: VaultViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        VaultEmblem()
        Text(
            text = stringResource(R.string.vault_setup_title),
            style = MaterialTheme.typography.headlineMedium,
            color = VaultCream,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.vault_setup_warning),
            style = MaterialTheme.typography.bodyMedium,
            color = VaultMuted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        VaultPasswordField(
            value = state.passphrase,
            onValueChange = viewModel::onPassphraseChange,
            label = stringResource(R.string.vault_passphrase),
        )
        VaultPasswordField(
            value = state.confirmPassphrase,
            onValueChange = viewModel::onConfirmPassphraseChange,
            label = stringResource(R.string.vault_confirm),
        )
        VaultErrorText(state.error)
        VaultPrimaryButton(
            onClick = viewModel::createVault,
            enabled = !state.busy,
            busy = state.busy,
            label = stringResource(R.string.vault_create),
        )
        Text(
            text = stringResource(R.string.vault_setup_note),
            style = MaterialTheme.typography.bodySmall,
            color = VaultMuted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun VaultUnlockContent(state: VaultUiState, viewModel: VaultViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(28.dp))
        VaultEmblem()
        Text(
            text = stringResource(R.string.vault_locked_title),
            style = MaterialTheme.typography.headlineMedium,
            color = VaultCream,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.vault_locked_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = VaultMuted,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        VaultPasswordField(
            value = state.passphrase,
            onValueChange = viewModel::onPassphraseChange,
            label = stringResource(R.string.vault_passphrase),
        )
        VaultErrorText(state.error)
        VaultPrimaryButton(
            onClick = viewModel::unlock,
            enabled = !state.busy,
            busy = state.busy,
            label = stringResource(R.string.vault_unlock),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.vault_auto_lock_note),
            style = MaterialTheme.typography.bodySmall,
            color = VaultMuted,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun VaultUnlockedContent(state: VaultUiState, viewModel: VaultViewModel) {
    var pendingDeleteId by rememberSaveable { mutableStateOf<String?>(null) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
        ) {
            Text(
                text = stringResource(R.string.vault_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = VaultMuted,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = stringResource(R.string.vault_item_count, state.items.size),
                style = MaterialTheme.typography.labelMedium,
                color = VaultBrass,
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = VaultSurface,
            border = BorderStroke(1.dp, VaultLine),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = state.newTitle,
                    onValueChange = viewModel::onNewTitleChange,
                    placeholder = { Text(stringResource(R.string.vault_add_title), color = VaultMuted) },
                    singleLine = true,
                    colors = vaultFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.newBody,
                    onValueChange = viewModel::onNewBodyChange,
                    placeholder = { Text(stringResource(R.string.vault_add_body), color = VaultMuted) },
                    minLines = 3,
                    colors = vaultFieldColors(),
                    modifier = Modifier.fillMaxWidth(),
                )
                VaultErrorText(state.error)
                VaultPrimaryButton(
                    onClick = viewModel::addItem,
                    enabled = !state.adding,
                    busy = state.adding,
                    label = stringResource(R.string.vault_add),
                )
            }
        }

        if (state.items.isEmpty()) {
            Text(
                text = stringResource(R.string.vault_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = VaultMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp, horizontal = 12.dp),
            )
        } else {
            state.items.forEach { item ->
                VaultItemCard(item = item, onDelete = { pendingDeleteId = item.id })
            }
        }
    }

    val deleteId = pendingDeleteId
    if (deleteId != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteId = null },
            title = { Text(stringResource(R.string.vault_delete_confirm_title)) },
            text = { Text(stringResource(R.string.vault_delete_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingDeleteId = null
                        viewModel.deleteItem(deleteId)
                    },
                ) {
                    Text(stringResource(R.string.vault_delete_action), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteId = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

@Composable
private fun VaultItemCard(item: VaultPlainItem, onDelete: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = VaultSurface,
        border = BorderStroke(1.dp, VaultLine),
    ) {
        Row(
            modifier = Modifier.padding(start = 0.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .width(3.dp)
                    .height(42.dp)
                    .background(VaultBrass, RoundedCornerShape(topEnd = 2.dp, bottomEnd = 2.dp)),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = VaultCream,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = item.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = VaultMuted,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = formatVaultDate(item.updatedAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = VaultBrass.copy(alpha = 0.8f),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Filled.Delete,
                    contentDescription = stringResource(R.string.vault_delete),
                    tint = VaultMuted,
                    modifier = Modifier.size(19.dp),
                )
            }
        }
    }
}

@Composable
private fun VaultPrimaryButton(
    onClick: () -> Unit,
    enabled: Boolean,
    busy: Boolean,
    label: String,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = VaultBrass,
            contentColor = VaultInk,
            disabledContainerColor = VaultLine,
            disabledContentColor = VaultMuted,
        ),
    ) {
        if (busy) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = VaultInk,
            )
        } else {
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun VaultPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
) {
    var visible by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        colors = vaultFieldColors(),
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
        trailingIcon = {
            TextButton(onClick = { visible = !visible }) {
                Text(
                    text = stringResource(
                        if (visible) R.string.vault_hide_password else R.string.vault_show_password,
                    ),
                    color = VaultBrass,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        },
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun vaultFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = VaultCream,
    unfocusedTextColor = VaultCream,
    cursorColor = VaultBrass,
    focusedBorderColor = VaultBrass,
    unfocusedBorderColor = VaultLine,
    focusedLabelColor = VaultBrass,
    unfocusedLabelColor = VaultMuted,
    focusedPlaceholderColor = VaultMuted,
    unfocusedPlaceholderColor = VaultMuted,
)

@Composable
private fun VaultErrorText(error: VaultError?) {
    if (error == null) return
    val message = when (error) {
        VaultError.TOO_SHORT -> stringResource(R.string.vault_err_short)
        VaultError.MISMATCH -> stringResource(R.string.vault_err_mismatch)
        VaultError.WRONG_PASSPHRASE -> stringResource(R.string.vault_err_wrong)
        VaultError.EMPTY_FIELDS -> stringResource(R.string.vault_err_empty)
        VaultError.GENERIC -> stringResource(R.string.vault_err_generic)
    }
    Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = VaultDanger,
    )
}

private val vaultDateFormatter: DateTimeFormatter =
    DateTimeFormatter.ofPattern("d MMM yyyy", Locale.getDefault())

private fun formatVaultDate(epochMillis: Long): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .format(vaultDateFormatter)
