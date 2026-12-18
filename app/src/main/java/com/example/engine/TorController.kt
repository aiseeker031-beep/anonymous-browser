package com.example.engine

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.os.IBinder
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.torproject.jni.TorService

sealed class TorDaemonState {
    data object Off : TorDaemonState()
    data class Starting(val progress: Int, val message: String) : TorDaemonState()
    data class Running(val socksPort: Int) : TorDaemonState()
    data class Error(val message: String) : TorDaemonState()
}

/**
 * Manages embedded Tor multi-hop onion routing via info.guardianproject:tor-android (TorService).
 * Exposes live bootstrap status, local SOCKS5 port, and NEWNYM circuit rotation.
 */
class TorController(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow<TorDaemonState>(TorDaemonState.Off)
    val state: StateFlow<TorDaemonState> = _state.asStateFlow()

    private var torService: TorService? = null
    private var isBound = false
    private var receiverRegistered = false

    private val statusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != TorService.ACTION_STATUS) return
            val status = intent.getStringExtra(TorService.EXTRA_STATUS).orEmpty()
            when (status) {
                TorService.STATUS_ON -> {
                    val port = resolveSocksPort()
                    _state.value = TorDaemonState.Running(port)
                }
                TorService.STATUS_STARTING -> {
                    _state.value = TorDaemonState.Starting(45, "Building 3-hop Tor circuit...")
                }
                TorService.STATUS_STOPPING -> {
                    _state.value = TorDaemonState.Starting(10, "Closing Tor circuits...")
                }
                TorService.STATUS_OFF -> {
                    _state.value = TorDaemonState.Off
                }
            }
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as? TorService.LocalBinder
            torService = binder?.service
            isBound = torService != null
            val port = resolveSocksPort()
            if (port > 0 && _state.value is TorDaemonState.Starting) {
                _state.value = TorDaemonState.Running(port)
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isBound = false
            torService = null
            _state.value = TorDaemonState.Off
        }
    }

    fun startTor() {
        if (_state.value is TorDaemonState.Running || _state.value is TorDaemonState.Starting) {
            return
        }
        _state.value = TorDaemonState.Starting(15, "Starting embedded Tor daemon...")
        registerStatusReceiverIfNeeded()
        runCatching {
            val intent = Intent(appContext, TorService::class.java)
            appContext.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        }.onFailure { err ->
            _state.value = TorDaemonState.Error(
                err.localizedMessage ?: "Failed to bind TorService"
            )
        }
    }

    fun stopTor() {
        runCatching {
            if (isBound) {
                appContext.unbindService(serviceConnection)
                isBound = false
            }
        }
        runCatching {
            appContext.stopService(Intent(appContext, TorService::class.java))
        }
        torService = null
        unregisterStatusReceiverIfNeeded()
        _state.value = TorDaemonState.Off
    }

    /**
     * Requests a fresh Tor exit circuit (SIGNAL NEWNYM) on Burn / New Identity.
     */
    fun requestNewCircuit(onComplete: (Boolean) -> Unit = {}) {
        scope.launch {
            val rotated = runCatching {
                val control = torService?.torControlConnection
                if (control != null) {
                    control.signal("NEWNYM")
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
            onComplete(rotated)
        }
    }

    fun resolveSocksPort(): Int {
        val reported = runCatching { torService?.socksPort ?: -1 }.getOrDefault(-1)
        return if (reported in 1..65535) reported else DEFAULT_TOR_SOCKS_PORT
    }

    private fun registerStatusReceiverIfNeeded() {
        if (receiverRegistered) return
        runCatching {
            ContextCompat.registerReceiver(
                appContext,
                statusReceiver,
                IntentFilter(TorService.ACTION_STATUS),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            receiverRegistered = true
        }
    }

    private fun unregisterStatusReceiverIfNeeded() {
        if (!receiverRegistered) return
        runCatching { appContext.unregisterReceiver(statusReceiver) }
        receiverRegistered = false
    }

    fun shutdown() {
        stopTor()
    }

    companion object {
        const val DEFAULT_TOR_SOCKS_PORT = 9050
    }
}
