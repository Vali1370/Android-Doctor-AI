package com.vali1370.androiddoctorai

import android.app.ActivityManager
import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.bluetooth.BluetoothManager
import android.location.LocationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.PackageInfo
import android.content.pm.PermissionInfo
import android.hardware.Sensor
import android.hardware.SensorManager
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.media.MediaRecorder
import android.media.MediaPlayer
import android.net.Uri
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.media.ToneGenerator
import android.os.BatteryManager
import android.os.Vibrator
import android.os.VibrationEffect
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.PowerManager
import android.os.Process
import android.os.StatFs
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.documentfile.provider.DocumentFile
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import org.json.JSONArray
import org.json.JSONObject

private val Neon = Color(0xFF67E8F9)
private val Panel = Color(0xFF172235)
private val Muted = Color(0xFF9FB2C8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var report by remember { mutableStateOf<DiagnosticReport?>(null) }
            var scanError by remember { mutableStateOf<String?>(null) }
            var scanInProgress by remember { mutableStateOf(false) }
            var manualRefreshPending by remember { mutableStateOf(false) }
            val refreshScope = rememberCoroutineScope()

            fun refreshReport(force: Boolean = false) {
                // Periodic refreshes never overlap. A manual tap during a scan queues
                // exactly one extra scan instead of being silently ignored.
                if (scanInProgress) {
                    if (force) manualRefreshPending = true
                    return
                }
                scanInProgress = true
                refreshScope.launch {
                    try {
                        val result = try {
                            Result.success(
                                withContext(Dispatchers.IO) {
                                    DeviceDiagnostics.collect(this@MainActivity)
                                }
                            )
                        } catch (cancelled: CancellationException) {
                            // Coroutine cancellation is control flow, not a device scan failure.
                            throw cancelled
                        } catch (error: Exception) {
                            Result.failure(error)
                        }
                        result.onSuccess {
                            report = it
                            scanError = null
                        }.onFailure {
                            // Keep the last good report visible instead of resetting the dashboard.
                            scanError = it.message ?: "خواندن اطلاعات دستگاه با خطا روبه‌رو شد."
                        }
                    } finally {
                        scanInProgress = false
                        if (manualRefreshPending) {
                            manualRefreshPending = false
                            refreshReport()
                        }
                    }
                }
            }

            // Keep filesystem and system-service reads off the main UI thread.
            LaunchedEffect(Unit) {
                while (true) {
                    refreshReport()
                    delay(2_000)
                }
            }

            MaterialTheme(colorScheme = darkColorScheme(
                primary = Neon,
                secondary = Color(0xFF8BCEFA),
                background = Color(0xFF0B1220),
                surface = Panel
            )) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF0B1220)) {
                    val currentReport = report
                    if (currentReport != null) {
                        Column(Modifier.fillMaxSize()) {
                            if (scanError != null) {
                                Text(
                                    "آخرین اسکن ناموفق بود؛ اطلاعات قبلی نمایش داده می‌شود. برای تلاش دوباره «اسکن فوری» را بزن. ${scanError}",
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                    color = Color(0xFFFFC078),
                                    fontSize = 12.sp
                                )
                            }
                            Dashboard(currentReport, onRefresh = { refreshReport(force = true) }, isScanning = scanInProgress)
                        }
                    } else {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(24.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                if (scanError == null) "در حال اسکن اطلاعات دستگاه…" else "اسکن انجام نشد",
                                color = Neon,
                                fontSize = 18.sp
                            )
                            Text(
                                scanError ?: "خواندن اطلاعات از APIهای مجاز Android انجام می‌شود.",
                                color = Muted,
                                fontSize = 12.sp
                            )
                            Button(onClick = { refreshReport(force = true) }) { Text("تلاش دوباره") }
                        }
                    }
                }
            }
        }
    }
}

data class DiagnosticItem(val title: String, val value: String, val detail: String = "")
data class DiagnosticReport(
    val batteryPercent: Int,
    val charging: Boolean,
    val ramUsedPercent: Float,
    val storageUsedPercent: Float,
    val cpuUsagePercent: Float?,
    val device: List<DiagnosticItem>,
    val battery: List<DiagnosticItem>,
    val storage: List<DiagnosticItem>,
    val memory: List<DiagnosticItem>,
    val cpu: List<DiagnosticItem>,
    val sensors: List<DiagnosticItem>,
    val notes: List<String>,
    val updatedAt: Long
)

object DeviceDiagnostics {
    fun collect(context: Context): DiagnosticReport {
        val device = listOf(
            DiagnosticItem("مدل دستگاه", "${Build.MANUFACTURER} ${Build.MODEL}"),
            DiagnosticItem("نسخه اندروید", "Android ${Build.VERSION.RELEASE}"),
            DiagnosticItem("سطح API", Build.VERSION.SDK_INT.toString()),
            DiagnosticItem("شناسه ساخت", Build.DISPLAY.ifBlank { "در دسترس نیست" })
        )

        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val percent = if (level >= 0 && scale > 0) ((level * 100) / scale).coerceIn(0, 100) else -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val chargingStatus = when (status) {
            BatteryManager.BATTERY_STATUS_CHARGING, BatteryManager.BATTERY_STATUS_FULL -> "در حال شارژ / کامل"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "در حال تخلیه"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "شارژ نمی‌شود"
            else -> "نامشخص"
        }
        val health = when (batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "خوب"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "بیش از حد گرم"
            BatteryManager.BATTERY_HEALTH_DEAD -> "فرسوده"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "ولتاژ بیش از حد"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "خطای گزارش‌شده"
            else -> "نامشخص"
        }
        val temperature = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)
            ?.takeIf { it >= 0 }?.let { String.format(Locale.US, "%.1f °C", it / 10.0) } ?: "نامشخص"
        val battery = listOf(
            DiagnosticItem("شارژ باتری", if (percent in 0..100) "$percent٪" else "نامشخص"),
            DiagnosticItem("وضعیت شارژ", chargingStatus),
            DiagnosticItem("سلامت گزارش‌شده", health, "گزارش سیستم‌عامل است؛ تست ظرفیت واقعی باتری نیست."),
            DiagnosticItem("دمای باتری", temperature)
        )

        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.totalBytes.coerceAtLeast(1L)
        val free = stat.availableBytes.coerceAtLeast(0L)
        val usedStoragePercent = (((total - free).coerceAtLeast(0L).toDouble() / total) * 100.0)
            .toFloat().coerceIn(0f, 100f)
        val storage = listOf(
            DiagnosticItem("حافظه داخلی کل", formatBytes(total)),
            DiagnosticItem("فضای آزاد", formatBytes(free)),
            DiagnosticItem("فضای استفاده‌شده", formatBytes((total - free).coerceAtLeast(0)))
        )

        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(memoryInfo)
        val totalRam = memoryInfo.totalMem.coerceAtLeast(1L)
        val usedRam = (totalRam - memoryInfo.availMem).coerceAtLeast(0L)
        val usedRamPercent = (usedRam.toDouble() / totalRam * 100.0).toFloat().coerceIn(0f, 100f)
        val memory = listOf(
            DiagnosticItem("RAM کل (تقریبی)", formatBytes(totalRam)),
            DiagnosticItem("RAM مصرف‌شده سیستم", formatBytes(usedRam)),
            DiagnosticItem("RAM در دسترس", formatBytes(memoryInfo.availMem)),
            DiagnosticItem("وضعیت کمبود RAM", if (memoryInfo.lowMemory) "هشدار سیستم فعال است" else "عادی")
        )

        val cpuUsagePercent = readCpuUsagePercent()
        val cpu = mutableListOf(
            DiagnosticItem("مصرف تقریبی CPU", cpuUsagePercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: "در حال نمونه‌برداری", "برآورد از شمارنده‌های /proc/stat؛ ممکن است در بعضی دستگاه‌ها در دسترس نباشد."),
            DiagnosticItem("تعداد هسته‌های قابل مشاهده", Runtime.getRuntime().availableProcessors().toString()),
            DiagnosticItem("معماری پردازنده", Build.SUPPORTED_ABIS.joinToString(", ")),
            DiagnosticItem("نسخه سخت‌افزار", Build.HARDWARE.ifBlank { "نامشخص" })
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            val thermal = when (powerManager.currentThermalStatus) {
                PowerManager.THERMAL_STATUS_NONE -> "عادی"
                PowerManager.THERMAL_STATUS_LIGHT -> "گرمای کم"
                PowerManager.THERMAL_STATUS_MODERATE -> "گرمای متوسط"
                PowerManager.THERMAL_STATUS_SEVERE -> "گرمای زیاد"
                PowerManager.THERMAL_STATUS_CRITICAL -> "بحرانی"
                PowerManager.THERMAL_STATUS_EMERGENCY -> "اضطراری"
                PowerManager.THERMAL_STATUS_SHUTDOWN -> "خاموشی حرارتی"
                else -> "نامشخص"
            }
            cpu.add(DiagnosticItem("وضعیت حرارتی سیستم", thermal))
        }

        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensors = sensorManager.getSensorList(Sensor.TYPE_ALL).map { sensor ->
            DiagnosticItem(sensor.name, sensor.vendor, "نسخه ${sensor.version} · توان ${sensor.power} mA")
        }

        return DiagnosticReport(
            batteryPercent = percent,
            charging = charging,
            ramUsedPercent = usedRamPercent,
            storageUsedPercent = usedStoragePercent,
            cpuUsagePercent = cpuUsagePercent,
            device = device,
            battery = battery,
            storage = storage,
            memory = memory,
            cpu = cpu,
            sensors = sensors,
            notes = listOf(
                "مقادیر باتری، RAM، فضای ذخیره‌سازی و وضعیت حرارتی هر دو ثانیه تازه‌سازی می‌شوند.",
                "مصرف CPU در صورت اجازه سیستم از اختلاف شمارنده‌های /proc/stat تخمین زده می‌شود؛ مقدار آن معیار رسمی سازنده نیست.",
                "Android دسترسی به همه جزئیات سخت‌افزار، فرکانس و مصرف دقیق CPU یا ظرفیت واقعی باتری را برای همه برنامه‌ها نمی‌دهد.",
                "خوانش زنده شتاب‌سنج، ژیروسکوپ، نور و مجاورت در صورت وجود سخت‌افزار فعال است؛ مقدارها خام هستند و تفسیر پزشکی یا تشخیص قطعی نیستند.",
                "هیچ فایل یا تنظیم سیستمی تغییر داده نمی‌شود."
            ),
            updatedAt = System.currentTimeMillis()
        )
    }

    private var previousCpuTotal: Long? = null
    private var previousCpuIdle: Long? = null

    @Synchronized
    private fun readCpuUsagePercent(): Float? {
        return try {
            val line = File("/proc/stat").useLines { lines -> lines.firstOrNull() } ?: return null
            val values = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
            // Linux guest and guest_nice are already included in user/nice;
            // summing them again would understate the calculated CPU usage.
            if (values.size < 8) return null
            val total = values.take(8).sum()
            val idle = values[3] + values[4]
            val oldTotal = previousCpuTotal
            val oldIdle = previousCpuIdle
            previousCpuTotal = total
            previousCpuIdle = idle
            if (oldTotal == null || oldIdle == null) return null
            val totalDelta = total - oldTotal
            val idleDelta = idle - oldIdle
            if (totalDelta <= 0L) null else {
                (((totalDelta - idleDelta).toDouble() / totalDelta) * 100.0)
                    .toFloat().coerceIn(0f, 100f)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes <= 0) return "نامشخص"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var index = 0
        while (value >= 1024 && index < units.lastIndex) {
            value /= 1024
            index++
        }
        return String.format(Locale.US, "%.1f %s", value, units[index])
    }
}

@Composable
fun Dashboard(report: DiagnosticReport, onRefresh: () -> Unit, isScanning: Boolean) {
    val context = LocalContext.current
    val batteryHistory = remember { mutableStateListOf<Float>() }
    val ramHistory = remember { mutableStateListOf<Float>() }
    val storageHistory = remember { mutableStateListOf<Float>() }
    val cpuHistory = remember { mutableStateListOf<Float>() }

    LaunchedEffect(report.updatedAt) {
        if (report.batteryPercent in 0..100) batteryHistory.add(report.batteryPercent.toFloat())
        ramHistory.add(report.ramUsedPercent)
        storageHistory.add(report.storageUsedPercent)
        report.cpuUsagePercent?.let { cpuHistory.add(it) }
        while (cpuHistory.size > 30) cpuHistory.removeAt(0)
        while (batteryHistory.size > 30) batteryHistory.removeAt(0)
        while (ramHistory.size > 30) ramHistory.removeAt(0)
        while (storageHistory.size > 30) storageHistory.removeAt(0)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Android Doctor AI", color = Neon, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("نمای زنده سلامت قطعات گوشی", color = Color.LightGray, fontSize = 14.sp)
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(8.dp).background(Color(0xFF4ADE80), RoundedCornerShape(50)))
                Text("  پایش زنده · به‌روزرسانی هر ۲ ثانیه", color = Color(0xFF86EFAC), fontSize = 12.sp)
            }
            Text("آخرین به‌روزرسانی: ${String.format(Locale.US, "%tT", report.updatedAt)}",
                color = Muted, fontSize = 11.sp)
            Button(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) {
                Text(if (isScanning) "در حال اسکن… · برای اسکن دوباره بزن" else "اسکن فوری")
            }
            Button(
                onClick = {
                    val summary = buildString {
                        appendLine("گزارش Android Doctor AI")
                        appendLine("دستگاه: ${report.device.firstOrNull()?.value ?: "نامشخص"}")
                        appendLine("باتری: ${if (report.batteryPercent in 0..100) "${report.batteryPercent}%" else "نامشخص"}")
                        appendLine("وضعیت شارژ: ${report.battery.getOrNull(1)?.value ?: "نامشخص"}")
                        appendLine("RAM مصرف‌شده: ${report.ramUsedPercent.toInt()}%")
                        appendLine("حافظه داخلی مصرف‌شده: ${report.storageUsedPercent.toInt()}%")
                        appendLine("مصرف تقریبی CPU: ${report.cpuUsagePercent?.let { String.format(Locale.US, "%.1f%%", it) } ?: "نامشخص"}")
                        appendLine("زمان گزارش: ${String.format(Locale.US, "%tF %tT", report.updatedAt, report.updatedAt)}")
                        appendLine()
                        appendLine("این گزارش از APIهای عمومی اندروید تهیه شده و جایگزین تست تخصصی سخت‌افزار نیست.")
                    }
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "گزارش سلامت گوشی")
                        putExtra(Intent.EXTRA_TEXT, summary)
                    }
                    context.startActivity(Intent.createChooser(sendIntent, "اشتراک گزارش"))
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("اشتراک گزارش عیب‌یابی")
            }
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF123047))) {
                Column(Modifier.padding(14.dp)) {
                    Text("سطح دسترسی فعلی: عادی", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("بدون روت · بررسی فقط‌خواندنی", color = Color(0xFFB9D7E8), fontSize = 13.sp)
                }
            }
        }

        item { Header("نمای گرافیکی زنده قطعات") }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BatteryGraphic(report.batteryPercent, report.charging)
                        Spacer(Modifier.size(16.dp))
                        Column {
                            Text("باتری", color = Muted, fontSize = 13.sp)
                            Text(if (report.batteryPercent in 0..100) "${report.batteryPercent}٪" else "نامشخص", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                            Text(report.battery.getOrNull(1)?.value ?: "نامشخص", color = if (report.charging) Color(0xFF86EFAC) else Muted, fontSize = 12.sp)
                        }
                    }
                    LiveMeter("مصرف RAM", report.ramUsedPercent, "${report.ramUsedPercent.toInt()}٪")
                    LiveMeter("حافظه داخلی استفاده‌شده", report.storageUsedPercent, "${report.storageUsedPercent.toInt()}٪")
                    HistoryGraph("روند باتری", batteryHistory, Color(0xFF4ADE80))
                    HistoryGraph("روند RAM", ramHistory, Color(0xFF38BDF8))
                    HistoryGraph("روند حافظه", storageHistory, Color(0xFFFBBF24))
                    if (report.cpuUsagePercent != null) {
                        LiveMeter("مصرف تقریبی CPU", report.cpuUsagePercent, String.format(Locale.US, "%.1f٪", report.cpuUsagePercent))
                    } else {
                        Text("مصرف CPU: در انتظار نمونه‌برداری یا دسترسی سیستم", color = Muted, fontSize = 11.sp)
                    }
                    HistoryGraph("روند مصرف تقریبی CPU", cpuHistory, Color(0xFFC084FC))
                }
            }
        }

        item { Header("مرکز تشخیص هوشمند") }
        items(buildDiagnosticFindings(report)) { finding -> FindingCard(finding) }
        item {
            Text(
                "این تحلیل بر اساس شاخص‌های قابل‌خواندن از Android انجام می‌شود و جایگزین تست تخصصی یا تشخیص قطعی خرابی نیست.",
                color = Muted,
                fontSize = 11.sp
            )
        }

        item { Header("مشخصات دستگاه") }
        items(report.device) { InfoCard(it) }
        item { Header("جزئیات باتری") }
        items(report.battery) { InfoCard(it) }
        item { Header("جزئیات حافظه داخلی") }
        items(report.storage) { InfoCard(it) }
        item { Header("جزئیات RAM") }
        items(report.memory) { InfoCard(it) }
        item { Header("پردازنده و دما") }
        items(report.cpu) { InfoCard(it) }
        item { Header("وضعیت اتصال شبکه") }
        item { NetworkQuickTest() }
        item { Header("موقعیت‌یاب و بلوتوث") }
        item { LocationAndBluetoothQuickTest() }
        item { Header("تست‌های سریع سخت‌افزار") }
        item { Header("ابزارهای تعمیر و نگهداری") }
        item { Header("بررسی پوشه‌های خالی") }
        item { EmptyFolderScanner() }
        item { Header("ممیزی برنامه‌های نصب‌شده") }
        item { InstalledAppsAuditPanel() }
        item { Header("آمار استفاده از برنامه‌ها") }
        item { AppUsageAuditPanel() }
        item { Header("ممیزی مجوزهای حساس") }
        item { SensitivePermissionsAuditPanel() }
        item { Header("تحلیل توضیح‌پذیر برنامه‌ها") }
        item { AppReviewInsightsPanel() }
        item { RepairUtilitiesPanel() }
        item { HardwareQuickTests() }
        item { CameraQuickTest() }
        item { CameraInventoryTest() }
        item { FlashlightQuickTest() }
        item { MicrophoneQuickTest() }
        item { Header("خوانش زنده سنسورها") }
        item { SensorLivePanel() }
        item { ProximityQuickTest() }
        item { MotionSensorQuickTest() }
        item { Header("فهرست حسگرهای شناسایی‌شده (${report.sensors.size})") }
        items(report.sensors) { InfoCard(it) }
        item {
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF332B1D))) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("محدودیت‌ها و ایمنی", color = Color(0xFFFFD58A), fontWeight = FontWeight.Bold)
                    report.notes.forEach { Text("• $it", color = Color(0xFFFFE8C2), fontSize = 13.sp) }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}


private data class DiagnosticFinding(
    val title: String, val status: String, val explanation: String,
    val recommendation: String, val severity: Int
)

private fun buildDiagnosticFindings(report: DiagnosticReport): List<DiagnosticFinding> {
    val findings = mutableListOf<DiagnosticFinding>()
    if (report.batteryPercent in 0..15) findings += DiagnosticFinding(
        "شارژ باتری پایین است", "هشدار",
        "سطح شارژ فعلی ${report.batteryPercent}٪ است.",
        "در صورت امکان گوشی را به شارژر استاندارد وصل کن.", 1
    )
    val temperatureText = report.battery.firstOrNull { it.title == "دمای باتری" }?.value.orEmpty()
    val batteryTemp = Regex("""([0-9]+(?:\.[0-9]+)?)""").find(temperatureText)?.groupValues?.getOrNull(1)?.toFloatOrNull()
    if (batteryTemp != null && batteryTemp >= 55f) findings += DiagnosticFinding(
        "دمای باتری بسیار بالا است", "بحرانی",
        "دمای گزارش‌شده باتری ${temperatureText} است.",
        "شارژ و اجرای بازی یا برنامه سنگین را متوقف کن و اجازه بده گوشی در محیط خنک شود.", 2
    ) else if (batteryTemp != null && batteryTemp >= 45f) findings += DiagnosticFinding(
        "دمای باتری بالاست", "هشدار",
        "دمای گزارش‌شده باتری ${temperatureText} است.",
        "برای مدتی از بازی و پردازش سنگین خودداری کن و دما را دوباره بررسی کن.", 1
    )
    if (report.storageUsedPercent >= 95f) findings += DiagnosticFinding(
        "فضای ذخیره‌سازی تقریباً پر است", "بحرانی",
        "حدود ${report.storageUsedPercent.toInt()}٪ از فضای داخلی استفاده شده است.",
        "از اطلاعات مهم نسخه پشتیبان بگیر و فقط فایل‌های شخصی غیرضروری را پاک کن؛ فایل‌های سیستمی را دست‌کاری نکن.", 2
    ) else if (report.storageUsedPercent >= 85f) findings += DiagnosticFinding(
        "فضای ذخیره‌سازی کم است", "هشدار",
        "حدود ${report.storageUsedPercent.toInt()}٪ از فضای داخلی استفاده شده است.",
        "فضای آزاد را با انتقال عکس‌ها و ویدئوهای شخصی به محل امن بیشتر کن.", 1
    )
    if (report.ramUsedPercent >= 92f) findings += DiagnosticFinding(
        "فشار زیاد روی RAM", "هشدار",
        "مصرف گزارش‌شده RAM حدود ${report.ramUsedPercent.toInt()}٪ است.",
        "برنامه‌های پرمصرفی را که استفاده نمی‌کنی ببند و اگر کندی ادامه داشت گوشی را راه‌اندازی مجدد کن.", 1
    )
    report.cpuUsagePercent?.let { cpu ->
        if (cpu >= 95f) findings += DiagnosticFinding(
            "بار پردازنده بسیار زیاد است", "هشدار",
            "مصرف تقریبی CPU حدود ${cpu.toInt()}٪ برآورد شده است.",
            "برنامه‌های سنگین یا پردازش‌های پس‌زمینه را بررسی کن و چند دقیقه به گوشی فرصت بده.", 1
        )
    }
    val thermalStatus = report.cpu.firstOrNull { it.title == "وضعیت حرارتی سیستم" }?.value
    if (thermalStatus in listOf("گرمای زیاد", "بحرانی", "اضطراری", "خاموشی حرارتی")) findings += DiagnosticFinding(
        "هشدار حرارتی سیستم", "بحرانی",
        "Android وضعیت حرارتی «$thermalStatus» را گزارش کرده است.",
        "فعالیت سنگین را متوقف کن و گوشی را در محیط خنک قرار بده. اگر هشدار تکرار می‌شود، دستگاه باید بررسی تخصصی شود.", 2
    ) else if (thermalStatus == "گرمای متوسط") findings += DiagnosticFinding(
        "افزایش دمای سیستم", "توجه",
        "Android وضعیت حرارتی متوسط را گزارش کرده است.",
        "بار پردازشی را کاهش بده و وضعیت دما را زیر نظر بگیر.", 1
    )
    if (findings.isEmpty()) findings += DiagnosticFinding(
        "مورد غیرعادی مهمی شناسایی نشد", "وضعیت عادی",
        "شاخص‌های قابل‌دسترسی در محدوده هشدارهای این نسخه قرار ندارند.",
        "پایش را ادامه بده؛ این نتیجه به معنی سالم بودن قطعی تمام قطعات نیست.", 0
    )
    return findings
}

@Composable
private fun FindingCard(finding: DiagnosticFinding) {
    val accent = when (finding.severity) {
        2 -> Color(0xFFF87171)
        1 -> Color(0xFFFBBF24)
        else -> Color(0xFF4ADE80)
    }
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(finding.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(finding.status, color = accent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
            Text(finding.explanation, color = Muted, fontSize = 13.sp)
            Text("پیشنهاد: ${finding.recommendation}", color = Color(0xFFB9D7E8), fontSize = 12.sp)
        }
    }
}

@Composable
private fun HistoryGraph(title: String, values: List<Float>, lineColor: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("$title · ۳۰ نمونه اخیر", color = Muted, fontSize = 11.sp)
        Canvas(Modifier.fillMaxWidth().height(38.dp)) {
            if (values.size < 2) return@Canvas
            val minValue = 0f
            val maxValue = 100f
            val points = values.mapIndexed { index, value ->
                Offset(
                    x = size.width * index / (values.size - 1).toFloat(),
                    y = size.height - ((value.coerceIn(minValue, maxValue) - minValue) /
                        (maxValue - minValue)) * size.height
                )
            }
            for (index in 0 until points.lastIndex) {
                drawLine(lineColor, points[index], points[index + 1], strokeWidth = 3f, cap = StrokeCap.Round)
            }
        }
    }
}

@Composable
private fun BatteryGraphic(percent: Int, charging: Boolean) {
    val safePercent = percent.coerceIn(0, 100)
    val fill = when {
        safePercent <= 15 -> Color(0xFFF87171)
        safePercent <= 35 -> Color(0xFFFBBF24)
        else -> Color(0xFF4ADE80)
    }
    Canvas(Modifier.size(width = 142.dp, height = 66.dp)) {
        val bodyWidth = size.width * 0.88f
        val bodyHeight = size.height * 0.72f
        val top = (size.height - bodyHeight) / 2f
        drawRoundRect(Color(0xFF8293A8), Offset(0f, top), Size(bodyWidth, bodyHeight),
            cornerRadius = CornerRadius(12f), style = Stroke(width = 4f))
        if (percent in 0..100) {
            val innerWidth = (bodyWidth - 12f).coerceAtLeast(0f) * (safePercent / 100f)
            if (innerWidth > 0f) {
                drawRoundRect(fill, Offset(6f, top + 6f), Size(innerWidth, bodyHeight - 12f),
                    cornerRadius = CornerRadius(7f))
            }
        }
        drawRoundRect(Color(0xFF8293A8), Offset(bodyWidth + 3f, size.height * 0.36f),
            Size(size.width - bodyWidth - 3f, size.height * 0.28f), cornerRadius = CornerRadius(4f))
        if (charging) {
            drawLine(Color.White, Offset(bodyWidth * 0.48f, top + 9f),
                Offset(bodyWidth * 0.42f, top + bodyHeight * 0.52f), strokeWidth = 4f, cap = StrokeCap.Round)
            drawLine(Color.White, Offset(bodyWidth * 0.42f, top + bodyHeight * 0.52f),
                Offset(bodyWidth * 0.55f, top + bodyHeight - 8f), strokeWidth = 4f, cap = StrokeCap.Round)
        }
    }
}

@Composable
private fun LiveMeter(title: String, percent: Float, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(title, color = Muted, fontSize = 13.sp)
            Text(value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        Canvas(Modifier.fillMaxWidth().height(13.dp)) {
            val radius = CornerRadius(size.height / 2f)
            drawRoundRect(Color(0xFF334155), size = size, cornerRadius = radius)
            val fraction = (percent / 100f).coerceIn(0f, 1f)
            val color = when {
                fraction >= 0.85f -> Color(0xFFF87171)
                fraction >= 0.65f -> Color(0xFFFBBF24)
                else -> Color(0xFF38BDF8)
            }
            drawRoundRect(color, size = Size(size.width * fraction, size.height), cornerRadius = radius)
        }
    }
}


@Composable
private fun SensorLivePanel() {
    val context = LocalContext.current
    val sensorManager = remember(context) {
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    }
    val readings = remember { mutableStateMapOf<Int, String>() }
    val sensorTypes = listOf(
        Sensor.TYPE_ACCELEROMETER to "شتاب‌سنج (m/s²)",
        Sensor.TYPE_GYROSCOPE to "ژیروسکوپ (rad/s)",
        Sensor.TYPE_LIGHT to "نور محیط (lux)",
        Sensor.TYPE_PROXIMITY to "مجاورت (cm)"
    )
    DisposableEffect(sensorManager) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val values = event.values.take(3).joinToString(" · ") {
                    String.format(Locale.US, "%.2f", it)
                }
                readings[event.sensor.type] = values
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        val registered = sensorTypes.mapNotNull { (type, _) ->
            sensorManager.getDefaultSensor(type)?.also { sensor ->
                sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
            }
        }
        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        sensorTypes.forEach { (type, title) ->
            val sensorExists = sensorManager.getDefaultSensor(type) != null
            InfoCard(
                DiagnosticItem(
                    title,
                    when {
                        !sensorExists -> "این حسگر در دستگاه شناسایی نشد"
                        readings[type] != null -> readings[type]!!
                        else -> "در انتظار داده حسگر…"
                    },
                    "داده خام حسگر؛ ممکن است با توجه به سخت‌افزار و سازنده متفاوت باشد."
                )
            )
        }
    }
}

@Composable
private fun ProximityQuickTest() {
    val context = LocalContext.current
    val sensorManager = remember(context) {
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    }
    val proximity = remember(sensorManager) {
        sensorManager.getDefaultSensor(Sensor.TYPE_PROXIMITY)
    }
    var testing by remember { mutableStateOf(false) }
    var status by remember {
        mutableStateOf(
            if (proximity == null) "حسگر مجاورت در این دستگاه شناسایی نشد."
            else "برای شروع، تست را فعال کن و دستت را جلوی حسگر بالای گوشی ببر."
        )
    }

    DisposableEffect(sensorManager, proximity, testing) {
        if (testing && proximity != null) {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val distance = event.values.firstOrNull() ?: return
                    val near = distance < proximity.maximumRange
                    status = if (near) {
                        "نزدیک تشخیص داده شد · مقدار خام: ${String.format(Locale.US, "%.2f", distance)} cm"
                    } else {
                        "مانعی نزدیک حسگر نیست · مقدار خام: ${String.format(Locale.US, "%.2f", distance)} cm"
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sensorManager.registerListener(listener, proximity, SensorManager.SENSOR_DELAY_NORMAL)
            onDispose { sensorManager.unregisterListener(listener) }
        } else {
            onDispose { }
        }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("تست واکنش حسگر مجاورت", color = Color.White, fontWeight = FontWeight.Bold)
            Button(
                onClick = {
                    if (proximity == null) {
                        status = "حسگر مجاورت در این دستگاه شناسایی نشد."
                    } else {
                        testing = !testing
                        status = if (!testing) {
                            "تست متوقف شد."
                        } else {
                            "در حال گوش‌دادن؛ دستت را چند سانتی‌متر جلوی حسگر بالای گوشی بگیر."
                        }
                    }
                },
                enabled = proximity != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (testing) "توقف تست مجاورت" else "شروع تست مجاورت")
            }
            Text(status, color = Muted, fontSize = 12.sp)
            Text(
                "این تست فقط تغییر خروجی حسگر را هنگام نزدیک و دور کردن دست نمایش می‌دهد؛ محل حسگر و رفتار آن ممکن است بین مدل‌ها متفاوت باشد.",
                color = Muted,
                fontSize = 11.sp
            )
        }
    }
}


@Composable
private fun MotionSensorQuickTest() {
    val context = LocalContext.current
    val sensorManager = remember(context) {
        context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    }
    val accelerometer = remember(sensorManager) {
        sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }
    val gyroscope = remember(sensorManager) {
        sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    }
    var testing by remember { mutableStateOf(false) }
    var acceleration by remember { mutableStateOf("هنوز داده‌ای دریافت نشده") }
    var rotation by remember { mutableStateOf("هنوز داده‌ای دریافت نشده") }
    var accelerationMagnitude by remember { mutableStateOf("—") }

    DisposableEffect(sensorManager, accelerometer, gyroscope, testing) {
        if (testing) {
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent) {
                    val x = event.values.getOrNull(0) ?: return
                    val y = event.values.getOrNull(1) ?: return
                    val z = event.values.getOrNull(2) ?: return
                    val formatted = String.format(
                        Locale.US, "X: %.2f · Y: %.2f · Z: %.2f", x, y, z
                    )
                    if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                        acceleration = formatted
                        val magnitude = kotlin.math.sqrt(x * x + y * y + z * z)
                        accelerationMagnitude = String.format(Locale.US, "%.2f m/s²", magnitude)
                    } else if (event.sensor.type == Sensor.TYPE_GYROSCOPE) {
                        rotation = formatted
                    }
                }
                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            accelerometer?.let {
                sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI)
            }
            gyroscope?.let {
                sensorManager.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI)
            }
            onDispose { sensorManager.unregisterListener(listener) }
        } else {
            onDispose { }
        }
    }

    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("تست حرکتی شتاب‌سنج و ژیروسکوپ", color = Color.White, fontWeight = FontWeight.Bold)
            Text(
                "شتاب‌سنج: ${if (accelerometer != null) "شناسایی شد" else "در دسترس نیست"} · ژیروسکوپ: ${if (gyroscope != null) "شناسایی شد" else "در دسترس نیست"}",
                color = Muted, fontSize = 12.sp
            )
            Button(
                onClick = {
                    testing = !testing
                    if (testing) {
                        acceleration = "در انتظار داده…"
                        rotation = "در انتظار داده…"
                    }
                },
                enabled = accelerometer != null || gyroscope != null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (testing) "توقف تست حرکتی" else "شروع تست حرکتی")
            }
            Text("شتاب‌سنج (m/s²)", color = Neon, fontWeight = FontWeight.SemiBold)
            Text(acceleration, color = Color.White, fontSize = 13.sp)
            Text("اندازه شتاب", color = Muted, fontSize = 12.sp)
            Text(accelerationMagnitude, color = Color.White, fontSize = 13.sp)
            Text("ژیروسکوپ (rad/s)", color = Neon, fontWeight = FontWeight.SemiBold)
            Text(rotation, color = Color.White, fontSize = 13.sp)
            Text(
                "گوشی را آرام در جهت‌های مختلف حرکت بده و تغییر محورهای X/Y/Z را ببین. این بررسی فقط واکنش حسگر را می‌سنجد و کالیبراسیون دقیق یا سلامت قطعی سخت‌افزار را تأیید نمی‌کند.",
                color = Muted, fontSize = 11.sp
            )
        }
    }
}


@Composable
private fun HardwareQuickTests() {
    val context = LocalContext.current
    val vibrator = remember(context) {
        context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
    }
    val toneGenerator = remember {
        ToneGenerator(AudioManager.STREAM_MUSIC, 75)
    }
    DisposableEffect(toneGenerator) {
        onDispose { toneGenerator.release() }
    }
    val testColors = listOf(
        Color.Black, Color.White, Color.Red, Color.Green, Color.Blue,
        Color(0xFFFF00FF), Color(0xFFFFFF00), Color(0xFF00FFFF)
    )
    var colorIndex by remember { mutableStateOf(0) }
    var showFullScreenTest by remember { mutableStateOf(false) }
    var vibrationMessage by remember { mutableStateOf("برای اجرای تست، دکمه را بزن.") }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("تست رنگ صفحه‌نمایش", color = Color.White, fontWeight = FontWeight.Bold)
            Button(
                onClick = { showFullScreenTest = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("شروع تست تمام‌صفحه نمایشگر")
            }
            Box(
                modifier = Modifier.fillMaxWidth().height(112.dp)
                    .background(testColors[colorIndex], RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "رنگ ${colorIndex + 1} از ${testColors.size}",
                    color = if (colorIndex == 1 || colorIndex == 6) Color.Black else Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
            Button(
                onClick = { colorIndex = (colorIndex + 1) % testColors.size },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("رنگ بعدی")
            }
            Text(
                "رنگ‌ها را برای بررسی چشمی لکه، تغییر رنگ یا ناحیه تاریک مرور کن. تشخیص خودکار پیکسل معیوب انجام نمی‌شود.",
                color = Muted,
                fontSize = 12.sp
            )
            Spacer(Modifier.height(4.dp))
            Text("تست لرزش", color = Color.White, fontWeight = FontWeight.Bold)
            Button(
                onClick = {
                    if (vibrator.hasVibrator()) {
                        vibrator.vibrate(
                            VibrationEffect.createOneShot(250, VibrationEffect.DEFAULT_AMPLITUDE)
                        )
                        vibrationMessage = "فرمان لرزش ۲۵۰ میلی‌ثانیه‌ای ارسال شد؛ عملکرد واقعی را بررسی کن."
                    } else {
                        vibrationMessage = "این دستگاه موتور لرزش قابل‌دسترسی گزارش نکرد."
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("اجرای تست لرزش کوتاه")
            }
            Text(vibrationMessage, color = Muted, fontSize = 12.sp)
            Text(
                "این تست فقط فرمان کوتاه لرزش می‌فرستد و نتیجه فیزیکی را به‌صورت خودکار اندازه‌گیری نمی‌کند.",
                color = Muted,
                fontSize = 11.sp
            )
            Spacer(Modifier.height(4.dp))
            Text("تست خروجی صدا", color = Color.White, fontWeight = FontWeight.Bold)
            Button(
                onClick = { toneGenerator.startTone(ToneGenerator.TONE_PROP_BEEP, 500) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("پخش صدای آزمایشی")
            }
            Text(
                "اگر صدا شنیده نشد، بلندی صدا، حالت بی‌صدا و خروجی بلوتوث را بررسی کن.",
                color = Muted,
                fontSize = 11.sp
            )
        }
    }
    if (showFullScreenTest) {
        Dialog(
            onDismissRequest = { showFullScreenTest = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier.fillMaxSize().background(testColors[colorIndex]).padding(24.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    "تست تمام‌صفحه نمایشگر · رنگ ${colorIndex + 1} از ${testColors.size}",
                    color = if (colorIndex == 1 || colorIndex == 6) Color.Black else Color.White,
                    fontWeight = FontWeight.Bold
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = { colorIndex = (colorIndex + 1) % testColors.size },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("رنگ بعدی") }
                    Button(
                        onClick = { showFullScreenTest = false },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("پایان تست") }
                }
            }
        }
    }
}

@Composable
private fun CameraQuickTest() {
    val context = LocalContext.current
    val packageManager = context.packageManager
    val hasRearCamera = remember(context) {
        packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA)
    }
    val hasFrontCamera = remember(context) {
        packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT)
    }
    val hasCameraFlash = remember(context) {
        packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_FLASH)
    }
    var status by remember { mutableStateOf("با زدن دکمه، برنامه دوربین پیش‌فرض گوشی باز می‌شود؛ یک عکس آزمایشی بگیر.") }
    var busy by remember { mutableStateOf(false) }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        busy = false
        status = if (bitmap != null && bitmap.width > 0 && bitmap.height > 0) {
            "تصویر آزمایشی دریافت شد (${bitmap.width} × ${bitmap.height})؛ مسیر دوربین و بازگشت تصویر کار کرد."
        } else {
            "تصویری دریافت نشد؛ ممکن است عملیات لغو شده باشد یا برنامه دوربین پاسخ نداده باشد."
        }
    }
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("تست دوربین", color = Color.White, fontWeight = FontWeight.Bold)
            Text(
                "قابلیت‌های اعلام‌شده دستگاه: دوربین اصلی ${if (hasRearCamera) "شناسایی‌شده" else "گزارش نشده"} · دوربین جلو ${if (hasFrontCamera) "شناسایی‌شده" else "گزارش نشده"} · فلش ${if (hasCameraFlash) "گزارش‌شده" else "گزارش نشده"}",
                color = Muted,
                fontSize = 12.sp
            )
            Button(onClick = {
                try {
                    busy = true
                    status = "در انتظار برنامه دوربین…"
                    cameraLauncher.launch(null)
                } catch (_: Exception) {
                    busy = false
                    status = "برنامه دوربین قابل اجرا نیست یا در دستگاه در دسترس نیست."
                }
            }, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                Text(if (busy) "در انتظار دوربین…" else "باز کردن دوربین و گرفتن عکس آزمایشی")
            }
            Text(status, color = Muted, fontSize = 12.sp)
            Text("اطلاعات بالا فقط قابلیت‌های اعلام‌شده به Android را نشان می‌دهد و سلامت فیزیکی را ثابت نمی‌کند. این تست از برنامه دوربین نصب‌شده روی گوشی کمک می‌گیرد و به مجوز CAMERA در این برنامه نیاز ندارد. دریافت تصویر، مسیر پایه دوربین را بررسی می‌کند؛ کیفیت لنز، فوکوس و عملکرد جداگانه همه دوربین‌ها را تأیید نمی‌کند.", color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun CameraInventoryTest() {
    val context = LocalContext.current
    val cameraManager = remember(context) {
        context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    }
    val cameraDetails = remember(cameraManager) {
        runCatching {
            cameraManager.cameraIdList.map { id ->
                val characteristics = cameraManager.getCameraCharacteristics(id)
                val facing = when (characteristics.get(CameraCharacteristics.LENS_FACING)) {
                    CameraCharacteristics.LENS_FACING_BACK -> "پشتی"
                    CameraCharacteristics.LENS_FACING_FRONT -> "جلو"
                    CameraCharacteristics.LENS_FACING_EXTERNAL -> "خارجی"
                    else -> "نامشخص"
                }
                val flash = characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val level = when (characteristics.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)) {
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "Legacy"
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "Limited"
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "Full"
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "Level 3"
                    CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "External"
                    else -> "نامشخص"
                }
                "شناسه $id · $facing · فلش: ${if (flash) "دارد" else "گزارش نشده"} · سطح: $level"
            }
        }.getOrElse { emptyList() }
    }
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("فهرست دوربین‌های شناسایی‌شده", color = Color.White, fontWeight = FontWeight.Bold)
            if (cameraDetails.isEmpty()) {
                Text("اطلاعات دوربین در دسترس نیست یا Android اجازه خواندن مشخصات را نداد.", color = Muted, fontSize = 12.sp)
            } else {
                Text("تعداد شناسه‌های دوربین: ${cameraDetails.size}", color = Neon, fontSize = 12.sp)
                cameraDetails.forEach { detail ->
                    Text("• $detail", color = Muted, fontSize = 12.sp)
                }
            }
            Text(
                "این فهرست مشخصات اعلام‌شده Camera2 را نشان می‌دهد؛ تعداد شناسه‌ها الزاماً برابر تعداد لنزهای فیزیکی نیست و سلامت، فوکوس یا کیفیت تصویر را تأیید نمی‌کند.",
                color = Muted, fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun FlashlightQuickTest() {
    val context = LocalContext.current
    val cameraManager = remember(context) {
        context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    }
    var selectedCameraId by remember { mutableStateOf<String?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var status by remember {
        mutableStateOf("برای آزمایش فلش، دکمه را بزن. مجوز دوربین فقط هنگام درخواست روشن‌کردن فلش پرسیده می‌شود.")
    }

    fun turnTorchOn() {
        try {
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                cameraManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
            if (cameraId == null) {
                status = "هیچ فلش قابل‌کنترلی روی دوربین‌های دستگاه گزارش نشد."
                return
            }
            cameraManager.setTorchMode(cameraId, true)
            selectedCameraId = cameraId
            torchOn = true
            status = "فلش روشن شد؛ با زدن دکمه دوباره خاموشش کن. هنگام خروج از این بخش نیز خاموش می‌شود."
        } catch (_: SecurityException) {
            status = "مجوز دوربین لازم است؛ بدون مجوز فلش روشن نشد."
        } catch (_: Exception) {
            status = "فلش روشن نشد؛ ممکن است دوربین در حال استفاده باشد یا دستگاه اجازه ندهد."
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            turnTorchOn()
        } else {
            status = "مجوز دوربین داده نشد؛ فلش روشن نشد."
        }
    }

    DisposableEffect(torchOn, selectedCameraId) {
        onDispose {
            if (torchOn && selectedCameraId != null) {
                try {
                    cameraManager.setTorchMode(selectedCameraId!!, false)
                } catch (_: Exception) {
                    // The camera may have become unavailable; never block screen disposal.
                }
            }
        }
    }

    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("تست چراغ‌قوه و فلش دوربین", color = Color.White, fontWeight = FontWeight.Bold)
            Button(
                onClick = {
                    if (torchOn && selectedCameraId != null) {
                        try {
                            cameraManager.setTorchMode(selectedCameraId!!, false)
                            torchOn = false
                            status = "فلش خاموش شد."
                        } catch (_: Exception) {
                            status = "خاموش‌کردن فلش با خطا روبه‌رو شد؛ از بخش تنظیمات سریع گوشی آن را خاموش کن."
                        }
                    } else if (context.checkSelfPermission(android.Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                        turnTorchOn()
                    } else {
                        permissionLauncher.launch(android.Manifest.permission.CAMERA)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (torchOn) "خاموش‌کردن فلش" else "درخواست مجوز و روشن‌کردن فلش")
            }
            Text(status, color = Muted, fontSize = 12.sp)
            Text(
                "این تست فقط فلش قابل‌کنترل دوربین را روشن و خاموش می‌کند. مجوز CAMERA هنگام نیاز درخواست می‌شود؛ برنامه تصویر یا ویدئو ضبط نمی‌کند. اگر خاموش‌کردن خودکار ممکن نشد، از تنظیمات سریع گوشی چراغ‌قوه را خاموش کن.",
                color = Muted,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun MicrophoneQuickTest() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf("برای ضبط نمونه کوتاه، دکمه را بزن. فقط پس از اجازه میکروفون فعال می‌شود.") }
    var busy by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            status = "مجوز میکروفون داده نشد؛ هیچ صدایی ضبط نشد."
        } else {
            scope.launch {
                busy = true
                status = "در حال ضبط نمونه کوتاه…"
                val file = File(context.cacheDir, "microphone-self-test.m4a")
                var playbackStarted = false
                var player: MediaPlayer? = null
                try {
                    withContext(Dispatchers.IO) {
                        val recorder = MediaRecorder()
                        try {
                            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
                            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                            recorder.setOutputFile(file.absolutePath)
                            recorder.prepare()
                            recorder.start()
                            delay(2500)
                            recorder.stop()
                        } finally {
                            recorder.release()
                        }
                    }
                    player = MediaPlayer.create(context, Uri.fromFile(file))
                    if (player != null) {
                        player?.setOnCompletionListener {
                            it.release()
                            file.delete()
                            status = "پخش نمونه تمام شد؛ کیفیت صدا را بررسی کن."
                            busy = false
                        }
                        player?.setOnErrorListener { mediaPlayer, _, _ ->
                            mediaPlayer.release()
                            file.delete()
                            status = "نمونه ضبط شد، اما پخش آن با خطا روبه‌رو شد."
                            busy = false
                            true
                        }
                        player?.start()
                        playbackStarted = true
                        status = "نمونه ضبط شد؛ در حال پخش…"
                    } else {
                        status = "ضبط انجام شد، اما پخش نمونه ممکن نشد."
                    }
                } catch (cancelled: CancellationException) {
                    player?.release()
                    throw cancelled
                } catch (_: Exception) {
                    player?.release()
                    status = "تست کامل نشد؛ مجوز، میکروفون و وضعیت دستگاه را بررسی کن."
                } finally {
                    if (!playbackStarted) {
                        file.delete()
                        busy = false
                    }
                }
            }
        }
    }
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("تست میکروفون", color = Color.White, fontWeight = FontWeight.Bold)
            Button(
                onClick = { permissionLauncher.launch(android.Manifest.permission.RECORD_AUDIO) },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (busy) "لطفاً صبر کن…" else "ضبط و پخش نمونه ۲٫۵ ثانیه‌ای")
            }
            Text(status, color = Muted, fontSize = 12.sp)
            Text(
                "با زدن دکمه، اندروید مجوز میکروفون را درخواست می‌کند. نمونه فقط موقتاً در حافظه کش برنامه نگهداری و پس از تست حذف می‌شود؛ چیزی ارسال یا ذخیره دائمی نمی‌شود.",
                color = Muted,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun LocationAndBluetoothQuickTest() {
    val context = LocalContext.current
    val locationManager = remember(context) {
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    }
    val bluetoothManager = remember(context) {
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    }
    var gpsStatus by remember { mutableStateOf("برای بررسی وضعیت GPS دکمهٔ بررسی را بزن.") }
    var bluetoothStatus by remember { mutableStateOf("برای بررسی بلوتوث دکمهٔ بررسی را بزن.") }

    fun checkGps() {
        gpsStatus = try {
            val enabled = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
            if (enabled) {
                "ارائه‌دهندهٔ GPS در تنظیمات روشن است؛ دریافت موقعیت یا کیفیت سیگنال آزمایش نشده."
            } else {
                "GPS در تنظیمات خاموش است."
            }
        } catch (_: Exception) {
            "وضعیت GPS از Android قابل خواندن نیست."
        }
    }

    fun checkBluetooth() {
        bluetoothStatus = try {
            val adapter = bluetoothManager?.adapter
            when {
                adapter == null -> "این دستگاه آداپتور بلوتوث قابل‌دسترسی گزارش نکرد."
                adapter.isEnabled -> "بلوتوث روشن است؛ اسکن دستگاه‌های اطراف انجام نشده."
                else -> "بلوتوث خاموش است."
            }
        } catch (_: SecurityException) {
            "برای خواندن وضعیت بلوتوث، مجوز Nearby devices لازم است."
        } catch (_: Exception) {
            "وضعیت بلوتوث قابل خواندن نیست."
        }
    }

    val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) checkBluetooth()
        else bluetoothStatus = "مجوز Nearby devices داده نشد؛ وضعیت بلوتوث خوانده نشد."
    }

    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("تست وضعیت GPS", color = Color.White, fontWeight = FontWeight.Bold)
            Button(onClick = ::checkGps, modifier = Modifier.fillMaxWidth()) {
                Text("بررسی روشن یا خاموش بودن GPS")
            }
            Text(gpsStatus, color = Neon, fontSize = 12.sp)
            Text(
                "این بررسی فقط وضعیت تنظیم GPS را می‌خواند؛ موقعیت مکانی، مختصات، تاریخچهٔ مکان یا قدرت سیگنال دریافت نمی‌شود و مجوز مکان لازم ندارد.",
                color = Muted, fontSize = 11.sp
            )
            Spacer(Modifier.height(4.dp))
            Text("تست وضعیت بلوتوث", color = Color.White, fontWeight = FontWeight.Bold)
            Button(
                onClick = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
                    ) {
                        bluetoothPermissionLauncher.launch(android.Manifest.permission.BLUETOOTH_CONNECT)
                    } else {
                        checkBluetooth()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("بررسی وضعیت بلوتوث") }
            Text(bluetoothStatus, color = Neon, fontSize = 12.sp)
            Text(
                "فقط روشن یا خاموش بودن آداپتور بررسی می‌شود؛ برنامه دستگاه‌های اطراف را جست‌وجو نمی‌کند، جفت‌سازی انجام نمی‌دهد و داده‌ای ارسال نمی‌کند. در Android 12 و بالاتر، مجوز Nearby devices فقط با زدن دکمه درخواست می‌شود.",
                color = Muted, fontSize = 11.sp
            )
        }
    }
}

private fun describeNetwork(capabilities: NetworkCapabilities?): String {
    if (capabilities == null) return "اطلاعات شبکهٔ فعال در دسترس نیست."
    val transports = buildList {
        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) add("Wi‑Fi")
        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) add("اینترنت موبایل")
        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) add("اترنت")
        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) add("VPN")
        if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH)) add("بلوتوث")
    }
    val connection = if (transports.isEmpty()) "نوع اتصال نامشخص" else transports.joinToString("، ")
    val internet = when {
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL) ->
            "شبکه نیازمند ورود یا تأیید در صفحهٔ ورود است."
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ->
            "دسترسی اینترنت توسط Android تأیید شده است."
        capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) ->
            "شبکه قابلیت اینترنت را اعلام می‌کند، اما دسترسی واقعی تأیید نشده است."
        else -> "دسترسی اینترنت گزارش نشده است."
    }
    return "$connection · $internet"
}

@Composable
private fun NetworkQuickTest() {
    val context = LocalContext.current
    val connectivityManager = remember(context) {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    }
    fun currentStatus(): String {
        val activeNetwork = connectivityManager.activeNetwork
            ?: return "هیچ شبکهٔ فعالی برای این برنامه گزارش نشده است."
        return describeNetwork(connectivityManager.getNetworkCapabilities(activeNetwork))
    }
    var status by remember(connectivityManager) { mutableStateOf(currentStatus()) }

    DisposableEffect(connectivityManager) {
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                status = describeNetwork(connectivityManager.getNetworkCapabilities(network))
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                status = describeNetwork(networkCapabilities)
            }

            override fun onLost(network: Network) {
                status = currentStatus()
            }
        }
        try {
            connectivityManager.registerDefaultNetworkCallback(
                callback,
                Handler(Looper.getMainLooper())
            )
            status = currentStatus()
        } catch (_: Exception) {
            status = "پایش زندهٔ شبکه در این دستگاه در دسترس نیست."
        }
        onDispose {
            try {
                connectivityManager.unregisterNetworkCallback(callback)
            } catch (_: Exception) {
                // Callback may not have been registered or may already be removed.
            }
        }
    }

    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("اتصال شبکه و اینترنت", color = Color.White, fontWeight = FontWeight.Bold)
            Text(status, color = Neon, fontSize = 13.sp)
            Text(
                "وضعیت اتصال با تغییر شبکه به‌روزرسانی می‌شود. این بررسی سرعت اینترنت، حجم بسته، کیفیت آنتن یا دسترسی تک‌تک برنامه‌ها را اندازه‌گیری نمی‌کند. در اتصال VPN ممکن است نوع شبکهٔ زیرین از Android قابل مشاهده نباشد.",
                color = Muted,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun Header(title: String) {
    Text(title, color = Neon, fontSize = 18.sp, fontWeight = FontWeight.Bold)
}

@Composable
fun InfoCard(item: DiagnosticItem) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Panel)
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(item.title, color = Muted, fontSize = 13.sp)
            Text(item.value, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            if (item.detail.isNotBlank()) Text(item.detail, color = Color(0xFF8FA3BA), fontSize = 11.sp)
        }
    }
}



private data class AppReviewInsight(
    val app: InstalledAppEntry,
    val grantedSensitiveCount: Int,
    val deniedSensitiveCount: Int,
    val foregroundMillis: Long?,
    val attentionScore: Int,
    val reasons: List<String>
)

private data class AppReviewSnapshot(
    val insights: List<AppReviewInsight>,
    val usageAccessAvailable: Boolean
)

private fun buildAppReviewInsights(
    apps: List<InstalledAppEntry>,
    permissions: List<SensitivePermissionEntry>,
    usageByPackage: Map<String, Long>?
): List<AppReviewInsight> {
    val permissionsByPackage = permissions.groupBy { it.packageName }
    return apps.map { app ->
        val appPermissions = permissionsByPackage[app.packageName].orEmpty()
        val grantedCount = appPermissions.count { it.granted }
        val deniedCount = appPermissions.count { !it.granted }
        val reasons = buildList {
            if (grantedCount > 0) add("$grantedCount مجوز حساس اعطا شده؛ بررسی کن با کارکرد واقعی برنامه متناسب باشد.")
            if (app.versionName == "نامشخص") add("نسخه برنامه از اطلاعات قابل‌دسترسی Android خوانده نشد.")
            if (isEmpty()) add("در داده‌های قابل‌مشاهده نکته مشخصی برای پیگیری پیدا نشد.")
        }
        // Review-priority indicator only; never a malware or security verdict.
        val score = (grantedCount * 12 + if (app.versionName == "نامشخص") 8 else 0).coerceIn(0, 100)
        AppReviewInsight(
            app = app,
            grantedSensitiveCount = grantedCount,
            deniedSensitiveCount = deniedCount,
            foregroundMillis = usageByPackage?.get(app.packageName),
            attentionScore = score,
            reasons = reasons
        )
    }.sortedWith(
        compareByDescending<AppReviewInsight> { it.attentionScore }
            .thenBy { it.app.label.lowercase(Locale.getDefault()) }
    )
}

@Composable
private fun AppReviewInsightsPanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var insights by remember { mutableStateOf<List<AppReviewInsight>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var hasScanned by remember { mutableStateOf(false) }
    var usageAccessAvailable by remember { mutableStateOf(false) }
    var message by remember {
        mutableStateOf("با انتخاب دکمه، اطلاعات برنامه‌های قابل‌مشاهده، مجوزهای حساس و در صورت فعال بودن Usage Access زمان استفاده ۷ روز اخیر کنار هم تحلیل می‌شوند.")
    }

    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("اولویت‌بندی بررسی برنامه‌ها", color = Color.White, fontWeight = FontWeight.Bold)
            Text(
                "شاخص توجه از ۰ تا ۱۰۰ فقط برای مرتب‌سازی موارد قابل بررسی است؛ امتیاز امنیتی یا تشخیص بدافزار نیست. هر مجوز حساس باید با کاربرد برنامه سنجیده شود.",
                color = Muted, fontSize = 12.sp
            )
            Button(
                onClick = {
                    if (isLoading) return@Button
                    isLoading = true
                    message = "در حال ترکیب اطلاعات محلی برنامه‌ها…"
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching {
                                val apps = loadLaunchableApps(context)
                                val permissions = loadSensitivePermissionAudit(context)
                                val usageAllowed = runCatching { hasUsageStatsAccess(context) }.getOrDefault(false)
                                val usageMap = if (usageAllowed) {
                                    runCatching {
                                        loadRecentAppUsage(context).associate { it.packageName to it.foregroundTimeMillis }
                                    }.getOrNull()
                                } else null
                                AppReviewSnapshot(
                                    insights = buildAppReviewInsights(apps, permissions, usageMap),
                                    usageAccessAvailable = usageAllowed && usageMap != null
                                )
                            }
                        }
                        result.onSuccess { snapshot ->
                            insights = snapshot.insights
                            usageAccessAvailable = snapshot.usageAccessAvailable
                            hasScanned = true
                            message = if (snapshot.insights.isEmpty()) {
                                "برنامه قابل‌نمایشی برای تحلیل پیدا نشد."
                            } else {
                                "تحلیل ${snapshot.insights.size} برنامه قابل‌مشاهده تکمیل شد. داده‌ها فقط روی دستگاه پردازش شدند."
                            }
                        }.onFailure {
                            message = "تحلیل کامل نشد: ${it.message ?: "خطای نامشخص"}"
                        }
                        isLoading = false
                    }
                },
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isLoading) "در حال تحلیل…" else if (hasScanned) "به‌روزرسانی تحلیل" else "تحلیل برنامه‌ها")
            }
            Text(message, color = Muted, fontSize = 12.sp)
            if (hasScanned) {
                Text(
                    if (usageAccessAvailable) "Usage Access فعال است؛ زمان پیش‌زمینه ۷ روز اخیر در صورت وجود داده نمایش داده می‌شود."
                    else "Usage Access در دسترس نیست؛ زمان استفاده «نامشخص» است و در امتیازدهی نقشی ندارد.",
                    color = if (usageAccessAvailable) Color(0xFF86EFAC) else Color(0xFFFBBF24),
                    fontSize = 11.sp
                )
                insights.take(30).forEach { insight ->
                    val scoreColor = when {
                        insight.attentionScore >= 60 -> Color(0xFFFBBF24)
                        insight.attentionScore >= 30 -> Color(0xFF93C5FD)
                        else -> Color(0xFF86EFAC)
                    }
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF202F43))) {
                        Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text(insight.app.label, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(
                                "شاخص توجه: ${insight.attentionScore}/100 · ${when {
                                    insight.attentionScore >= 60 -> "نیازمند بازبینی بیشتر"
                                    insight.attentionScore >= 30 -> "بررسی معمول"
                                    else -> "نکته برجسته‌ای ثبت نشد"
                                }}",
                                color = scoreColor, fontSize = 12.sp, fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "مجوز حساس اعطاشده: ${insight.grantedSensitiveCount} · درخواست‌شده ولی اعطانشده: ${insight.deniedSensitiveCount}",
                                color = Muted, fontSize = 11.sp
                            )
                            Text(
                                "استفاده ۷ روز اخیر: ${insight.foregroundMillis?.let { formatUsageDuration(it) } ?: "نامشخص"}",
                                color = Muted, fontSize = 11.sp
                            )
                            Text(
                                "نسخه: ${insight.app.versionName} · ${if (insight.app.isSystemApp) "سیستمی" else "کاربر"}",
                                color = Muted, fontSize = 10.sp
                            )
                            insight.reasons.forEach { reason ->
                                Text("• $reason", color = Color(0xFFB9D7E8), fontSize = 11.sp)
                            }
                            Button(
                                onClick = {
                                    val intent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:${insight.app.packageName}")
                                    )
                                    runCatching { context.startActivity(intent) }
                                        .onFailure { message = "باز کردن اطلاعات این برنامه ممکن نشد." }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("بررسی تنظیمات برنامه") }
                        }
                    }
                }
                if (insights.size > 30) {
                    Text("برای خوانایی، ۳۰ مورد اول از مجموع ${insights.size} برنامه نمایش داده شده‌اند.", color = Muted, fontSize = 11.sp)
                }
            }
            Text(
                "روش امتیازدهی: هر مجوز حساس اعطاشده ۱۲ امتیاز توجه و نسخه نامشخص ۸ امتیاز اضافه می‌کند؛ امتیاز در ۱۰۰ محدود می‌شود. زمان استفاده فقط زمینه اطلاعاتی است و امتیاز را تغییر نمی‌دهد. مجوزهای اعطانشده امتیاز ندارند. نبود داده به‌معنی صفر نیست. فقط برنامه‌های قابل‌مشاهده در لانچر پوشش داده می‌شوند؛ هیچ برنامه یا مجوزی تغییر نمی‌کند.",
                color = Color(0xFFFBBF24), fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun RepairUtilitiesPanel() {
    val context = LocalContext.current
    var showCacheConfirm by remember { mutableStateOf(false) }
    var cacheMessage by remember { mutableStateOf("پاک‌سازی فقط فایل‌های موقت همین برنامه را حذف می‌کند؛ کش برنامه‌های دیگر در اختیار این اپ نیست.") }
    var rootMessage by remember { mutableStateOf("وضعیت Root هنوز بررسی نشده است.") }

    fun launchSettings(action: String, fallback: String? = null) {
        val primary = Intent(action)
        val resolved = runCatching { primary.resolveActivity(context.packageManager) != null }.getOrDefault(false)
        val target = if (resolved) primary else fallback?.let { Intent(it) }
        if (target != null) {
            runCatching { context.startActivity(target) }
                .onFailure { cacheMessage = "باز کردن تنظیمات ممکن نشد: ${it.message ?: "خطای نامشخص"}" }
        } else {
            cacheMessage = "این صفحه تنظیمات در نسخه اندروید یا رابط سازنده گوشی موجود نیست."
        }
    }

    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text("مدیریت برنامه‌ها", color = Color.White, fontWeight = FontWeight.Bold)
            Text(
                "فهرست کامل برنامه‌ها و گزینه‌های توقف، پاک‌کردن داده یا حذف نصب را از صفحه رسمی تنظیمات اندروید مدیریت کن. حذف نصب فقط پس از تأیید خودت انجام می‌شود.",
                color = Muted, fontSize = 12.sp
            )
            Button(
                onClick = { launchSettings(Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS, Settings.ACTION_APPLICATION_SETTINGS) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("باز کردن مدیریت برنامه‌ها") }

            Text("باتری و عملکرد", color = Color.White, fontWeight = FontWeight.Bold)
            Text(
                "اندروید خودش زمان‌بندی پردازش‌ها و حافظه را مدیریت می‌کند. این برنامه پردازش‌های دیگران را به‌زور نمی‌بندد و ادعای خنک‌کردن فیزیکی CPU ندارد.",
                color = Muted, fontSize = 12.sp
            )
            Button(
                onClick = { launchSettings(Settings.ACTION_BATTERY_SAVER_SETTINGS, Settings.ACTION_SETTINGS) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("تنظیمات ذخیره باتری") }
            Button(
                onClick = { launchSettings(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, Settings.ACTION_SETTINGS) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("تنظیمات بهینه‌سازی باتری برنامه‌ها") }

            Text("پاک‌سازی فایل‌های موقت", color = Color.White, fontWeight = FontWeight.Bold)
            Text(cacheMessage, color = Muted, fontSize = 12.sp)
            Button(onClick = { showCacheConfirm = true }, modifier = Modifier.fillMaxWidth()) {
                Text("پاک‌سازی کش همین برنامه")
            }

            Text("بررسی دسترسی Root", color = Color.White, fontWeight = FontWeight.Bold)
            Text(rootMessage, color = Muted, fontSize = 12.sp)
            Button(
                onClick = {
                    val indicators = listOf(
                        File("/system/bin/su"),
                        File("/system/xbin/su"),
                        File("/sbin/su"),
                        File("/system/app/Superuser.apk")
                    ).filter { it.exists() }
                    val testKeys = Build.TAGS?.contains("test-keys", ignoreCase = true) == true
                    rootMessage = when {
                        indicators.isNotEmpty() -> "نشانه احتمالی Root پیدا شد: ${indicators.joinToString { it.path }}. این نتیجه قطعی نیست و دسترسی superuser را تأیید نمی‌کند."
                        testKeys -> "Build با test-keys علامت‌گذاری شده است؛ این به‌تنهایی اثبات Root نیست."
                        else -> "نشانه متداول Root پیدا نشد. به‌دلیل محدودیت‌های اندروید، نبودن این نشانه‌ها Root نبودن دستگاه را قطعی ثابت نمی‌کند."
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("بررسی وضعیت Root") }

            Text("RAM Booster و CPU Cooler", color = Color.White, fontWeight = FontWeight.Bold)
            Text(
                "تقویت‌کننده‌های RAM و خنک‌کننده‌های نرم‌افزاری معمولاً نمی‌توانند RAM برنامه‌های دیگر را آزاد یا دمای فیزیکی پردازنده را مستقیماً کم کنند. برای فشار حافظه از مدیریت برنامه‌ها و برای گرما از کاهش بار پردازشی و تنظیمات باتری استفاده کن.",
                color = Muted, fontSize = 12.sp
            )
            Button(
                onClick = { launchSettings(Settings.ACTION_APPLICATION_SETTINGS, Settings.ACTION_SETTINGS) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("بررسی برنامه‌های نصب‌شده") }
            Button(
                onClick = { launchSettings(Settings.ACTION_SETTINGS) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("تنظیمات فضای ذخیره‌سازی") }
        }
    }

    if (showCacheConfirm) {
        Dialog(
            onDismissRequest = { showCacheConfirm = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(24.dp),
                colors = CardDefaults.cardColors(containerColor = Panel)
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("پاک‌سازی کش برنامه", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(
                        "فقط فایل‌های موقت اختصاصی Android Doctor AI پاک می‌شوند. اطلاعات کاربری، فایل‌های شخصی و کش برنامه‌های دیگر دست‌نخورده می‌مانند.",
                        color = Muted, fontSize = 13.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { showCacheConfirm = false }) { Text("انصراف") }
                        Button(onClick = {
                            val before = directorySize(context.cacheDir) +
                                (context.externalCacheDir?.let { directorySize(it) } ?: 0L)
                            val internalCleared = context.cacheDir.listFiles()?.count { it.deleteRecursively() } ?: 0
                            val externalCleared = context.externalCacheDir?.listFiles()?.count { it.deleteRecursively() } ?: 0
                            cacheMessage = "پاک‌سازی انجام شد؛ ${String.format(Locale.US, "%.1f MB", before / (1024.0 * 1024.0))} فایل موقت بررسی شد. پوشه‌های حذف‌شده: ${internalCleared + externalCleared}. این مقدار فقط کش خود برنامه است."
                            showCacheConfirm = false
                        }) { Text("پاک‌سازی کن") }
                    }
                }
            }
        }
    }
}

private fun directorySize(directory: File): Long {
    if (!directory.exists()) return 0L
    return if (directory.isFile) directory.length()
    else directory.listFiles()?.sumOf { directorySize(it) } ?: 0L
}


private data class EmptyFolderScanResult(
    val scannedDirectories: Int,
    val emptyFolders: List<String>,
    val truncated: Boolean,
    val inaccessible: Int
)

@Composable
private fun EmptyFolderScanner() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTree by remember { mutableStateOf<DocumentFile?>(null) }
    var selectedName by remember { mutableStateOf<String?>(null) }
    var scanning by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<EmptyFolderScanResult?>(null) }
    var message by remember {
        mutableStateOf("یک پوشه را خودت انتخاب کن تا فقط پوشه‌های خالی داخل همان محدوده بررسی شوند. هیچ فایلی حذف نمی‌شود.")
    }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            selectedTree = DocumentFile.fromTreeUri(context, uri)
            selectedName = selectedTree?.name ?: "پوشه انتخاب‌شده"
            result = null
            message = "محدوده انتخاب شد: $selectedName"
        }
    }

    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("اسکن پوشه‌های خالی", color = Color.White, fontWeight = FontWeight.Bold)
            Text(
                "برای حفظ حریم خصوصی، برنامه فقط به پوشه‌ای دسترسی می‌گیرد که از انتخاب‌گر رسمی اندروید انتخاب می‌کنی. اسکن فقط‌خواندنی است و حذف خودکار انجام نمی‌دهد.",
                color = Muted, fontSize = 12.sp
            )
            Button(
                onClick = { picker.launch(null) },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (selectedName == null) "انتخاب پوشه برای بررسی" else "تغییر پوشه انتخاب‌شده") }
            selectedName?.let {
                Text("محدوده: $it", color = Color(0xFFB9D7E8), fontSize = 12.sp)
            }
            Button(
                onClick = {
                    val root = selectedTree
                    if (root == null || scanning) return@Button
                    scanning = true
                    result = null
                    message = "در حال بررسی پوشه‌ها…"
                    scope.launch {
                        val scan = withContext(Dispatchers.IO) { scanEmptyDirectories(root) }
                        result = scan
                        scanning = false
                        message = "بررسی تمام شد."
                    }
                },
                enabled = selectedTree != null && !scanning,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (scanning) "در حال بررسی…" else "شروع اسکن پوشه‌ها") }
            Text(message, color = Muted, fontSize = 12.sp)
            result?.let { scan ->
                Text(
                    "پوشه‌های بررسی‌شده: ${scan.scannedDirectories} · پوشه‌های خالی: ${scan.emptyFolders.size}",
                    color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp
                )
                if (scan.inaccessible > 0) {
                    Text("تعداد ${scan.inaccessible} پوشه قابل خواندن نبودند.", color = Color(0xFFFBBF24), fontSize = 12.sp)
                }
                if (scan.truncated) {
                    Text("برای جلوگیری از اسکن طولانی، بررسی پس از رسیدن به سقف ۵۰۰۰ پوشه متوقف شد.", color = Color(0xFFFBBF24), fontSize = 12.sp)
                }
                if (scan.emptyFolders.isEmpty()) {
                    Text("پوشه خالی قابل‌دسترسی پیدا نشد.", color = Color(0xFF86EFAC), fontSize = 12.sp)
                } else {
                    Text("نمونه مسیرهای خالی:", color = Color(0xFFB9D7E8), fontSize = 12.sp)
                    scan.emptyFolders.forEach { path ->
                        Text("• $path", color = Muted, fontSize = 11.sp)
                    }
                    Text(
                        "این نسخه فقط گزارش می‌دهد. حذف پوشه‌ها باید جداگانه و با بررسی محتوای آن‌ها انجام شود.",
                        color = Color(0xFFFBBF24), fontSize = 11.sp
                    )
                }
            }
        }
    }
}

private fun scanEmptyDirectories(root: DocumentFile): EmptyFolderScanResult {
    val queue = ArrayDeque<Pair<DocumentFile, String>>()
    val empty = mutableListOf<String>()
    queue.add(root to (root.name ?: "پوشه اصلی"))
    var scanned = 0
    var inaccessible = 0
    var truncated = false
    val maxDirectories = 5000

    while (queue.isNotEmpty()) {
        if (scanned >= maxDirectories) {
            truncated = true
            break
        }
        val (directory, path) = queue.removeFirst()
        if (!directory.isDirectory) continue
        scanned++
        val children = try {
            directory.listFiles()
        } catch (_: SecurityException) {
            inaccessible++
            continue
        } catch (_: Exception) {
            inaccessible++
            continue
        }
        if (children.isEmpty()) {
            if (empty.size < 100) empty += path
            continue
        }
        for (child in children) {
            if (child.isDirectory) {
                val childName = child.name ?: "(بدون نام)"
                queue.add(child to "$path/$childName")
            }
        }
    }
    return EmptyFolderScanResult(scanned, empty, truncated, inaccessible)
}


private data class InstalledAppEntry(
    val label: String,
    val packageName: String,
    val versionName: String,
    val isSystemApp: Boolean
)

private fun loadLaunchableApps(context: Context): List<InstalledAppEntry> {
    val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    return context.packageManager.queryIntentActivities(launcherIntent, 0)
        .asSequence()
        .mapNotNull { resolveInfo ->
            val activityInfo = resolveInfo.activityInfo ?: return@mapNotNull null
            val packageName = activityInfo.packageName
            if (packageName == context.packageName) return@mapNotNull null
            runCatching {
                val appInfo = activityInfo.applicationInfo
                val label = resolveInfo.loadLabel(context.packageManager).toString().ifBlank { packageName }
                val version = context.packageManager.getPackageInfo(packageName, 0).versionName
                    ?.takeIf { it.isNotBlank() } ?: "نامشخص"
                InstalledAppEntry(
                    label = label,
                    packageName = packageName,
                    versionName = version,
                    isSystemApp = (appInfo.flags and android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0
                )
            }.getOrNull()
        }
        .distinctBy { it.packageName }
        .sortedBy { it.label.lowercase(Locale.getDefault()) }
        .toList()
}

@Composable
private fun InstalledAppsAuditPanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<InstalledAppEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var hasScanned by remember { mutableStateOf(false) }
    var message by remember {
        mutableStateOf("برای تهیه فهرست، دکمه بررسی برنامه‌ها را بزن. فقط برنامه‌های دارای فعالیت قابل اجرا از فهرست لانچر نمایش داده می‌شوند.")
    }

    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text("ممیزی برنامه‌های نصب‌شده", color = Color.White, fontWeight = FontWeight.Bold)
            Text(
                "نام، شناسه بسته و نسخه برنامه‌های قابل اجرا بررسی می‌شود. هیچ برنامه‌ای حذف، متوقف یا تغییر داده نمی‌شود؛ برای مدیریت هر مورد، صفحه رسمی اطلاعات برنامه باز می‌شود.",
                color = Muted, fontSize = 12.sp
            )
            Button(
                onClick = {
                    if (isLoading) return@Button
                    isLoading = true
                    message = "در حال تهیه فهرست برنامه‌ها…"
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching { loadLaunchableApps(context) }
                        }
                        result.onSuccess {
                            apps = it
                            hasScanned = true
                            message = if (it.isEmpty()) {
                                "برنامه قابل اجرایی در محدوده قابل مشاهده پیدا نشد."
                            } else {
                                "بررسی تمام شد؛ ${it.size} برنامه قابل اجرا شناسایی شد."
                            }
                        }.onFailure {
                            message = "خواندن فهرست برنامه‌ها ممکن نشد: ${it.message ?: "خطای نامشخص"}"
                        }
                        isLoading = false
                    }
                },
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (isLoading) "در حال بررسی…" else if (hasScanned) "به‌روزرسانی فهرست" else "بررسی برنامه‌های نصب‌شده")
            }
            Text(message, color = Muted, fontSize = 12.sp)
            if (hasScanned && apps.isNotEmpty()) {
                val systemCount = apps.count { it.isSystemApp }
                Text(
                    "برنامه‌های سیستمی: $systemCount · برنامه‌های دیگر: ${apps.size - systemCount}",
                    color = Color(0xFFB9D7E8), fontSize = 12.sp
                )
                apps.take(60).forEach { app ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF202F43))) {
                        Column(
                            Modifier.fillMaxWidth().padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(app.label, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(app.packageName, color = Muted, fontSize = 10.sp)
                            Text(
                                "نسخه: ${app.versionName} · ${if (app.isSystemApp) "سیستمی" else "کاربر"}",
                                color = Color(0xFFB9D7E8), fontSize = 11.sp
                            )
                            Button(
                                onClick = {
                                    val detailsIntent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:${app.packageName}")
                                    )
                                    runCatching { context.startActivity(detailsIntent) }
                                        .onFailure { message = "باز کردن اطلاعات این برنامه ممکن نشد." }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("باز کردن اطلاعات برنامه") }
                        }
                    }
                }
                if (apps.size > 60) {
                    Text(
                        "برای سبک ماندن صفحه، ۶۰ مورد اول نمایش داده شده‌اند؛ تعداد کل: ${apps.size}.",
                        color = Color(0xFFFBBF24), fontSize = 11.sp
                    )
                }
            }
            Text(
                "محدودیت: برنامه‌هایی که آیکن/فعالیت قابل اجرا ندارند در این فهرست نیستند. Android ممکن است بعضی بسته‌ها را به‌دلیل محدودیت دیدپذیری پنهان کند؛ این گزارش فهرست قطعی همه اجزای نصب‌شده نیست.",
                color = Color(0xFFFBBF24), fontSize = 11.sp
            )
        }
    }
}

private data class AppUsageEntry(
    val label: String,
    val packageName: String,
    val foregroundTimeMillis: Long,
    val isSystemApp: Boolean
)

private fun hasUsageStatsAccess(context: Context): Boolean {
    val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
    @Suppress("DEPRECATION")
    val mode = appOps.checkOpNoThrow(
        AppOpsManager.OPSTR_GET_USAGE_STATS,
        Process.myUid(),
        context.packageName
    )
    return mode == AppOpsManager.MODE_ALLOWED
}

private fun loadRecentAppUsage(context: Context): List<AppUsageEntry> {
    val usageManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    val endTime = System.currentTimeMillis()
    val startTime = endTime - 7L * 24L * 60L * 60L * 1000L
    val visibleApps = loadLaunchableApps(context).associateBy { it.packageName }
    val usageByPackage = usageManager.queryUsageStats(
        UsageStatsManager.INTERVAL_DAILY,
        startTime,
        endTime
    ).orEmpty()
        .asSequence()
        .filter { it.totalTimeInForeground > 0L && visibleApps.containsKey(it.packageName) }
        .groupBy { it.packageName }
        .mapValues { (_, entries) -> entries.sumOf { it.totalTimeInForeground } }

    return usageByPackage.mapNotNull { (packageName, duration) ->
        val app = visibleApps[packageName] ?: return@mapNotNull null
        AppUsageEntry(app.label, packageName, duration, app.isSystemApp)
    }.sortedByDescending { it.foregroundTimeMillis }
}

private fun formatUsageDuration(durationMillis: Long): String {
    val totalMinutes = (durationMillis / 60_000L).coerceAtLeast(0L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (hours > 0L) "${hours} ساعت و ${minutes} دقیقه" else "${minutes} دقیقه"
}

@Composable
private fun AppUsageAuditPanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var hasAccess by remember { mutableStateOf(hasUsageStatsAccess(context)) }
    var isLoading by remember { mutableStateOf(false) }
    var entries by remember { mutableStateOf<List<AppUsageEntry>>(emptyList()) }
    var hasReport by remember { mutableStateOf(false) }
    var message by remember {
        mutableStateOf("برای مشاهده زمان استفاده، دسترسی ویژه Usage Access را خودت در تنظیمات Android فعال کن. این داده فقط روی همین دستگاه خوانده می‌شود.")
    }

    val settingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        hasAccess = hasUsageStatsAccess(context)
        message = if (hasAccess) {
            "دسترسی فعال شد. حالا گزارش ۷ روز اخیر را اجرا کن."
        } else {
            "دسترسی Usage Access هنوز فعال نیست؛ بدون آن امکان تهیه گزارش وجود ندارد."
        }
    }

    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text("برنامه‌های پرکاربرد · ۷ روز اخیر", color = Color.White, fontWeight = FontWeight.Bold)
            Text(
                "این گزارش فقط مدت حضور برنامه در پیش‌زمینه را نشان می‌دهد؛ زمان استفاده به معنی مصرف باتری، CPU یا وجود خرابی نیست.",
                color = Muted, fontSize = 12.sp
            )
            Text(
                if (hasAccess) "وضعیت دسترسی: فعال" else "وضعیت دسترسی: غیرفعال",
                color = if (hasAccess) Color(0xFF86EFAC) else Color(0xFFFBBF24),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Button(
                onClick = {
                    val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                    runCatching { settingsLauncher.launch(intent) }
                        .onFailure {
                            runCatching { settingsLauncher.launch(Intent(Settings.ACTION_SETTINGS)) }
                                .onFailure { message = "باز کردن تنظیمات دسترسی Usage Access ممکن نشد." }
                        }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (hasAccess) "بررسی یا تغییر دسترسی" else "فعال‌سازی دسترسی آمار استفاده") }
            Button(
                onClick = {
                    hasAccess = hasUsageStatsAccess(context)
                    if (!hasAccess) {
                        message = "ابتدا Usage Access را از تنظیمات فعال کن."
                        return@Button
                    }
                    if (isLoading) return@Button
                    isLoading = true
                    message = "در حال خواندن آمار استفاده محلی…"
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching { loadRecentAppUsage(context) }
                        }
                        result.onSuccess {
                            entries = it
                            hasReport = true
                            message = if (it.isEmpty()) {
                                "داده قابل‌نمایشی پیدا نشد. ممکن است دسترسی تازه فعال شده باشد یا Android داده‌ای در این بازه ارائه نکند."
                            } else {
                                "گزارش آماده شد؛ ${it.size} برنامه دارای زمان استفاده نمایش داده می‌شود."
                            }
                        }.onFailure {
                            message = "خواندن آمار استفاده ممکن نشد: ${it.message ?: "خطای نامشخص"}"
                        }
                        isLoading = false
                    }
                },
                enabled = hasAccess && !isLoading,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (isLoading) "در حال تهیه گزارش…" else "بررسی استفاده ۷ روز اخیر") }
            Text(message, color = Muted, fontSize = 12.sp)
            if (hasReport && entries.isNotEmpty()) {
                entries.take(20).forEachIndexed { index, app ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF202F43))) {
                        Column(
                            Modifier.fillMaxWidth().padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text("${index + 1}. ${app.label}", color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(formatUsageDuration(app.foregroundTimeMillis), color = Neon, fontSize = 13.sp)
                            Text(
                                "${app.packageName} · ${if (app.isSystemApp) "سیستمی" else "کاربر"}",
                                color = Muted, fontSize = 10.sp
                            )
                        }
                    }
                }
                if (entries.size > 20) {
                    Text("برای خوانایی، ۲۰ برنامه اول از مجموع ${entries.size} مورد نمایش داده شده‌اند.", color = Muted, fontSize = 11.sp)
                }
            }
            Text(
                "حریم خصوصی: آمار استفاده می‌تواند اطلاعات حساسی درباره عادت‌های کاربر آشکار کند. برنامه فقط با انتخاب خودت آن را از Android می‌خواند؛ داده‌ها در این قابلیت آپلود یا به سرویس بیرونی ارسال نمی‌شوند. این گزارش بر اساس برنامه‌های قابل‌مشاهده در لانچر است و ممکن است کامل نباشد.",
                color = Color(0xFFFBBF24), fontSize = 11.sp
            )
        }
    }
}

private data class SensitivePermissionEntry(
    val appLabel: String,
    val packageName: String,
    val permissionName: String,
    val granted: Boolean,
    val isSystemApp: Boolean
)

private fun loadSensitivePermissionAudit(context: Context): List<SensitivePermissionEntry> {
    val packageManager = context.packageManager
    val apps = loadLaunchableApps(context)
    val results = mutableListOf<SensitivePermissionEntry>()

    for (app in apps) {
        val packageInfo = runCatching {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(app.packageName, PackageManager.GET_PERMISSIONS)
        }.getOrNull() ?: continue

        val requested = packageInfo.requestedPermissions ?: continue
        val flags = packageInfo.requestedPermissionsFlags
        requested.forEachIndexed { index, permissionName ->
            val permissionInfo = runCatching {
                @Suppress("DEPRECATION")
                packageManager.getPermissionInfo(permissionName, 0)
            }.getOrNull() ?: return@forEachIndexed

            val baseProtection = permissionInfo.protectionLevel and PermissionInfo.PROTECTION_MASK_BASE
            if (baseProtection != PermissionInfo.PROTECTION_DANGEROUS) return@forEachIndexed

            val isGranted = ((flags?.getOrNull(index) ?: 0) and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
            results += SensitivePermissionEntry(
                appLabel = app.label,
                packageName = app.packageName,
                permissionName = permissionName,
                granted = isGranted,
                isSystemApp = app.isSystemApp
            )
        }
    }

    return results.sortedWith(
        compareBy<SensitivePermissionEntry> { it.appLabel.lowercase(Locale.getDefault()) }
            .thenBy { it.permissionName }
    )
}


private data class PermissionChange(
    val packageName: String,
    val permissionName: String,
    val changeType: String,
    val wasGranted: Boolean?,
    val isGranted: Boolean?
)

private data class PermissionSnapshotComparison(
    val comparedAtMillis: Long,
    val baselineCreated: Boolean,
    val changes: List<PermissionChange>
)

private const val PERMISSION_HISTORY_PREFS = "permission_audit_history"
private const val PERMISSION_SNAPSHOT_KEY = "latest_snapshot"
private const val PERMISSION_LAST_COMPARISON_KEY = "last_comparison"

private fun loadSavedPermissionComparison(context: Context): PermissionSnapshotComparison? {
    val raw = context.getSharedPreferences(PERMISSION_HISTORY_PREFS, Context.MODE_PRIVATE)
        .getString(PERMISSION_LAST_COMPARISON_KEY, null) ?: return null
    return runCatching {
        val root = JSONObject(raw)
        val changesJson = root.optJSONArray("changes") ?: JSONArray()
        val changes = buildList {
            for (index in 0 until changesJson.length()) {
                val item = changesJson.optJSONObject(index) ?: continue
                add(
                    PermissionChange(
                        packageName = item.optString("packageName"),
                        permissionName = item.optString("permissionName"),
                        changeType = item.optString("changeType"),
                        wasGranted = if (item.isNull("wasGranted")) null else item.optBoolean("wasGranted"),
                        isGranted = if (item.isNull("isGranted")) null else item.optBoolean("isGranted")
                    )
                )
            }
        }
        PermissionSnapshotComparison(
            comparedAtMillis = root.optLong("comparedAtMillis"),
            baselineCreated = root.optBoolean("baselineCreated"),
            changes = changes
        )
    }.getOrNull()
}

private fun compareAndStorePermissionSnapshot(
    context: Context,
    entries: List<SensitivePermissionEntry>
): PermissionSnapshotComparison {
    val prefs = context.getSharedPreferences(PERMISSION_HISTORY_PREFS, Context.MODE_PRIVATE)
    val previousRaw = prefs.getString(PERMISSION_SNAPSHOT_KEY, null)
    val current = entries.associate { "${it.packageName}|${it.permissionName}" to it.granted }
    val now = System.currentTimeMillis()

    val comparison = if (previousRaw == null) {
        PermissionSnapshotComparison(now, baselineCreated = true, changes = emptyList())
    } else {
        val previous = runCatching {
            val array = JSONArray(previousRaw)
            buildMap {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    val key = "${item.optString("packageName")}|${item.optString("permissionName")}"
                    put(key, item.optBoolean("granted"))
                }
            }
        }.getOrElse { emptyMap() }

        val changes = buildList {
            current.forEach { (key, granted) ->
                val oldValue = previous[key]
                val parts = key.split("|", limit = 2)
                if (parts.size == 2) {
                    when {
                        oldValue == null -> add(PermissionChange(parts[0], parts[1], "added", null, granted))
                        oldValue != granted -> add(
                            PermissionChange(
                                parts[0], parts[1],
                                if (granted) "granted" else "revoked",
                                oldValue, granted
                            )
                        )
                    }
                }
            }
            previous.forEach { (key, oldGranted) ->
                if (!current.containsKey(key)) {
                    val parts = key.split("|", limit = 2)
                    if (parts.size == 2) {
                        add(PermissionChange(parts[0], parts[1], "not_seen", oldGranted, null))
                    }
                }
            }
        }.sortedWith(compareBy<PermissionChange> { it.packageName }.thenBy { it.permissionName })
        PermissionSnapshotComparison(now, baselineCreated = false, changes = changes)
    }

    val snapshot = JSONArray()
    entries.forEach { entry ->
        snapshot.put(
            JSONObject()
                .put("packageName", entry.packageName)
                .put("permissionName", entry.permissionName)
                .put("granted", entry.granted)
        )
    }
    val changesJson = JSONArray()
    comparison.changes.forEach { change ->
        changesJson.put(
            JSONObject()
                .put("packageName", change.packageName)
                .put("permissionName", change.permissionName)
                .put("changeType", change.changeType)
                .put("wasGranted", change.wasGranted)
                .put("isGranted", change.isGranted)
        )
    }
    val comparisonJson = JSONObject()
        .put("comparedAtMillis", comparison.comparedAtMillis)
        .put("baselineCreated", comparison.baselineCreated)
        .put("changes", changesJson)

    // Persist only permission metadata and grant states in this app's private storage.
    prefs.edit()
        .putString(PERMISSION_SNAPSHOT_KEY, snapshot.toString())
        .putString(PERMISSION_LAST_COMPARISON_KEY, comparisonJson.toString())
        .apply()
    return comparison
}

private fun permissionChangeDescription(change: PermissionChange): String = when (change.changeType) {
    "added" -> "در ممیزی جدید دیده شد؛ وضعیت: ${if (change.isGranted == true) "اعطا شده" else "اعطا نشده"}"
    "granted" -> "وضعیت از اعطانشده به اعطاشده تغییر کرده است."
    "revoked" -> "وضعیت از اعطاشده به اعطانشده تغییر کرده است."
    "not_seen" -> "در ممیزی جدید دیده نشد؛ ممکن است برنامه از محدوده قابل‌مشاهده خارج شده یا دیگر این مجوز را درخواست نکند."
    else -> "تغییر وضعیت نامشخص"
}

private fun readablePermissionName(permissionName: String): String = when (permissionName) {
    "android.permission.CAMERA" -> "دوربین"
    "android.permission.RECORD_AUDIO" -> "میکروفون"
    "android.permission.ACCESS_FINE_LOCATION" -> "موقعیت دقیق"
    "android.permission.ACCESS_COARSE_LOCATION" -> "موقعیت تقریبی"
    "android.permission.READ_CONTACTS" -> "خواندن مخاطبان"
    "android.permission.WRITE_CONTACTS" -> "تغییر مخاطبان"
    "android.permission.READ_CALL_LOG" -> "خواندن سابقه تماس"
    "android.permission.WRITE_CALL_LOG" -> "تغییر سابقه تماس"
    "android.permission.READ_SMS" -> "خواندن پیامک"
    "android.permission.SEND_SMS" -> "ارسال پیامک"
    "android.permission.RECEIVE_SMS" -> "دریافت پیامک"
    "android.permission.READ_PHONE_STATE" -> "وضعیت تلفن"
    "android.permission.READ_CALENDAR" -> "خواندن تقویم"
    "android.permission.WRITE_CALENDAR" -> "تغییر تقویم"
    "android.permission.BODY_SENSORS" -> "حسگرهای بدن"
    "android.permission.READ_MEDIA_IMAGES" -> "خواندن تصاویر"
    "android.permission.READ_MEDIA_VIDEO" -> "خواندن ویدئوها"
    "android.permission.READ_MEDIA_AUDIO" -> "خواندن فایل‌های صوتی"
    "android.permission.POST_NOTIFICATIONS" -> "ارسال اعلان"
    "android.permission.BLUETOOTH_CONNECT" -> "اتصال به دستگاه‌های بلوتوث"
    else -> permissionName.substringAfterLast('.')
}

@Composable
private fun SensitivePermissionsAuditPanel() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var entries by remember { mutableStateOf<List<SensitivePermissionEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var hasScanned by remember { mutableStateOf(false) }
    var comparison by remember { mutableStateOf(loadSavedPermissionComparison(context)) }
    var message by remember {
        mutableStateOf("با انتخاب دکمه، مجوزهای خطرناکِ اعلام‌شده در برنامه‌های قابل‌مشاهده بررسی می‌شوند. هیچ مجوزی تغییر داده نمی‌شود.")
    }

    Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
        Column(
            Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Text("بررسی مجوزهای حساس برنامه‌ها", color = Color.White, fontWeight = FontWeight.Bold)
            Text(
                "فقط مجوزهایی فهرست می‌شوند که برنامه درخواست کرده و Android آن‌ها را در سطح dangerous طبقه‌بندی می‌کند. این فهرست به‌تنهایی نشانه جاسوسی یا بدافزار نیست.",
                color = Muted, fontSize = 12.sp
            )
            Button(
                onClick = {
                    if (isLoading) return@Button
                    isLoading = true
                    message = "در حال بررسی مجوزهای اعلام‌شده…"
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching { loadSensitivePermissionAudit(context) }
                        }
                        result.onSuccess { scannedEntries ->
                            entries = scannedEntries
                            comparison = compareAndStorePermissionSnapshot(context, scannedEntries)
                            hasScanned = true
                            message = if (scannedEntries.isEmpty()) {
                                "مجوز حساس قابل‌نمایشی در برنامه‌های قابل‌مشاهده پیدا نشد."
                            } else {
                                "بررسی تمام شد؛ ${scannedEntries.size} مورد مجوز حساس در برنامه‌های قابل‌مشاهده پیدا شد."
                            }
                        }.onFailure {
                            message = "بررسی مجوزها انجام نشد: ${it.message ?: "خطای نامشخص"}"
                        }
                        isLoading = false
                    }
                },
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (isLoading) "در حال بررسی…" else if (hasScanned) "بررسی دوباره مجوزها" else "شروع ممیزی مجوزها") }
            Text(message, color = Muted, fontSize = 12.sp)

            comparison?.let { saved ->
                Text(
                    if (saved.baselineCreated) {
                        "اولین تصویر مبنا در این دستگاه ذخیره شد؛ اسکن بعدی امکان مقایسه را فراهم می‌کند."
                    } else {
                        "آخرین مقایسه: ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(saved.comparedAtMillis))} · تغییرات: ${saved.changes.size}"
                    },
                    color = Color(0xFFB9D7E8), fontSize = 11.sp
                )
                if (!saved.baselineCreated && saved.changes.isNotEmpty()) {
                    saved.changes.take(30).forEach { change ->
                        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF202F43))) {
                            Column(
                                Modifier.fillMaxWidth().padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(change.packageName, color = Color.White, fontWeight = FontWeight.SemiBold)
                                Text(readablePermissionName(change.permissionName), color = Neon, fontSize = 12.sp)
                                Text(permissionChangeDescription(change), color = Muted, fontSize = 11.sp)
                            }
                        }
                    }
                    if (saved.changes.size > 30) {
                        Text("۳۰ تغییر اول از مجموع ${saved.changes.size} مورد نمایش داده شده‌اند.", color = Muted, fontSize = 11.sp)
                    }
                } else if (!saved.baselineCreated) {
                    Text("در این مقایسه تغییری نسبت به اسکن قبلی دیده نشد.", color = Color(0xFF86EFAC), fontSize = 11.sp)
                }
            }
            if (hasScanned && entries.isNotEmpty()) {
                val grantedCount = entries.count { it.granted }
                Text(
                    "اعطاشده: ${grantedCount} · درخواست‌شده ولی اعطا‌نشده: ${entries.size - grantedCount}",
                    color = Color(0xFFB9D7E8), fontSize = 12.sp
                )
                entries.take(80).forEach { entry ->
                    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF202F43))) {
                        Column(
                            Modifier.fillMaxWidth().padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(entry.appLabel, color = Color.White, fontWeight = FontWeight.SemiBold)
                            Text(
                                readablePermissionName(entry.permissionName),
                                color = Color(0xFFB9D7E8), fontSize = 12.sp
                            )
                            Text(
                                if (entry.granted) "وضعیت: مجوز اعطا شده" else "وضعیت: مجوز اعطا نشده",
                                color = if (entry.granted) Color(0xFFFBBF24) else Color(0xFF86EFAC),
                                fontSize = 11.sp
                            )
                            Text(
                                "${entry.packageName} · ${if (entry.isSystemApp) "سیستمی" else "کاربر"}",
                                color = Muted, fontSize = 10.sp
                            )
                            Button(
                                onClick = {
                                    val intent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.parse("package:${entry.packageName}")
                                    )
                                    runCatching { context.startActivity(intent) }
                                        .onFailure { message = "باز کردن صفحه اطلاعات برنامه ممکن نشد." }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("بررسی تنظیمات این برنامه") }
                        }
                    }
                }
                if (entries.size > 80) {
                    Text("برای خوانایی، ۸۰ مورد اول از مجموع ${entries.size} مورد نمایش داده شده‌اند.", color = Muted, fontSize = 11.sp)
                }
            }
            Text(
                "مقایسه تغییرات در حافظه خصوصی همین برنامه نگهداری می‌شود و به اینترنت ارسال نمی‌شود. مواردی که در اسکن بعدی دیده نمی‌شوند الزاماً حذف مجوز نیستند؛ ممکن است برنامه دیگر در محدوده قابل‌مشاهده نباشد. حذف داده‌های برنامه، سابقه مقایسه را پاک می‌کند. "+
                "حریم خصوصی و محدودیت: فقط نام بسته‌ها و فراداده مجوزهای برنامه‌های دارای فعالیت لانچر خوانده می‌شود؛ محتوای پیامک، مخاطبان، فایل‌ها یا موقعیت مکانی خوانده نمی‌شود. هیچ مجوزی خودکار لغو یا اعطا نمی‌شود. Android ممکن است بعضی بسته‌ها را پنهان کند.",
                color = Color(0xFFFBBF24), fontSize = 11.sp
            )
        }
    }
}

