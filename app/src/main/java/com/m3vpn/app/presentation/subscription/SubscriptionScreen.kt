package com.m3vpn.app.presentation.subscription

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m3vpn.app.R
import com.m3vpn.app.data.subscription.SubscriptionRefreshService
import com.m3vpn.app.data.subscription.RefreshResult
import com.m3vpn.app.ui.components.M3SectionTitle
import com.m3vpn.app.ui.components.M3SurfaceCard
import com.m3vpn.app.domain.model.Subscription
import com.m3vpn.app.domain.repository.SubscriptionRepository
import java.net.URI
import java.util.Date
import java.text.DateFormat
import java.util.UUID

@Composable
fun SubscriptionScreen(repository: SubscriptionRepository, refreshService: SubscriptionRefreshService) {
    val subscriptions by repository.observeSubscriptions().collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var refreshResults by remember { mutableStateOf<Map<String, RefreshResult>>(emptyMap()) }
    var refreshing by remember { mutableStateOf(false) }
    fun refresh(ids: List<String>) {
        if (refreshing) return
        refreshing = true
        scope.launch {
            try {
                for (id in ids) {
                    val result = refreshService.refresh(id)
                    refreshResults = refreshResults + (id to result)
                }
            } finally { refreshing = false }
        }
    }
    var showAddDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Subscription?>(null) }
    var saveError by remember { mutableStateOf<Int?>(null) }
    var pendingDelete by remember { mutableStateOf<Subscription?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .padding(horizontal = 24.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Keep the primary action in the non-scrolling header, with a full row
        // of its own so title length, font scale and RTL cannot push it off-screen.
        M3SectionTitle(text = stringResource(R.string.section_subscription_title))
        Button(
            modifier = Modifier.fillMaxWidth().testTag("subscription_add"),
            onClick = { showAddDialog = true }
        ) {
            Text(stringResource(R.string.subscription_add))
        }

        Text(
            text = stringResource(R.string.subscription_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (subscriptions.isEmpty()) {
            M3SurfaceCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.subscription_empty_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.subscription_empty_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = { showAddDialog = true }) {
                        Text(stringResource(R.string.subscription_add_first))
                    }
                }
            }
        } else {
            Text(
                text = stringResource(R.string.subscription_count, subscriptions.size),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(onClick = { refresh(subscriptions.map { it.id }) }, enabled = !refreshing) {
                Text(stringResource(if (refreshing) R.string.subscription_refreshing else R.string.subscription_refresh_all))
            }
            LazyColumn(
                modifier = Modifier.weight(1f, fill = true).fillMaxWidth().clipToBounds().testTag("subscription_list"),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(subscriptions, key = { it.id }) { item ->
                    M3SurfaceCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(item.name, style = MaterialTheme.typography.titleMedium)
                            Text(stringResource(R.string.subscription_server_count, item.serverCount), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(runCatching { URI(item.url).host }.getOrNull().orEmpty(), style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = stringResource(R.string.subscription_url_hidden),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = item.updatedAt?.let { stringResource(R.string.subscription_refreshed_at, DateFormat.getDateTimeInstance().format(Date(it))) } ?: stringResource(R.string.subscription_not_refreshed),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            refreshResults[item.id]?.let { result ->
                                if (result.errorCode == null) {
                                    Text(
                                        text = stringResource(R.string.subscription_import_counts, result.serverCount + result.rejectedCount + result.duplicateCount, result.serverCount, result.duplicateCount, result.rejectedCount),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text("Protocols: " + result.protocolCounts.toSortedMap().entries.joinToString { "${it.key}: ${it.value}" }, style = MaterialTheme.typography.bodySmall)
                                    if (result.rejectionReasons.isNotEmpty()) Text("Rejected reasons: " + result.rejectionReasons.entries.sortedByDescending { it.value }.joinToString { "${it.key}: ${it.value}" }, style = MaterialTheme.typography.bodySmall)
                                }
                                Text(
                                    text = if (result.errorCode != null) stringResource(R.string.subscription_refresh_failed) else stringResource(R.string.subscription_refresh_success, result.serverCount),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (result.errorCode != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(enabled = !refreshing, onClick = {
                                    refresh(listOf(item.id))
                                }) {
                                    Text(stringResource(R.string.subscription_refresh))
                                }
                                TextButton(onClick = { saveError = null; editing = item }) { Text(stringResource(R.string.subscription_edit)) }
                                TextButton(onClick = { pendingDelete = item }) {
                                    Text(stringResource(R.string.servers_delete))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog || editing != null) {
        AddSubscriptionDialog(
            existingUrls = subscriptions.filter { it.id != editing?.id }.map { it.url },
            initial = editing,
            saveError = saveError,
            onDismiss = { showAddDialog = false; editing = null; saveError = null },
            onAdd = { url, name ->
                scope.launch {
                    runCatching {
                        val current = editing
                        if (current == null) repository.addSubscription(Subscription(UUID.randomUUID().toString(), name, url))
                        else repository.updateSubscription(current.id, name, url)
                    }.onSuccess { showAddDialog = false; editing = null; saveError = null }
                     .onFailure { saveError = if (it.message == "duplicate_subscription_url") R.string.subscription_duplicate_url else R.string.subscription_save_error }
                }
            }
        )
    }

    pendingDelete?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.subscription_delete_title)) },
            text = { Text(stringResource(R.string.subscription_delete_message, item.name)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        runCatching { repository.deleteSubscription(item.id) }
                            .onSuccess { pendingDelete = null }
                    }
                }) {
                    Text(stringResource(R.string.servers_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun AddSubscriptionDialog(
    existingUrls: List<String>,
    initial: Subscription?,
    saveError: Int?,
    onDismiss: () -> Unit,
    onAdd: (String, String) -> Unit
) {
    var url by remember(initial?.id) { mutableStateOf(TextFieldValue(initial?.url.orEmpty())) }
    val clipboard = LocalClipboardManager.current
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var validationMessage by remember { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(if (initial == null) R.string.subscription_add_title else R.string.subscription_edit_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it; validationMessage = null },
                    modifier = Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.subscription_name)) },
                    placeholder = { Text(stringResource(R.string.subscription_name_hint)) }, singleLine = true)
                OutlinedTextField(
                    value = url,
                    onValueChange = {
                        url = it
                        validationMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.subscription_url_label)) },
                    placeholder = { Text(stringResource(R.string.subscription_url_hint)) },
                    singleLine = true,
                    trailingIcon = {
                        TextButton(onClick = {
                            clipboard.getText()?.text?.let { pasted ->
                                url = TextFieldValue(pasted, TextRange(pasted.length))
                                validationMessage = null
                            }
                        }) { Text(stringResource(R.string.subscription_paste)) }
                    }
                )
                (validationMessage ?: saveError)?.let { messageRes ->
                    Text(
                        text = stringResource(messageRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val normalized = url.text.trim()
                val parsed = runCatching { URI(normalized) }.getOrNull()
                when {
                    parsed == null || !parsed.scheme.equals("https", ignoreCase = true) ||
                        parsed.host.isNullOrBlank() -> {
                        validationMessage = R.string.subscription_invalid_url
                    }
                    existingUrls.any { it.equals(normalized, ignoreCase = true) } -> {
                        validationMessage = R.string.subscription_duplicate_url
                    }
                    else -> onAdd(normalized, name.trim().ifBlank { parsed.host })
                }
            }) {
                Text(stringResource(if (initial == null) R.string.subscription_add else R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
