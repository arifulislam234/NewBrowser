package com.newbrowser.app

import android.content.Context
import com.wireguard.android.backend.GoBackend
import com.wireguard.android.backend.Tunnel
import com.wireguard.config.Config
import java.io.InputStream

class WireGuardManager(
    context: Context,
    private val onStateChanged: (Tunnel.State) -> Unit
) {
    private val backend = GoBackend(context.applicationContext)

    private var config: Config? = null

    private val tunnel = object : Tunnel {
        override fun getName(): String = "newbrowser"

        override fun onStateChange(newState: Tunnel.State) {
            onStateChanged(newState)
        }
    }

    fun importConfig(input: InputStream) {
        config = input.use { Config.parse(it) }
    }

    fun hasConfig(): Boolean = config != null

    fun connect() {
        val savedConfig = config
            ?: throw IllegalStateException("Import a WireGuard configuration first")

        backend.setState(tunnel, Tunnel.State.UP, savedConfig)
    }

    fun disconnect() {
        backend.setState(tunnel, Tunnel.State.DOWN, null)
    }

    fun isConnected(): Boolean {
        return backend.getState(tunnel) == Tunnel.State.UP
    }
}
