# Aplikasi Prediksi Penjualan Retail (Android - Kotlin)

Aplikasi mobile berbasis Android (Kotlin + Jetpack Compose) untuk memprediksi estimasi penjualan bulanan produk *online retail* menggunakan model **XGBoost Regressor** yang telah dikonversi ke format **ONNX** agar berjalan secara *offline* di perangkat.

## Cara Mengunduh & Menginstal Aplikasi (.apk)
1. Buka menu **Releases** pada panel di sebelah kanan halaman repositori ini (atau buka tautan: `https://github.com/<username>/<nama-repo>/releases`).
2. Pada bagian **Assets**, klik dan unduh file **`RetailForecast-v1.0.apk`**.
3. Instal file `.apk` tersebut pada perangkat Android (minimal Android 8.0 / API 26).

## Letak File Penting dalam Source Code
* **Model Machine Learning:** `app/src/main/assets/model_prediksi_retail_xgb.onnx`
* **Arsip Model Joblib (Part 2):** `app/src/main/assets/model_prediksi_retail_xgb.joblib`
* **Engine Prediksi (ONNX Runtime):** `app/src/main/java/.../RetailPredictor.kt`
* **Tampilan Antarmuka (UI):** `app/src/main/java/.../MainActivity.kt`
