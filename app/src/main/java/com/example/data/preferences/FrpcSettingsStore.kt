package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.FrpcGlobalConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.blockHostDataStore: DataStore<Preferences> by preferencesDataStore(name = "blockhost_settings")

class FrpcSettingsStore(private val context: Context) {
    private object Keys {
        val SERVER_ADDR = stringPreferencesKey("frpc_server_addr")
        val SERVER_PORT = intPreferencesKey("frpc_server_port")
        val AUTH_TOKEN = stringPreferencesKey("frpc_auth_token")
        val TLS_ENABLED = booleanPreferencesKey("frpc_tls_enabled")
        val TRANSPORT_PROTO = stringPreferencesKey("frpc_transport_protocol")
        val ADMIN_ENABLED = booleanPreferencesKey("frpc_admin_enabled")
        val ADMIN_ADDR = stringPreferencesKey("frpc_admin_addr")
        val ADMIN_PORT = intPreferencesKey("frpc_admin_port")
        val CUSTOM_BINARY_PATH = stringPreferencesKey("frpc_custom_binary_path")
        val DARK_THEME = booleanPreferencesKey("app_dark_theme")
    }

    val configFlow: Flow<FrpcGlobalConfig> = context.blockHostDataStore.data.map { prefs ->
        FrpcGlobalConfig(
            serverAddr = prefs[Keys.SERVER_ADDR].orEmpty(),
            serverPort = prefs[Keys.SERVER_PORT] ?: 7000,
            authToken = prefs[Keys.AUTH_TOKEN].orEmpty(),
            tlsEnabled = prefs[Keys.TLS_ENABLED] ?: true,
            transportProtocol = prefs[Keys.TRANSPORT_PROTO] ?: "tcp",
            adminEnabled = prefs[Keys.ADMIN_ENABLED] ?: false,
            adminAddr = prefs[Keys.ADMIN_ADDR] ?: "127.0.0.1",
            adminPort = prefs[Keys.ADMIN_PORT] ?: 7400,
            customBinaryPath = prefs[Keys.CUSTOM_BINARY_PATH].orEmpty(),
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
        )
    }

    suspend fun updateGlobalConfig(config: FrpcGlobalConfig) {
        context.blockHostDataStore.edit { prefs ->
            prefs[Keys.SERVER_ADDR] = config.serverAddr.trim()
            prefs[Keys.SERVER_PORT] = config.serverPort.coerceIn(1, 65535)
            prefs[Keys.AUTH_TOKEN] = config.authToken.trim()
            prefs[Keys.TLS_ENABLED] = config.tlsEnabled
            prefs[Keys.TRANSPORT_PROTO] = config.transportProtocol
            prefs[Keys.ADMIN_ENABLED] = config.adminEnabled
            prefs[Keys.ADMIN_ADDR] = config.adminAddr.trim().ifBlank { "127.0.0.1" }
            prefs[Keys.ADMIN_PORT] = config.adminPort.coerceIn(1, 65535)
            prefs[Keys.CUSTOM_BINARY_PATH] = config.customBinaryPath.trim()
            prefs[Keys.DARK_THEME] = config.darkTheme
        }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.blockHostDataStore.edit { prefs ->
            prefs[Keys.DARK_THEME] = enabled
        }
    }
}
