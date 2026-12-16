package id.laprax.linefollower

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import id.laprax.linefollower.ble.LfBle
import id.laprax.linefollower.ble.Protocol
import id.laprax.linefollower.ble.Protocol.Turn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LfViewModel(app: Application) : AndroidViewModel(app) {

    data class DeviceEntry(val name: String, val address: String, val rssi: Int)

    data class UiState(
        val connection: LfBle.State = LfBle.State.Idle,
        val devices: List<DeviceEntry> = emptyList(),
        val frame: Protocol.SensorFrame? = null,
        val status: Protocol.RobotStatus? = null,
        val calib: Map<Int, Protocol.CalibRow> = emptyMap(),
        val calibValid: Boolean? = null,
        val route: List<Turn> = emptyList(),
        val side: Char = 'R',
        val tuning: Protocol.Tuning? = null,
        val firmware: String? = null,
        val log: List<String> = emptyList(),
    ) {
        val connected: Boolean get() = connection is LfBle.State.Connected
    }

    companion object {
        const val MAX_ROUTE = 16
    }

    private val ble = LfBle(app)
    private var pendingBase: Int? = null
    private val _state = MutableStateFlow(UiState())
    val state: StateFlow<UiState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            ble.events.collect { onEvent(it) }
        }
    }

    // ---------------------------------------------------------------- izin

    fun requiredPermissions(): Array<String> = ble.requiredPermissions()

    fun hasPermissions(): Boolean = ble.hasPermissions()

    fun reportPermissionDenied() = note("Izin Bluetooth ditolak")

    // --------------------------------------------------------------- scan

    fun scan() {
        _state.update { it.copy(devices = emptyList()) }
        ble.startScan()
    }

    fun stopScan() = ble.stopScan()

    fun connect(address: String) = ble.connect(address)

    fun disconnect() = ble.disconnect()

    // ------------------------------------------------------------ perintah

    fun startStop() = send(Protocol.start())

    fun setSide(side: Char) {
        _state.update { it.copy(side = side) }
        send(Protocol.setSide(side))
    }

    fun addTurn(turn: Turn) = _state.update { s ->
        if (s.route.size >= MAX_ROUTE) {
            note("Maksimal $MAX_ROUTE langkah route")
            s
        } else {
            s.copy(route = s.route + turn)
        }
    }

    fun removeTurn(index: Int) = _state.update {
        val list = it.route.toMutableList()
        if (index in list.indices) list.removeAt(index)
        it.copy(route = list)
    }

    fun moveTurn(index: Int, delta: Int) = _state.update {
        val list = it.route.toMutableList()
        val target = index + delta
        if (index in list.indices && target in list.indices) {
            val tmp = list[index]
            list[index] = list[target]
            list[target] = tmp
        }
        it.copy(route = list)
    }

    fun clearRoute() = _state.update { it.copy(route = emptyList()) }

    fun sendRoute() {
        val route = _state.value.route
        if (route.isEmpty()) {
            note("Route kosong")
            return
        }
        send(Protocol.setRoute(route))
        send(Protocol.saveRoute())
    }

    fun requestRoute() = send("route")

    fun resetRoute() = send(Protocol.resetRoute())

    fun requestCalib() = send(Protocol.calRefresh())

    fun markWhite() = send(Protocol.calWhite())

    fun markBlack() = send(Protocol.calBlack())

    fun markWhiteChannel(ch: Int) = send(Protocol.calWhite(ch))

    fun markBlackChannel(ch: Int) = send(Protocol.calBlack(ch))

    fun setCalibChannel(ch: Int, min: Int, max: Int, thr: Int) {
        if (!_state.value.connected) {
            note("Belum terhubung")
            return
        }
        ble.send(Protocol.calSet(ch, min, max))
        ble.send(Protocol.calThreshold(ch, thr))
    }

    fun setThresholdAll(thr: Int) = send(Protocol.calThreshold(thr))

    fun saveCalib() = send(Protocol.calSave())

    fun resetCalib() = send(Protocol.calReset())

    fun applyTuning(kp: Float, ki: Float, kd: Float) = send(Protocol.tuning(kp, ki, kd))

    fun applyBase(pwm: Int) = send(Protocol.base(pwm))

    fun applyTuningAndBase(kp: Float, ki: Float, kd: Float, base: Int) {
        if (!_state.value.connected) {
            note("Belum terhubung")
            return
        }
        pendingBase = base
        ble.send(Protocol.tuning(kp, ki, kd))
        ble.send(Protocol.base(base))
    }

    fun saveTuningAndBase(kp: Float, ki: Float, kd: Float, base: Int) {
        if (!_state.value.connected) {
            note("Belum terhubung")
            return
        }
        pendingBase = base
        ble.send(Protocol.tuning(kp, ki, kd))
        ble.send(Protocol.base(base))
        ble.send(Protocol.saveTuning())
    }

    fun resetTuning() {
        pendingBase = null
        send(Protocol.resetTuning())
    }

    fun resetAll() {
        pendingBase = null
        send(Protocol.resetAll())
    }

    // -------------------------------------------------------------- event

    private fun send(command: String) {
        if (!_state.value.connected) {
            note("Belum terhubung")
            return
        }
        ble.send(command)
    }

    private fun onEvent(event: LfBle.Event) {
        when (event) {
            is LfBle.Event.Found -> _state.update { s ->
                val entry = DeviceEntry(event.name, event.address, event.rssi)
                val others = s.devices.filterNot { it.address == entry.address }
                s.copy(devices = (others + entry).sortedByDescending { it.rssi })
            }

            LfBle.Event.ScanDone -> Unit

            is LfBle.Event.StateChanged -> {
                _state.update { it.copy(connection = event.state) }
                if (event.state is LfBle.State.Connected) {
                    // Satu perintah dump mengirim #R, #P, dan #K sekaligus.
                    ble.send(Protocol.stream(true))
                    ble.send("d")
                }
                if (event.state is LfBle.State.Idle || event.state is LfBle.State.Failed) {
                    pendingBase = null
                    _state.update {
                        it.copy(
                            frame = null,
                            status = null,
                            calibValid = null,
                            firmware = null,
                        )
                    }
                }
                if (event.state is LfBle.State.Failed) {
                    note((event.state as LfBle.State.Failed).reason)
                }
            }

            is LfBle.Event.Line -> onLine(event.text)
        }
    }

    private fun onLine(line: String) {
        when (val event = Protocol.parse(line)) {
            is Protocol.Event.Hello -> _state.update { it.copy(firmware = event.version) }

            is Protocol.Event.Sensors -> _state.update { it.copy(frame = event.frame) }

            is Protocol.Event.Status -> _state.update { it.copy(status = event.status) }

            is Protocol.Event.Calib -> _state.update { s ->
                s.copy(calib = s.calib + (event.row.channel to event.row))
            }

            is Protocol.Event.CalibValid -> _state.update {
                it.copy(calibValid = event.valid)
            }

            is Protocol.Event.Route -> _state.update {
                it.copy(route = event.info.turns, side = event.info.side)
            }

            is Protocol.Event.TuningEvent -> _state.update { s ->
                val expectedBase = pendingBase
                val merged = if (expectedBase != null && event.tuning.base != expectedBase) {
                    event.tuning.copy(base = expectedBase)
                } else {
                    pendingBase = null
                    event.tuning
                }
                s.copy(tuning = merged)
            }

            is Protocol.Event.Ok -> note("OK ${event.message}".trim())

            is Protocol.Event.Err -> note("Ditolak: ${event.message}")

            is Protocol.Event.Unknown -> Unit
        }
    }

    private fun note(message: String) {
        _state.update { s ->
            s.copy(log = (s.log + message).takeLast(40))
        }
    }

    override fun onCleared() {
        ble.disconnect()
        super.onCleared()
    }
}