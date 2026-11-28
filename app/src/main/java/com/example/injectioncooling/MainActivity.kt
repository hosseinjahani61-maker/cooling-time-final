package com.example.injectioncooling

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.PI
import kotlin.math.ln
import kotlin.math.pow

data class PolymerSpec(
    val nameFa: String,
    val code: String,
    val suggestedMeltTempC: Double,     // دمای مذاب پیشنهادی (°C)
    val suggestedEjectTempC: Double,   // دمای قطعه در زمان پران پیشنهادی (°C)
    val defaultMoldTempC: Double,      // دمای سطح قالب پیشنهادی برای محاسبه (°C)
    val thermalDiffusivity: Double     // ضریب نفوذ حرارتی alpha (m^2/s)
)

val polymerList = listOf(
    PolymerSpec("پلی‌پروپیلن (PP)", "PP", 230.0, 95.0, 45.0, 9.6e-8),
    PolymerSpec("پلی‌اتیلن سنگین (HDPE)", "HDPE", 220.0, 80.0, 40.0, 1.3e-7),
    PolymerSpec("پلی‌اتیلن سبک خطی (LLDPE)", "LLDPE", 215.0, 70.0, 35.0, 1.1e-7),
    PolymerSpec("پلی‌استایرن همه‌منظوره (GPPS)", "PS", 210.0, 75.0, 40.0, 8.8e-8),
    PolymerSpec("آکریلونیتریل بوتادین استایرن (ABS)", "ABS", 235.0, 85.0, 55.0, 1.05e-7),
    PolymerSpec("پلی‌کربنات (PC)", "PC", 295.0, 125.0, 85.0, 1.4e-7),
    PolymerSpec("پلی‌آمید ۶ / نایلون ۶ (PA6)", "PA6", 260.0, 110.0, 70.0, 1.15e-7),
    PolymerSpec("پلی‌استال / POM (Delrin)", "POM", 205.0, 100.0, 75.0, 1.0e-7),
    PolymerSpec("پلی‌متیل متاکریلات / پلکسی (PMMA)", "PMMA", 240.0, 90.0, 60.0, 1.1e-7),
    PolymerSpec("PVC سخت (uPVC)", "PVC", 190.0, 65.0, 35.0, 9.2e-8)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                MaterialTheme(
                    colorScheme = lightColorScheme(
                        primary = Color(0xFF005A9C),
                        secondary = Color(0xFF00796B)
                    )
                ) {
                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        CoolingTimeScreen()
                    }
                }
            }
        }
    }
}

private fun fmtNum(value: Double, decimals: Int = 1): String {
    return String.format(Locale.US, "%.${decimals}f", value)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoolingTimeScreen() {
    var selectedPolymer by remember { mutableStateOf(polymerList.first()) }
    var dropdownExpanded by remember { mutableStateOf(false) }

    var thicknessInput by remember { mutableStateOf("2.5") }
    var meltTempInput by remember { mutableStateOf(fmtNum(polymerList.first().suggestedMeltTempC, 0)) }
    var ejectTempInput by remember { mutableStateOf(fmtNum(polymerList.first().suggestedEjectTempC, 0)) }
    var moldTempInput by remember { mutableStateOf(fmtNum(polymerList.first().defaultMoldTempC, 0)) }

    var coolingTimeSec by remember { mutableStateOf<Double?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun applyPolymerDefaults(polymer: PolymerSpec) {
        selectedPolymer = polymer
        meltTempInput = fmtNum(polymer.suggestedMeltTempC, 0)
        ejectTempInput = fmtNum(polymer.suggestedEjectTempC, 0)
        moldTempInput = fmtNum(polymer.defaultMoldTempC, 0)
        coolingTimeSec = null
        errorMessage = null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(18.dp)
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "محاسبه زمان خنک‌کاری قالب",
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = "تزریق پلاستیک (فرمول انتقال حرارت Ballman & Shusman)",
            fontSize = 12.sp,
            color = Color.Gray,
            modifier = Modifier.padding(bottom = 18.dp)
        )

        // 1. انتخاب نوع پلیمر
        ExposedDropdownMenuBox(
            expanded = dropdownExpanded,
            onExpandedChange = { dropdownExpanded = !dropdownExpanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = "${selectedPolymer.nameFa} [${selectedPolymer.code}]",
                onValueChange = {},
                readOnly = true,
                label = { Text("نوع پلیمر") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                modifier = Modifier
                    .menuAnchor()
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = dropdownExpanded,
                onDismissRequest = { dropdownExpanded = false }
            ) {
                polymerList.forEach { polymer ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                "${polymer.nameFa} — پیشنهادی: مذاب ${fmtNum(polymer.suggestedMeltTempC, 0)}°C / پران ${fmtNum(polymer.suggestedEjectTempC, 0)}°C"
                            )
                        },
                        onClick = {
                            applyPolymerDefaults(polymer)
                            dropdownExpanded = false
                        }
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "پیشنهادی ${selectedPolymer.code}: مذاب ${fmtNum(selectedPolymer.suggestedMeltTempC, 0)}°C | پران ${fmtNum(selectedPolymer.suggestedEjectTempC, 0)}°C",
                fontSize = 12.sp,
                color = Color(0xFF005A9C)
            )
            TextButton(onClick = { applyPolymerDefaults(selectedPolymer) }) {
                Text("بازنشانی دماها", fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 2. ضخامت قطعه (mm)
        OutlinedTextField(
            value = thicknessInput,
            onValueChange = { thicknessInput = it.filter { ch -> ch.isDigit() || ch == '.' } },
            label = { Text("ضخامت قطعه (میلی‌متر - mm)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(12.dp))

        // 3. دمای مذاب (°C) - پیشنهادی ولی قابل تغییر
        OutlinedTextField(
            value = meltTempInput,
            onValueChange = { meltTempInput = it.filter { ch -> ch.isDigit() || ch == '.' || ch == '-' } },
            label = { Text("دمای مذاب (°C) — پیشنهادی: ${fmtNum(selectedPolymer.suggestedMeltTempC, 0)}°C") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(12.dp))

        // 4. دمای قطعه در زمان پران (°C) - پیشنهادی ولی قابل تغییر
        OutlinedTextField(
            value = ejectTempInput,
            onValueChange = { ejectTempInput = it.filter { ch -> ch.isDigit() || ch == '.' || ch == '-' } },
            label = { Text("دمای قطعه در زمان پران (°C) — پیشنهادی: ${fmtNum(selectedPolymer.suggestedEjectTempC, 0)}°C") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(12.dp))

        // 5. دمای قالب (°C) - قابل تغییر
        OutlinedTextField(
            value = moldTempInput,
            onValueChange = { moldTempInput = it.filter { ch -> ch.isDigit() || ch == '.' || ch == '-' } },
            label = { Text("دمای سطح قالب (°C)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = {
                errorMessage = null
                coolingTimeSec = null

                val sMm = thicknessInput.toDoubleOrNull()
                val tm = meltTempInput.toDoubleOrNull()
                val te = ejectTempInput.toDoubleOrNull()
                val tw = moldTempInput.toDoubleOrNull()

                when {
                    sMm == null || tm == null || te == null || tw == null -> {
                        errorMessage = "لطفاً تمام مقادیر عددی را به‌درستی وارد کنید."
                    }
                    sMm <= 0.0 -> {
                        errorMessage = "ضخامت قطعه باید بزرگ‌تر از صفر باشد."
                    }
                    tm <= tw || te <= tw -> {
                        errorMessage = "دمای مذاب و دمای پران باید بزرگ‌تر از دمای قالب باشند."
                    }
                    tm <= te -> {
                        errorMessage = "دمای مذاب باید بزرگ‌تر از دمای قطعه در زمان پران باشد."
                    }
                    else -> {
                        val ratio = (4.0 / PI) * ((tm - tw) / (te - tw))
                        if (ratio <= 0.0 || ln(ratio) <= 0.0) {
                            errorMessage = "ترکیب دماها برای محاسبه لگاریتم معتبر نیست؛ دمای پران را با دمای قالب بررسی کنید."
                        } else {
                            val sMeters = sMm / 1000.0
                            val alpha = selectedPolymer.thermalDiffusivity
                            val tc = (sMeters.pow(2) / (PI.pow(2) * alpha)) * ln(ratio)
                            coolingTimeSec = tc
                        }
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text(text = "محاسبه زمان خنک‌کاری", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(modifier = Modifier.height(18.dp))

        errorMessage?.let { err ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFEBEE)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = err,
                    color = Color(0xFFC62828),
                    modifier = Modifier.padding(14.dp),
                    fontWeight = FontWeight.Medium
                )
            }
        }

        coolingTimeSec?.let { tc ->
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFFE3F2FD)),
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier
                        .padding(18.dp)
                        .fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "زمان خنک‌کاری تخمینی:",
                        fontSize = 15.sp,
                        color = Color(0xFF0D47A1)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${fmtNum(tc, 2)} ثانیه",
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF005A9C)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "پلیمر: ${selectedPolymer.nameFa} | ضخامت: ${fmtNum(sMmOrDefault(thicknessInput), 2)} mm",
                        fontSize = 12.sp,
                        color = Color.DarkGray
                    )
                    Text(
                        text = "مذاب: ${meltTempInput}°C | پران: ${ejectTempInput}°C | قالب: ${moldTempInput}°C",
                        fontSize = 12.sp,
                        color = Color.DarkGray
                    )
                }
            }
        }
    }
}

private fun sMmOrDefault(input: String): Double = input.toDoubleOrNull() ?: 0.0
