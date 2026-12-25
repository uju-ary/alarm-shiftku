package com.ujuary.AlarmShiftku

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback

object AdMobManager {
    private const val TAG = "AdMobManager"
    private const val INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-8038560511623382/1125174438"
    private const val MIN_INTERVAL_MS = 45_000L // Jeda minimal 45 detik agar patuh kebijakan AdMob

    private var interstitialAd: InterstitialAd? = null
    private var isLoading = false
    private var lastShownTimeMs = 0L
    var lastLoadStatus: String = "Menunggu inisialisasi..."
        private set

    fun initialize(context: Context) {
        val appContext = context.applicationContext
        MobileAds.initialize(appContext) {
            preloadInterstitial(appContext)
        }
    }

    fun preloadInterstitial(context: Context) {
        if (isLoading || interstitialAd != null) return
        val appContext = context.applicationContext
        isLoading = true
        lastLoadStatus = "Memuat iklan dari server AdMob..."
        val adRequest = AdRequest.Builder().build()

        InterstitialAd.load(
            appContext,
            INTERSTITIAL_AD_UNIT_ID,
            adRequest,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    interstitialAd = ad
                    isLoading = false
                    lastLoadStatus = "Iklan siap tampil"
                    Log.d(TAG, "Interstitial loaded")
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    interstitialAd = null
                    isLoading = false
                    lastLoadStatus = "Belum terisi (Kode ${error.code}): ${error.message}"
                    Log.w(TAG, "Interstitial failed: ${error.code} - ${error.message}")
                }
            }
        )
    }

    fun showInterstitialThen(context: Context, onProceed: () -> Unit) {
        val activity = context.findActivity()
        val ad = interstitialAd
        val now = System.currentTimeMillis()

        if (activity == null || ad == null || (now - lastShownTimeMs) < MIN_INTERVAL_MS) {
            if (ad == null) preloadInterstitial(context)
            onProceed()
            return
        }

        interstitialAd = null
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                lastShownTimeMs = System.currentTimeMillis()
                preloadInterstitial(activity)
                onProceed()
            }

            override fun onAdFailedToShowFullScreenContent(adError: AdError) {
                lastLoadStatus = "Gagal tampil (Kode ${adError.code}): ${adError.message}"
                preloadInterstitial(activity)
                onProceed()
            }
        }
        ad.show(activity)
    }

    private tailrec fun Context.findActivity(): Activity? = when (this) {
        is Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
