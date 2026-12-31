package com.m3vpn.app.presentation.servers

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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.unit.dp
import com.m3vpn.app.R
import com.m3vpn.app.domain.model.Server
import com.m3vpn.app.domain.parser.ParsedServerConfig
import com.m3vpn.app.domain.parser.ServerConfigParser
import com.m3vpn.app.domain.repository.ServerRepository
import com.m3vpn.app.ui.components.M3SectionTitle
import com.m3vpn.app.ui.components.M3SurfaceCard
import java.util.UUID

@Composable
fun ServersScreen(
    repository: ServerRepository,
    selectedServerId: String?,
    onSelectServer: (String?) -> Unit
) {
    val servers by repository.observeServerSummaries().collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var searchQuery by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var editingServer by remember { mutableStateOf<Server?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var serverPendingDelete by remember { mutableStateOf<Server?>(null) }

    val visibleServers by remember(servers, searchQuery, favoritesOnly) { derivedStateOf { servers.filter { server ->
        val query = searchQuery.trim()
        val matchesQuery = server.name.contains(query, ignoreCase = true) ||
            server.protocol.contains(query, ignoreCase = true)
        matchesQuery && (!favoritesOnly || server.favorite)
    } } }

    var editId by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(editId) {
        editId?.let { id ->
            val full = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { repository.getServer(id) }
            if (editId == id && full != null) { editingServer = full; showEditor = true }
            if (editId == id) editId = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            M3SectionTitle(text = stringResource(R.string.section_servers_title))
            Button(onClick = {
                editingServer = null
                showEditor = true
            }) {
                Text(stringResource(R.string.servers_add))
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.servers_search)) },
            singleLine = true
        )

        FilterChip(
            selected = favoritesOnly,
            onClick = { favoritesOnly = !favoritesOnly },
            label = { Text(stringResource(R.string.servers_favorites_filter)) }
        )

        if (servers.isEmpty()) {
            M3SurfaceCard {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.servers_empty_title),
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = stringResource(R.string.servers_empty_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = {
                        editingServer = null
                        showEditor = true
                    }) {
                        Text(stringResource(R.string.servers_add_first))
                    }
                }
            }
        } else if (visibleServers.isEmpty()) {
            M3SurfaceCard {
                Text(
                    text = stringResource(
                        if (favoritesOnly) R.string.servers_no_favorites
                        else R.string.servers_no_search_results
                    ),
                    modifier = Modifier.padding(20.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Text(
                text = stringResource(R.string.servers_count, visibleServers.size),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(visibleServers, key = { it.id }, contentType = { "server" }) { server ->
                    ServerCard(
                        server = server,
                        isFavorite = server.favorite,
                        isSelected = server.id == selectedServerId,
                        onSelect = { onSelectServer(server.id) },
                        onFavorite = { scope.launch { repository.setFavorite(server.id, !server.favorite) } },
                        onEdit = {
                            editId = server.id
                        },
                        onDelete = { serverPendingDelete = server }
                    )
                }
            }
        }
    }

    if (showEditor) {
        ServerEditorDialog(
            initialServer = editingServer,
            onDismiss = { showEditor = false },
            onSave = { name, parsedConfig ->
                val current = editingServer
                val serverName = name.trim().ifBlank { parsedConfig.suggestedName }
                val updated = if (current == null) {
                    Server(id = UUID.randomUUID().toString(), name = serverName,
                        protocol = parsedConfig.protocol, config = parsedConfig.rawConfig)
                } else {
                    current.copy(name = serverName, protocol = parsedConfig.protocol,
                        config = parsedConfig.rawConfig)
                }
                scope.launch {
                    runCatching {
                        repository.saveServer(updated, favorite = current?.favorite ?: false, isManual = true)
                    }.onSuccess { showEditor = false }
                }
            }
        )
    }

    serverPendingDelete?.let { server ->
        AlertDialog(
            onDismissRequest = { serverPendingDelete = null },
            title = { Text(stringResource(R.string.servers_delete_title)) },
            text = { Text(stringResource(R.string.servers_delete_message, server.name)) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        runCatching { repository.deleteServer(server.id) }
                            .onSuccess {
                                if (selectedServerId == server.id) onSelectServer(null)
                                serverPendingDelete = null
                            }
                    }
                }) {
                    Text(stringResource(R.string.servers_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { serverPendingDelete = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun ServerCard(
    server: Server,
    isFavorite: Boolean,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onFavorite: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    M3SurfaceCard {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(server.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        server.protocol,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isSelected) {
                        Text(
                            stringResource(R.string.servers_selected),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                TextButton(onClick = onFavorite) {
                    Text(if (isFavorite) "★" else "☆")
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (!isSelected) {
                    TextButton(onClick = onSelect) {
                        Text(stringResource(R.string.servers_select))
                    }
                }
                TextButton(onClick = onEdit) {
                    Text(stringResource(R.string.servers_edit))
                }
                TextButton(onClick = onDelete) {
                    Text(stringResource(R.string.servers_delete))
                }
            }
        }
    }
}

@Composable
private fun ServerEditorDialog(
    initialServer: Server?,
    onDismiss: () -> Unit,
    onSave: (String, ParsedServerConfig) -> Unit
) {
    var name by remember(initialServer?.id) { mutableStateOf(initialServer?.name.orEmpty()) }
    var config by remember(initialServer?.id) { mutableStateOf(initialServer?.config.orEmpty()) }
    var parseError by remember(initialServer?.id) { mutableStateOf(false) }
    var clipboardEmpty by remember(initialServer?.id) { mutableStateOf(false) }
    val clipboardManager = LocalClipboardManager.current

    val parsedConfig = remember(config) {
        if (config.isBlank()) null else runCatching { ServerConfigParser.parse(config) }.getOrNull()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (initialServer == null) R.string.servers_add_title
                    else R.string.servers_edit_title
                )
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = {
                        val pasted = clipboardManager.getText()?.text.orEmpty()
                        if (pasted.isBlank()) {
                            clipboardEmpty = true
                        } else {
                            config = pasted
                            parseError = false
                            clipboardEmpty = false
                        }
                    }) {
                        Text(stringResource(R.string.subscription_paste))
                    }
                }
                if (clipboardEmpty) {
                    Text(
                        text = stringResource(R.string.servers_clipboard_empty),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                OutlinedTextField(
                    value = config,
                    onValueChange = {
                        config = it
                        parseError = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.servers_config_input)) },
                    placeholder = { Text(stringResource(R.string.servers_config_hint)) },
                    minLines = 4,
                    maxLines = 7
                )

                if (parsedConfig != null) {
                    Text(
                        text = stringResource(R.string.servers_detected_protocol, parsedConfig.protocol),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else if (config.isNotBlank() || parseError) {
                    Text(
                        text = stringResource(R.string.servers_invalid_config),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.servers_name_optional)) },
                    placeholder = {
                        Text(parsedConfig?.suggestedName ?: stringResource(R.string.servers_name_auto))
                    },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsed = runCatching { ServerConfigParser.parse(config) }.getOrNull()
                    if (parsed == null) {
                        parseError = true
                    } else {
                        onSave(name, parsed)
                    }
                },
                enabled = parsedConfig != null
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
