package id.laprax.linefollower.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.laprax.linefollower.LfViewModel
import id.laprax.linefollower.ble.LfBle
import id.laprax.linefollower.ble.Protocol
import id.laprax.linefollower.ble.Protocol.Turn

private val GREEN = Color(0xFF6FBF73)
private val RED = Color(0xFFE06C5A)
private val AMBER = Color(0xFFE9B44C)

@Composable
fun LfApp(vm: LfViewModel, onNeedPermission: () -> Unit) {
    val state by vm.state.collectAsState()
    var tab by remember { mutableIntStateOf(0) }

    val tabs = listOf("Hubung", "Kalibrasi", "Route", "Jalan", "Tuning")

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Header(state)

        ScrollableTabRow(
            selectedTabIndex = tab,
            edgePadding = 8.dp,
            containerColor = MaterialTheme.colorScheme.background,
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = index == tab,
                    onClick = { tab = index },
                    text = { Text(title, fontSize = 14.sp) },
                )
            }
        }

        Box(Modifier.weight(1f)) {
            when (tab) {
                0 -> ConnectTab(state, vm, onNeedPermission)
                1 -> CalibTab(state, vm)
                2 -> RouteTab(state, vm)
                3 -> RunTab(state, vm)
                else -> TuneTab(state, vm)
            }
        }
    }
}

// ------------------------------------------------------------------ header

@Composable
private fun Header(state: LfViewModel.UiState) {
    val (label, color) = when (val c = state.connection) {
        is LfBle.State.Connected -> c.name to GREEN
        is LfBle.State.Connecting -> "Menyambung ${c.name}" to AMBER
        LfBle.State.Scanning -> "Mencari..." to AMBER
        is LfBle.State.Failed -> c.reason to RED
        LfBle.State.Idle -> "Belum terhubung" to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                "LF Dashboard",
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                state.firmware?.let { "firmware $it" } ?: "line follower",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(8.dp)
                    .background(color, RoundedCornerShape(4.dp))
            )
            Spacer(Modifier.width(8.dp))
            Text(label, fontSize = 12.sp, color = color, textAlign = TextAlign.End)
        }
    }
}

// -------------------------------------------------------------- hubungkan

@Composable
private fun ConnectTab(
    state: LfViewModel.UiState,
    vm: LfViewModel,
    onNeedPermission: () -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        if (state.connected) {
            val name = (state.connection as? LfBle.State.Connected)?.name ?: "LF"
            Card(
                Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(name, fontWeight = FontWeight.SemiBold, fontSize = 18.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Terhubung. Route, kalibrasi, dan kontrol aktif.",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = { vm.disconnect() }, modifier = Modifier.fillMaxWidth()) {
                Text("Putuskan")
            }
            Spacer(Modifier.height(24.dp))
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = {
                    if (!vm.hasPermissions()) onNeedPermission() else vm.scan()
                },
                modifier = Modifier.weight(1f),
            ) {
                Text(if (state.connection is LfBle.State.Scanning) "Mencari..." else "Cari robot")
            }
            if (state.connection is LfBle.State.Scanning) {
                Spacer(Modifier.width(12.dp))
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            }
        }

        Spacer(Modifier.height(16.dp))

        if (state.devices.isEmpty()) {
            Text(
                "Belum ada robot ditemukan.\nNyalakan robot, lalu tekan Cari robot.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(state.devices, key = { _, d -> d.address }) { _, device ->
                    Card(
                        Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                    ) {
                        Row(
                            Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(device.name, fontWeight = FontWeight.Medium)
                                Text(
                                    "${device.rssi} dBm",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            FilledTonalButton(onClick = { vm.connect(device.address) }) {
                                Text("Sambung")
                            }
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------- kalibrasi

@Composable
private fun CalibTab(state: LfViewModel.UiState, vm: LfViewModel) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text("Langkah", fontWeight = FontWeight.SemiBold)
        Text(
            "1. Taruh sensor di atas kertas putih, tekan Simpan PUTIH.\n" +
                "2. Taruh di atas garis hitam, tekan Simpan HITAM.\n" +
                "3. Tekan Simpan ke robot.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(16.dp))

        SensorBars(state.frame, height = 110.dp)

        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { vm.markWhite() }, modifier = Modifier.weight(1f)) {
                Text("Simpan PUTIH", fontSize = 12.sp)
            }
            Button(onClick = { vm.markBlack() }, modifier = Modifier.weight(1f)) {
                Text("Simpan HITAM", fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(8.dp))

        Button(
            onClick = { vm.saveCalib() },
            modifier = Modifier.fillMaxWidth(),
            enabled = state.calibValid == true,
        ) {
            Text("Simpan ke robot")
        }

        Spacer(Modifier.height(8.dp))

        OutlinedButton(onClick = { vm.requestCalib() }, modifier = Modifier.fillMaxWidth()) {
            Text("Baca kalibrasi dari robot")
        }

        Spacer(Modifier.height(16.dp))

        when (state.calibValid) {
            true -> Banner("Kalibrasi valid", GREEN)
            false -> Banner("Belum valid — span terlalu kecil di salah satu kanal", RED)
            null -> Banner("Kalibrasi belum dibaca", MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (state.calib.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            Card(colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surface)) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        Cell("CH", 1f, true)
                        Cell("MIN", 1f, true)
                        Cell("MAX", 1f, true)
                        Cell("SPAN", 1f, true)
                    }
                    HorizontalDivider(Modifier.padding(vertical = 6.dp))
                    state.calib.toSortedMap().forEach { (ch, row) ->
                        Row(Modifier.fillMaxWidth()) {
                            Cell(ch.toString(), 1f, false)
                            Cell(row.min.toString(), 1f, false)
                            Cell(row.max.toString(), 1f, false)
                            Cell(
                                row.span.toString(),
                                1f,
                                false,
                                if (row.span >= 250) GREEN else RED,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ route

@Composable
private fun RouteTab(state: LfViewModel.UiState, vm: LfViewModel) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Sisi start", modifier = Modifier.weight(1f), fontSize = 14.sp)
            OutlinedButton(
                onClick = { vm.setSide(if (state.side == 'R') 'L' else 'R') },
            ) {
                Text(if (state.side == 'R') "KANAN" else "KIRI")
            }
        }

        Spacer(Modifier.height(16.dp))

        Text("Tambah persimpangan", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))

        // Susunan silang: atas lurus, tengah kiri/kanan, bawah finish.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TurnButton("↑", "Lurus", { vm.addTurn(Turn.STRAIGHT) })
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        ) {
            TurnButton("←", "Kiri", { vm.addTurn(Turn.LEFT) })
            TurnButton("→", "Kanan", { vm.addTurn(Turn.RIGHT) })
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            TurnButton("↓", "Finish", { vm.addTurn(Turn.FINISH) })
        }

        Spacer(Modifier.height(20.dp))

        Text("Urutan (${state.route.size})", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))

        if (state.route.isEmpty()) {
            Text(
                "Belum ada langkah.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            state.route.forEachIndexed { index, turn ->
                Row(
                    Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${index + 1}.",
                        modifier = Modifier.width(28.dp),
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "${symbol(turn)}  ${label(turn)}",
                        modifier = Modifier.weight(1f),
                        fontSize = 15.sp,
                    )
                    MiniButton("↑") { vm.moveTurn(index, -1) }
                    MiniButton("↓") { vm.moveTurn(index, 1) }
                    MiniButton("✕") { vm.removeTurn(index) }
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        Button(onClick = { vm.sendRoute() }, modifier = Modifier.fillMaxWidth()) {
            Text("Kirim + simpan ke robot")
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.requestRoute() }, modifier = Modifier.weight(1f)) {
                Text("Muat dari robot", fontSize = 12.sp)
            }
            OutlinedButton(onClick = { vm.clearRoute() }, modifier = Modifier.weight(1f)) {
                Text("Kosongkan", fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun TurnButton(symbol: String, label: String, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Button(onClick = onClick, modifier = Modifier.size(64.dp)) {
            Text(symbol, fontSize = 24.sp)
        }
        Text(label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun MiniButton(text: String, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.size(width = 40.dp, height = 34.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp),
    ) {
        Text(text, fontSize = 12.sp)
    }
}

private fun symbol(turn: Turn) = when (turn) {
    Turn.STRAIGHT -> "↑"
    Turn.LEFT -> "←"
    Turn.RIGHT -> "→"
    Turn.FINISH -> "↓"
}

private fun label(turn: Turn) = when (turn) {
    Turn.STRAIGHT -> "Lurus"
    Turn.LEFT -> "Kiri"
    Turn.RIGHT -> "Kanan"
    Turn.FINISH -> "Finish"
}

// -------------------------------------------------------------------- jalan

@Composable
private fun RunTab(state: LfViewModel.UiState, vm: LfViewModel) {
    val status = state.status
    val running = status?.state == "RUN" || status?.state == "TURN"

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Button(
            onClick = { vm.startStop() },
            modifier = Modifier.fillMaxWidth().height(72.dp),
            enabled = state.connected,
        ) {
            Text(if (running) "STOP" else "START", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("State", status?.state ?: "-", Modifier.weight(1f))
            Stat("Junction", status?.let { "${it.junction}/${it.total}" } ?: "-", Modifier.weight(1f))
            Stat("Sisi", status?.side?.toString() ?: "-", Modifier.weight(1f))
        }

        Spacer(Modifier.height(16.dp))

        SensorBars(state.frame, height = 110.dp)

        Spacer(Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Stat("Hitam", status?.black?.toString() ?: "-", Modifier.weight(1f))
            Stat("PWM L", status?.pwmL?.toString() ?: "-", Modifier.weight(1f))
            Stat("PWM R", status?.pwmR?.toString() ?: "-", Modifier.weight(1f))
        }

        Spacer(Modifier.height(8.dp))

        if (status?.lost == true) {
            Banner("Garis hilang", RED)
        } else if (status != null && status.calibOk.not()) {
            Banner("Kalibrasi belum valid", AMBER)
        }

        Spacer(Modifier.height(16.dp))

        Text("Log", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Spacer(Modifier.height(4.dp))
        Column {
            state.log.takeLast(12).forEach { line ->
                Text(
                    line,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

// ------------------------------------------------------------------- tuning

@Composable
private fun TuneTab(state: LfViewModel.UiState, vm: LfViewModel) {
    var kp by remember(state.tuning) { mutableStateOf(state.tuning?.kp ?: 100f) }
    var ki by remember(state.tuning) { mutableStateOf(state.tuning?.ki ?: 0f) }
    var kd by remember(state.tuning) { mutableStateOf(state.tuning?.kd ?: 0.15f) }
    var base by remember(state.tuning) { mutableStateOf(state.tuning?.base?.toFloat() ?: 420f) }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        SliderRow("Kp", kp, 0f..400f) { kp = it }
        SliderRow("Ki", ki, 0f..50f) { ki = it }
        SliderRow("Kd", kd, 0f..5f) { kd = it }
        SliderRow("Base PWM", base, 120f..900f) { base = it }

        Spacer(Modifier.height(8.dp))

        Button(
            onClick = { vm.applyTuning(kp, ki, kd); vm.applyBase(base.toInt()) },
            modifier = Modifier.fillMaxWidth(),
            enabled = state.connected,
        ) {
            Text("Kirim ke robot")
        }

        Spacer(Modifier.height(20.dp))

        Text("Catatan", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        Text(
            "Nilai ini tidak disimpan ke NVS. Setelah robot restart, tuning\n" +
                "kembali ke nilai di config.h.",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun SliderRow(
    name: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column(Modifier.padding(bottom = 8.dp)) {
        Row {
            Text(name, modifier = Modifier.weight(1f), fontSize = 14.sp)
            Text(
                if (range.endInclusive > 50f) value.toInt().toString()
                else String.format(java.util.Locale.US, "%.3f", value),
                fontSize = 14.sp,
                fontFamily = FontFamily.Monospace,
            )
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

// -------------------------------------------------------------------- parts

@Composable
private fun SensorBars(frame: Protocol.SensorFrame?, height: androidx.compose.ui.unit.Dp) {
    val values = frame?.values ?: List(8) { 0 }

    Row(
        Modifier
            .fillMaxWidth()
            .height(height),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        values.forEach { value ->
            val fraction = (value.coerceIn(0, 1000) / 1000f).coerceIn(0.02f, 1f)
            val onLine = value >= 600

            Column(
                Modifier.weight(1f).fillMaxHeight(),
                verticalArrangement = Arrangement.Bottom,
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .fillMaxHeight(fraction)
                        .background(
                            if (onLine) AMBER else MaterialTheme.colorScheme.surfaceVariant,
                            RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp),
                        )
                )
                Text(
                    value.toString(),
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(8.dp),
    ) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Text(label, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                value,
                fontSize = 16.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun Banner(text: String, color: Color) {
    Surface(
        Modifier.fillMaxWidth(),
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            text,
            Modifier.padding(10.dp),
            fontSize = 12.sp,
            color = color,
        )
    }
}

@Composable
private fun RowScope.Cell(text: String, weight: Float, header: Boolean, color: Color? = null) {
    Text(
        text,
        modifier = Modifier.weight(weight),
        fontSize = 12.sp,
        fontFamily = FontFamily.Monospace,
        fontWeight = if (header) FontWeight.SemiBold else FontWeight.Normal,
        color = color ?: MaterialTheme.colorScheme.onSurface,
    )
}