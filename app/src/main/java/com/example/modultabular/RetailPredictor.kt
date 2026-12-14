package com.example.modultabular

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class BusinessForecast(
    val estimatedRevenueGbp: Double,
    val estimatedUnitsSold: Int,
    val recommendedStockUnits: Int,
    val bufferPercent: Int,
    val averageThreeMonthRevenueGbp: Double,
    val trendStabilityLabel: String,
    val seasonNote: String,
    val actionAdvice: String
)

class RetailPredictor(context: Context) : AutoCloseable {
    private val env: OrtEnvironment = OrtEnvironment.getEnvironment()
    private val session: OrtSession

    init {
        val modelBytes = context.assets
            .open("model_prediksi_retail_xgb.onnx")
            .use { it.readBytes() }
        session = env.createSession(modelBytes, OrtSession.SessionOptions())
    }

    suspend fun predictForMerchant(
        targetMonth: Int,
        avgPriceGbp: Float,
        lag1SalesGbp: Float,
        lag1Qty: Float,
        lag2SalesGbp: Float,
        lag3SalesGbp: Float
    ): Result<BusinessForecast> = withContext(Dispatchers.Default) {
        runCatching {
            val rollingMean3 = (lag1SalesGbp + lag2SalesGbp + lag3SalesGbp) / 3f
            val variance = (
                    (lag1SalesGbp - rollingMean3) * (lag1SalesGbp - rollingMean3) +
                            (lag2SalesGbp - rollingMean3) * (lag2SalesGbp - rollingMean3) +
                            (lag3SalesGbp - rollingMean3) * (lag3SalesGbp - rollingMean3)
                    ) / 2f
            val rollingStd3 = sqrt(variance)
            val histExpandingMean = rollingMean3

            val angle = 2.0 * PI * targetMonth / 12.0
            val monthSin = sin(angle).toFloat()
            val monthCos = cos(angle).toFloat()
            val isPeakSeason = if (targetMonth in listOf(10, 11, 12)) 1f else 0f
            val isYearEnd = if (targetMonth in listOf(11, 12)) 1f else 0f

            val features = floatArrayOf(
                lag1SalesGbp,
                lag2SalesGbp,
                lag3SalesGbp,
                lag1Qty,
                rollingMean3,
                rollingStd3,
                histExpandingMean,
                avgPriceGbp,
                targetMonth.toFloat(),
                monthSin,
                monthCos,
                isPeakSeason,
                isYearEnd
            )

            val inputName = session.inputNames.first()
            val shape = longArrayOf(1, features.size.toLong())

            val estimatedRevenueGbp = OnnxTensor.createTensor(
                env,
                FloatBuffer.wrap(features),
                shape
            ).use { tensor ->
                session.run(mapOf(inputName to tensor)).use { results ->
                    val output = results[0].value as Array<FloatArray>
                    maxOf(0f, output[0][0]).toDouble()
                }
            }

            val estimatedUnits = if (avgPriceGbp > 0f) {
                ceil(estimatedRevenueGbp / avgPriceGbp).toInt()
            } else {
                0
            }

            val cv = if (rollingMean3 > 0f) rollingStd3 / rollingMean3 else 0f
            val isVolatile = cv > 0.25f
            val peak = isPeakSeason == 1f

            val bufferRatio = when {
                peak && isVolatile -> 0.25f
                peak || isVolatile -> 0.15f
                else -> 0.05f
            }
            val recommendedStock = ceil(estimatedUnits * (1f + bufferRatio)).toInt()

            val stabilityLabel = when {
                cv < 0.15f -> "Sangat Stabil"
                cv <= 0.30f -> "Fluktuasi Normal"
                else -> "Naik-Turun Tajam"
            }

            val seasonText = if (peak) {
                "Musim Ramai (Q4 / Peak Season)"
            } else {
                "Periode Reguler"
            }

            val advice = when {
                peak && isVolatile ->
                    "Permintaan berpotensi melonjak di musim ramai, namun riwayat omzet 3 bulan terakhir cukup fluktuatif. Amankan stok cadangan +25% agar tidak kehabisan barang."
                peak ->
                    "Memasuki musim belanja ramai (Q4). Siapkan stok ekstra +15% dari estimasi terjual untuk mengantisipasi lonjakan pesanan."
                isVolatile ->
                    "Penjualan 3 bulan terakhir cukup naik-turun. Siapkan cadangan stok +15% dan pantau pergerakan barang tiap minggu."
                else ->
                    "Tren penjualan toko tergolong stabil. Cukup siapkan stok sesuai proyeksi ditambah cadangan tipis +5%."
            }

            BusinessForecast(
                estimatedRevenueGbp = estimatedRevenueGbp,
                estimatedUnitsSold = estimatedUnits,
                recommendedStockUnits = recommendedStock,
                bufferPercent = (bufferRatio * 100).toInt(),
                averageThreeMonthRevenueGbp = rollingMean3.toDouble(),
                trendStabilityLabel = stabilityLabel,
                seasonNote = seasonText,
                actionAdvice = advice
            )
        }
    }

    override fun close() {
        session.close()
    }
}