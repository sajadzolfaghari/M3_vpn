package com.m3vpn.app.presentation.servers

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.m3vpn.app.R
import com.m3vpn.app.domain.model.Server
import com.m3vpn.app.ui.components.M3SectionTitle
import com.m3vpn.app.ui.components.M3SurfaceCard
import java.util.UUID

private val supportedProtocols = listOf("VLESS", "VMess", "Trojan", "Shadowsocks")

@Composable
fun ServersScreen() {
    // Temporary in-memory state for the screen stage. Room persistence is implemented in stage 09.
    val servers = remember { mutableStateListOf<Server>() }
    val favorites = remember { mutableStateListOf<String>() }
    var searchQuery by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var editingServer by remember { mutableStateOf<Server?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var serverPendingDelete by remember { mutableStateOf<Server?>(null) }

    val visibleServers = servers.filter { server ->
        val matchesQuery = server.name.contains(searchQuery.trim(), ignoreCase = true) ||
            server.protocol.contains(searchQuery.trim(), ignoreCase = true)
        matchesQuery && (!favoritesOnly || server.id in favorites)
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
                items(visibleServers, key = { it.id }) { server ->
                    ServerCard(
                        server = server,
                        isFavorite = server.id in favorites,
                        onFavorite = {
                            if (server.id in favorites) favorites.remove(server.id)
                            else favorites.add(server.id)
                        },
                        onEdit = {
                            editingServer = server
                            showEditor = true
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
            onSave = { name, protocol ->
                val current = editingServer
                if (current == null) {
                    servers.add(Server(UUID.randomUUID().toString(), name, protocol))
                } else {
                    val index = servers.indexOfFirst { it.id == current.id }
                    if (index >= 0) servers[index] = current.copy(name = name, protocol = protocol)
                }
                showEditor = false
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
                    servers.removeAll { it.id == server.id }
                    favorites.remove(server.id)
                    serverPendingDelete = null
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
                }
                TextButton(onClick = onFavorite) {
                    Text(if (isFavorite) "★" else "☆")
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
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
    onSave: (String, String) -> Unit
) {
    var name by remember(initialServer?.id) { mutableStateOf(initialServer?.name.orEmpty()) }
    var protocol by remember(initialServer?.id) {
        mutableStateOf(initialServer?.protocol ?: supportedProtocols.first())
    }
    val isValid = name.isNotBlank()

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
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.servers_name)) },
                    singleLine = true
                )
                Text(
                    text = stringResource(R.string.servers_protocol),
                    style = MaterialTheme.typography.labelLarge
                )
                supportedProtocols.forEach { option ->
                    FilterChip(
                        selected = protocol == option,
                        onClick = { protocol = option },
                        label = { Text(option) }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name.trim(), protocol) },
                enabled = isValid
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
