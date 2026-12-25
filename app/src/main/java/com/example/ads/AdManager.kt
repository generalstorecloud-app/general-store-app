package com.example.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Manages Google AdMob using official Google TEST ad unit IDs exclusively.
 * Ads never block offline operations or active POS billing/payment flows.
 */
object AdManager {
    // Official Google AdMob Test Unit IDs
    const val TEST_BANNER_ID = "ca-app-pub-3940256099942544/6300978111"
    const val TEST_INTERSTITIAL_ID = "ca-app-pub-3940256099942544/1033173712"

    private val initializing = AtomicBoolean(false)
    private val pendingCallbacks = mutableListOf<() -> Unit>()
    @Volatile
    private var initialized = false
    private var interstitialAd: InterstitialAd? = null
    private var lastInterstitialShownAt = 0L
    private const val COOLDOWN_MS = 180_000L // max once per 3 minutes

    fun initialize(context: Context, onReady: (() -> Unit)? = null) {
        if (initialized) {
            onReady?.invoke()
            return
        }
        if (onReady != null) {
            synchronized(pendingCallbacks) {
                if (initialized) {
                    onReady.invoke()
                    return
                }
                pendingCallbacks.add(onReady)
            }
        }
        if (!initializing.compareAndSet(false, true)) return
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                MobileAds.initialize(appContext) {
                    initialized = true
                    Log.d("AdManager", "MobileAds initialized")
                    drainPendingCallbacks()
                }
            } catch (e: Exception) {
                initializing.set(false)
                Log.w("AdManager", "MobileAds init skipped (offline?): ${e.message}")
                drainPendingCallbacks()
            }
        }
    }

    private fun drainPendingCallbacks() {
        val callbacks = synchronized(pendingCallbacks) {
            pendingCallbacks.toList().also { pendingCallbacks.clear() }
        }
        if (callbacks.isEmpty()) return
        CoroutineScope(Dispatchers.Main).launch {
            callbacks.forEach { it() }
        }
    }

    fun isInitialized(): Boolean = initialized

    fun preloadInterstitial(context: Context) {
        if (!initialized) {
            initialize(context) { preloadInterstitial(context) }
            return
        }
        try {
            InterstitialAd.load(
                context.applicationContext,
                TEST_INTERSTITIAL_ID,
                AdRequest.Builder().build(),
                object : InterstitialAdLoadCallback() {
                    override fun onAdLoaded(ad: InterstitialAd) {
                        interstitialAd = ad
                    }
                    override fun onAdFailedToLoad(error: LoadAdError) {
                        interstitialAd = null
                        Log.d("AdManager", "Interstitial unavailable: ${error.message}")
                    }
                }
            )
        } catch (_: Exception) {
            interstitialAd = null
        }
    }

    fun showInterstitialIfReady(activity: Activity) {
        val now = System.currentTimeMillis()
        if (now - lastInterstitialShownAt < COOLDOWN_MS) return
        val ad = interstitialAd ?: return
        lastInterstitialShownAt = now
        interstitialAd = null
        try {
            ad.show(activity)
            preloadInterstitial(activity)
        } catch (_: Exception) {
            // Never interrupt user flow on ad errors
        }
    }
}

@Composable
fun AdBannerSlot(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var sdkReady by remember { mutableStateOf(AdManager.isInitialized()) }

    LaunchedEffect(context) {
        if (!sdkReady) {
            AdManager.initialize(context) {
                sdkReady = true
            }
        }
    }

    if (!sdkReady) return

    AndroidView(
        modifier = modifier.fillMaxWidth(),
        factory = { ctx ->
            AdView(ctx).apply {
                setAdSize(AdSize.BANNER)
                adUnitId = AdManager.TEST_BANNER_ID
                try {
                    loadAd(AdRequest.Builder().build())
                } catch (_: Exception) {
                    // Fail silently when offline
                }
            }
        },
        onRelease = { adView ->
            try {
                adView.destroy()
            } catch (_: Exception) {
                // Ignore WebView teardown errors
            }
        }
    )
}
