package com.googsu.fpt.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

private val Context.serversDataStore: DataStore<Preferences> by preferencesDataStore(name = "servers")

class ServerRepository(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true }

    val servers: Flow<List<FtpServer>> = context.serversDataStore.data.map { prefs ->
        prefs[SERVER_IDS_KEY]?.split(",")?.filter { it.isNotEmpty() }?.mapNotNull { id ->
            prefs[stringPreferencesKey("server_$id")]?.let { json.decodeFromString<FtpServer>(it) }
        } ?: emptyList()
    }

    suspend fun addServer(server: FtpServer): FtpServer {
        val id = server.id.ifEmpty { UUID.randomUUID().toString() }
        val saved = server.copy(id = id)
        context.serversDataStore.edit { prefs ->
            val current = prefs[SERVER_IDS_KEY]?.split(",")?.filter { it.isNotEmpty() }?.toMutableList() ?: mutableListOf()
            if (id !in current) current.add(id)
            prefs[SERVER_IDS_KEY] = current.joinToString(",")
            prefs[stringPreferencesKey("server_$id")] = json.encodeToString(saved)
        }
        return saved
    }

    suspend fun removeServer(id: String) {
        context.serversDataStore.edit { prefs ->
            val current = prefs[SERVER_IDS_KEY]?.split(",")?.filter { it.isNotEmpty() }?.toMutableList() ?: mutableListOf()
            current.remove(id)
            prefs[SERVER_IDS_KEY] = current.joinToString(",")
            prefs.remove(stringPreferencesKey("server_$id"))
        }
    }

    suspend fun updateServer(server: FtpServer) {
        addServer(server)
    }

    companion object {
        private val SERVER_IDS_KEY = stringPreferencesKey("server_ids")
    }
}
