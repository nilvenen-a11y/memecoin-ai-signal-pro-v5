package com.memecoin.signalpro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private val Bg = Color(0xFF0B1220)
private val Panel = Color(0xFF151F30)
private val Muted = Color(0xFF91A0B7)
private val Green = Color(0xFF16C784)
private val Red = Color(0xFFEA3943)
private val Blue = Color(0xFF5794FF)

data class Signal(
    val symbol: String, val side: String, val score: Int, val createdAt: String,
    val entry: Double, val stop: Double, val tp1: Double, val tp2: Double,
    val rr: Double, val explanation: String
)

class SignalVm : ViewModel() {
    var baseUrl by mutableStateOf("")
    var token by mutableStateOf("")
    var signals by mutableStateOf<List<Signal>>(emptyList())
    var status by mutableStateOf("Not connected")
    var loading by mutableStateOf(false)
    var error by mutableStateOf("")
    var backtestSummary by mutableStateOf("Backtest report not loaded")
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS).build()

    fun refresh() {
        if (baseUrl.isBlank() || token.isBlank()) {
            status = "Enter API URL and read-only token in Settings"
            return
        }
        viewModelScope.launch {
            loading = true
            error = ""
            try {
                val url = baseUrl.trim().trimEnd('/') + "/signals/latest?limit=100&min_score=85"
                val req = Request.Builder().url(url)
                    .header("Authorization", "Bearer ${token.trim()}").get().build()
                val result = withContext(Dispatchers.IO) {
                    val signalResult = client.newCall(req).execute().use { response ->
                        if (!response.isSuccessful) throw IllegalStateException("HTTP ${response.code}")
                        val arr = JSONArray(response.body?.string() ?: "[]")
                        val parsed = mutableListOf<Signal>()
                        for (i in 0 until arr.length()) {
                            val o = arr.getJSONObject(i)
                            parsed += Signal(
                                o.optString("symbol"), o.optString("side"), o.optInt("score"),
                                o.optString("created_at"), o.optDouble("entry"),
                                o.optDouble("stop_loss"), o.optDouble("take_profit_1"),
                                o.optDouble("take_profit_2"), o.optDouble("risk_reward"),
                                o.optString("explanation")
                            )
                        }
                        parsed
                    }
                    var summary = "Backtest report not loaded"
                    val btReq = Request.Builder()
                        .url(baseUrl.trim().trimEnd('/') + "/backtests/latest")
                        .header("Authorization", "Bearer ${token.trim()}").get().build()
                    client.newCall(btReq).execute().use { response ->
                        if (response.isSuccessful) {
                            val obj = JSONObject(response.body?.string() ?: "{}")
                            if (obj.optBoolean("available")) {
                                val overall = obj.optJSONObject("report")?.optJSONObject("overall")
                                summary = if (overall != null)
                                    "${overall.optInt("trades")} trades · ${overall.optDouble("win_rate_pct")}% wins · ${overall.optDouble("max_drawdown_pct")}% max DD"
                                else "Backtest report available"
                            } else summary = "No historical report yet"
                        }
                    }
                    signalResult to summary
                }
                signals = result.first
                backtestSummary = result.second
                status = "Connected · ${result.first.size} signals · ${java.time.LocalTime.now().withNano(0)}"
            } catch (e: Exception) {
                error = e.message ?: "Connection error"
                status = "Connection failed"
            } finally { loading = false }
        }
    }

    fun startPolling() {
        viewModelScope.launch {
            while (true) {
                refresh()
                delay(30_000)
            }
        }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { SignalApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignalApp(vm: SignalVm = viewModel()) {
    var page by remember { mutableStateOf("signals") }
    var showSettings by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { vm.startPolling() }
    MaterialTheme(colorScheme = darkColorScheme(
        primary = Green, background = Bg, surface = Panel, onBackground = Color.White
    )) {
        Scaffold(containerColor = Bg, topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("MEMECOIN AI", fontWeight = FontWeight.Bold, color = Color.White)
                        Text("SIGNAL PRO · BYBIT", style = MaterialTheme.typography.labelSmall, color = Muted)
                    }
                },
                actions = {
                    IconButton(onClick = { vm.refresh() }) { Icon(Icons.Default.Refresh, "Refresh", tint = Color.White) }
                    IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, "Settings", tint = Color.White) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Bg)
            )
        }) { pad ->
            Column(Modifier.padding(pad).fillMaxSize()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricCard("SIGNALS", vm.signals.size.toString(), Modifier.weight(1f))
                    MetricCard("LONG", vm.signals.count { it.side == "LONG" }.toString(), Modifier.weight(1f), Green)
                    MetricCard("SHORT", vm.signals.count { it.side == "SHORT" }.toString(), Modifier.weight(1f), Red)
                }
                Text(vm.status, color = Muted, style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp))
                if (vm.error.isNotBlank()) {
                    Text(vm.error, color = Red, modifier = Modifier.padding(horizontal = 16.dp))
                }
                Text("BACKTEST · ${vm.backtestSummary}", color = Muted,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp))
                Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Qualified signals", color = Color.White, fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    Text("SCORE ≥ 85", color = Green, style = MaterialTheme.typography.labelSmall)
                }
                if (vm.loading && vm.signals.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Green) }
                } else if (vm.signals.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("No qualifying signals", color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text("Connect the read-only API or wait for strict filters to pass.", color = Muted)
                        }
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(vm.signals) { s -> SignalCard(s) }
                    }
                }
                Text("READ-ONLY MODE · NO ORDER EXECUTION", color = Muted,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.fillMaxWidth().padding(12.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
        if (showSettings) {
            AlertDialog(
                onDismissRequest = { showSettings = false },
                title = { Text("Read-only API connection") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(vm.baseUrl, { vm.baseUrl = it }, label = { Text("HTTPS API URL") },
                            placeholder = { Text("https://signals.example.com") }, singleLine = true)
                        OutlinedTextField(vm.token, { vm.token = it }, label = { Text("Bearer token") }, singleLine = true)
                        Text("Token is kept in memory for this app session and is not written to disk.", color = Muted,
                            style = MaterialTheme.typography.bodySmall)
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showSettings = false; vm.refresh() }) { Text("Connect") }
                },
                dismissButton = { TextButton(onClick = { showSettings = false }) { Text("Cancel") } }
            )
        }
    }
}

@Composable
fun MetricCard(label: String, value: String, modifier: Modifier = Modifier, valueColor: Color = Color.White) {
    Column(modifier.background(Panel, RoundedCornerShape(14.dp)).padding(12.dp)) {
        Text(label, color = Muted, style = MaterialTheme.typography.labelSmall)
        Text(value, color = valueColor, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
fun SignalCard(s: Signal) {
    var expanded by remember { mutableStateOf(false) }
    val sideColor = if (s.side == "LONG") Green else Red
    Column(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp))
        .clickable { expanded = !expanded }.padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(s.symbol, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                Text(s.createdAt.replace("T", " ").take(19), color = Muted, style = MaterialTheme.typography.labelSmall)
            }
            Surface(color = sideColor.copy(alpha = .15f), shape = RoundedCornerShape(8.dp)) {
                Text(s.side, color = sideColor, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
            }
            Spacer(Modifier.width(10.dp))
            Text("${s.score}/100", color = Green, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Level("ENTRY", s.entry)
            Level("STOP", s.stop, Red)
            Level("TP1", s.tp1, Green)
        }
        if (expanded) {
            HorizontalDivider(Modifier.padding(vertical = 10.dp), color = Muted.copy(alpha = .25f))
            Text("TP2: ${s.tp2}", color = Green)
            Text("Risk / Reward: %.2f : 1".format(s.rr), color = Color.White)
            Text(s.explanation, color = Muted, style = MaterialTheme.typography.bodySmall)
        } else {
            Text("Tap for details", color = Muted, style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(top = 8.dp))
        }
    }
}

@Composable
fun Level(label: String, value: Double, color: Color = Color.White) {
    Column {
        Text(label, color = Muted, style = MaterialTheme.typography.labelSmall)
        Text(if (value == 0.0) "—" else "%.8g".format(value), color = color, fontWeight = FontWeight.SemiBold)
    }
}
