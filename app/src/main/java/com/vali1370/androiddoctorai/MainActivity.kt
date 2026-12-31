package com.vali1370.androiddoctorai

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.hardware.Sensor
import android.hardware.SensorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var report by remember { mutableStateOf(DeviceDiagnostics.collect(this)) }
            MaterialTheme(colorScheme = darkColorScheme(
                primary = Color(0xFF67E8F9),
                secondary = Color(0xFF8BCEFA),
                background = Color(0xFF0B1220),
                surface = Color(0xFF172235)
            )) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF0B1220)) {
                    Dashboard(report)
                }
            }
        }
    }
}

data class DiagnosticItem(val title: String, val value: String, val detail: String = "")
data class DiagnosticReport(
    val device: List<DiagnosticItem>,
    val battery: List<DiagnosticItem>,
    val storage: List<DiagnosticItem>,
    val memory: List<DiagnosticItem>,
    val cpu: List<DiagnosticItem>,
    val sensors: List<DiagnosticItem>,
    val notes: List<String>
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
        val percent = if (level >= 0 && scale > 0) (level * 100) / scale else -1
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val health = when (batteryIntent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "خوب"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "بیش از حد گرم"
            BatteryManager.BATTERY_HEALTH_DEAD -> "فرسوده"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "ولتاژ بیش از حد"
            BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "خطای گزارش‌شده"
            else -> "نامشخص"
        }
        val battery = listOf(
            DiagnosticItem("شارژ باتری", if (percent >= 0) "$percent٪" else "نامشخص"),
            DiagnosticItem("وضعیت شارژ", if (charging) "در حال شارژ / کامل" else "در حال تخلیه"),
            DiagnosticItem("سلامت گزارش‌شده", health, "گزارش سیستم‌عامل است؛ تست ظرفیت واقعی باتری نیست."),
            DiagnosticItem("دمای باتری", batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)?.takeIf { it >= 0 }?.let { "${it / 10.0} °C" } ?: "نامشخص")
        )

        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.totalBytes
        val free = stat.availableBytes
        val storage = listOf(
            DiagnosticItem("حافظه داخلی کل", formatBytes(total)),
            DiagnosticItem("فضای آزاد", formatBytes(free)),
            DiagnosticItem("فضای استفاده‌شده", formatBytes((total - free).coerceAtLeast(0)))
        )

        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memoryInfo = ActivityManager.MemoryInfo()
        manager.getMemoryInfo(memoryInfo)
        val memory = listOf(
            DiagnosticItem("RAM در دسترس سیستم", formatBytes(memoryInfo.availMem)),
            DiagnosticItem("وضعیت کمبود RAM", if (memoryInfo.lowMemory) "هشدار سیستم فعال است" else "عادی"),
            DiagnosticItem("آستانه کمبود حافظه", formatBytes(memoryInfo.threshold))
        )

        val cpu = mutableListOf(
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
            device, battery, storage, memory, cpu, sensors,
            listOf(
                "این نسخه فقط اطلاعاتی را می‌خواند که APIهای عادی اندروید ارائه می‌کنند.",
                "فایل‌های محافظت‌شده سیستم و ظرفیت واقعی باتری از این روش قابل سنجش نیستند.",
                "هیچ فایلی حذف یا تغییر داده نمی‌شود و تعمیر خودکار انجام نمی‌شود."
            )
        )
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
fun Dashboard(report: DiagnosticReport) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Android Doctor AI", color = Color(0xFF67E8F9), fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text("دستیار عیب‌یابی گوشی اندرویدی", color = Color.LightGray, fontSize = 14.sp)
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = { report = DeviceDiagnostics.collect(this@MainActivity) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("اسکن دوباره دستگاه")
            }
            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF123047))) {
                Column(Modifier.padding(14.dp)) {
                    Text("سطح دسترسی فعلی: عادی", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("بدون روت · بررسی فقط‌خواندنی", color = Color(0xFFB9D7E8), fontSize = 13.sp)
                }
            }
        }
        item { Header("مشخصات دستگاه") }
        items(report.device) { InfoCard(it) }
        item { Header("باتری") }
        items(report.battery) { InfoCard(it) }
        item { Header("حافظه داخلی") }
        items(report.storage) { InfoCard(it) }
        item { Header("حافظه RAM") }
        items(report.memory) { InfoCard(it) }
        item { Header("پردازنده و دما") }
        items(report.cpu) { InfoCard(it) }
        item { Header("حسگرها (${report.sensors.size})") }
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

@Composable
private fun Header(title: String) {
    Text(title, color = Color(0xFF67E8F9), fontSize = 18.sp, fontWeight = FontWeight.Bold)
}

@Composable
fun InfoCard(item: DiagnosticItem) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF172235))
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(item.title, color = Color(0xFFB8C7D9), fontSize = 13.sp)
            Text(item.value, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            if (item.detail.isNotBlank()) Text(item.detail, color = Color(0xFF8FA3BA), fontSize = 11.sp)
        }
    }
}
