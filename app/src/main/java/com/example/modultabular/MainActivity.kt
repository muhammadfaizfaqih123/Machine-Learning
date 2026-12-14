package com.example.modultabular

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    MerchantForecastScreen()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MerchantForecastScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val predictor = remember { RetailPredictor(context) }
    DisposableEffect(Unit) { onDispose { predictor.close() } }

    val months = listOf(
        1 to "Januari", 2 to "Februari", 3 to "Maret", 4 to "April",
        5 to "Mei", 6 to "Juni", 7 to "Juli", 8 to "Agustus",
        9 to "September", 10 to "Oktober (Awal Q4)",
        11 to "November (Peak Season Q4)", 12 to "Desember (Peak Akhir Tahun)"
    )

    var selectedMonth by remember { mutableIntStateOf(11) }
    var monthExpanded by remember { mutableStateOf(false) }

    var avgPrice by remember { mutableStateOf("4.25") }
    var lag1Sales by remember { mutableStateOf("850.00") }
    var lag1Qty by remember { mutableStateOf("200") }
    var lag2Sales by remember { mutableStateOf("620.00") }
    var lag3Sales by remember { mutableStateOf("540.00") }

    var forecast by remember { mutableStateOf<BusinessForecast?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isCalculating by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Proyeksi Omzet & Stok Toko",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Hitung estimasi penjualan (£) dan jumlah stok barang yang perlu disiapkan bulan depan.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        ExposedDropdownMenuBox(
            expanded = monthExpanded,
            onExpandedChange = { monthExpanded = !monthExpanded }
        ) {
            OutlinedTextField(
                value = months.first { it.first == selectedMonth }.second,
                onValueChange = {},
                readOnly = true,
                label = { Text("Bulan Target Prediksi") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = monthExpanded) },
                modifier = Modifier.menuAnchor().fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = monthExpanded,
                onDismissRequest = { monthExpanded = false }
            ) {
                months.forEach { (num, name) ->
                    DropdownMenuItem(
                        text = { Text(name) },
                        onClick = {
                            selectedMonth = num
                            monthExpanded = false
                        }
                    )
                }
            }
        }

        DecimalInputField(
            label = "Harga Jual Rata-Rata Produk (£)",
            helper = "Contoh: 4.25 (gunakan titik untuk desimal)",
            value = avgPrice,
            onValueChange = { avgPrice = sanitizeDecimal(it) }
        )
        DecimalInputField(
            label = "Omzet Bulan Lalu (£)",
            helper = "Total pemasukan kotor 1 bulan terakhir",
            value = lag1Sales,
            onValueChange = { lag1Sales = sanitizeDecimal(it) }
        )
        DecimalInputField(
            label = "Jumlah Barang Terjual Bulan Lalu (Unit)",
            helper = "Total produk terjual 1 bulan terakhir",
            value = lag1Qty,
            onValueChange = { lag1Qty = it.filter(Char::isDigit) }
        )
        DecimalInputField(
            label = "Omzet 2 Bulan Lalu (£)",
            helper = "Total pemasukan kotor 2 bulan sebelumnya",
            value = lag2Sales,
            onValueChange = { lag2Sales = sanitizeDecimal(it) }
        )
        DecimalInputField(
            label = "Omzet 3 Bulan Lalu (£)",
            helper = "Total pemasukan kotor 3 bulan sebelumnya",
            value = lag3Sales,
            onValueChange = { lag3Sales = sanitizeDecimal(it) }
        )

        Button(
            onClick = {
                val p = avgPrice.toFloatOrNull()
                val l1 = lag1Sales.toFloatOrNull()
                val q1 = lag1Qty.toFloatOrNull()
                val l2 = lag2Sales.toFloatOrNull()
                val l3 = lag3Sales.toFloatOrNull()

                if (p == null || p <= 0f || l1 == null || q1 == null || l2 == null || l3 == null) {
                    errorMsg = "Mohon isi semua kolom dengan angka yang valid (harga satuan harus lebih dari 0)."
                    return@Button
                }

                errorMsg = null
                isCalculating = true
                scope.launch {
                    predictor.predictForMerchant(selectedMonth, p, l1, q1, l2, l3)
                        .onSuccess {
                            forecast = it
                            isCalculating = false
                        }
                        .onFailure {
                            errorMsg = "Gagal menghitung proyeksi: ${it.localizedMessage}"
                            isCalculating = false
                        }
                }
            },
            enabled = !isCalculating,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
        ) {
            Text(if (isCalculating) "Menghitung..." else "Hitung Estimasi Omzet & Stok")
        }

        errorMsg?.let {
            Text(text = it, color = MaterialTheme.colorScheme.error)
        }

        forecast?.let { res ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Estimasi Omzet Bulan Target",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = formatGbp(res.estimatedRevenueGbp),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    HorizontalDivider()

                    Text(
                        text = "Rekomendasi Persiapan Stok: ${res.recommendedStockUnits} unit",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Terdiri dari proyeksi terjual ${res.estimatedUnitsSold} unit + cadangan aman ${res.bufferPercent}%.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text("Rata-Rata Omzet 3 Bulan: ${formatGbp(res.averageThreeMonthRevenueGbp)}")
                    Text("Kondisi Tren Toko: ${res.trendStabilityLabel}")
                    Text("Kategori Bulan: ${res.seasonNote}")

                    HorizontalDivider()

                    Text(
                        text = "Saran Tindakan:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = res.actionAdvice,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun DecimalInputField(
    label: String,
    helper: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        supportingText = { Text(helper) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}

private fun sanitizeDecimal(input: String): String {
    var dotSeen = false
    return buildString {
        for (ch in input) {
            if (ch.isDigit()) {
                append(ch)
            } else if (ch == '.' && !dotSeen) {
                dotSeen = true
                append(ch)
            }
        }
    }
}

private fun formatGbp(amount: Double): String {
    return NumberFormat.getCurrencyInstance(Locale.UK).format(amount)
}