package com.jeiel85.ppodeuk.shop

import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.libraries.ads.mobile.sdk.MobileAds
import com.google.android.libraries.ads.mobile.sdk.banner.AdSize
import com.google.android.libraries.ads.mobile.sdk.banner.AdView
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAd
import com.google.android.libraries.ads.mobile.sdk.banner.BannerAdRequest
import com.google.android.libraries.ads.mobile.sdk.common.AdLoadCallback
import com.google.android.libraries.ads.mobile.sdk.common.AdRequest
import com.google.android.libraries.ads.mobile.sdk.common.FullScreenContentError
import com.google.android.libraries.ads.mobile.sdk.common.LoadAdError
import com.google.android.libraries.ads.mobile.sdk.initialization.InitializationConfig
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAd
import com.google.android.libraries.ads.mobile.sdk.interstitial.InterstitialAdEventCallback
import com.jeiel85.ppodeuk.core.Breaks
import kotlin.concurrent.thread

/**
 * Google's sample ids: they serve test ads only, to anyone, and earn nothing. The game has no AdMob app of its own yet;
 * when it has, its ids go here (and the consent that Europe asks for has to be asked before the first ad: see BACKLOG.md).
 */
private const val ADS_APP = "ca-app-pub-3940256099942544~3347511713"
private const val ADS_BANNER = "ca-app-pub-3940256099942544/9214589741"
private const val ADS_BETWEEN = "ca-app-pub-3940256099942544/1033173712"

/** The ads, as the screens know them: a band on the menu, and a full-screen one between two games now and then. There are none once they are bought off. */
interface Ads {
    /** Whether there are ads at all now. */
    val on: Boolean
    /** A band for the foot of a menu screen. While there are ads it keeps its room from the start, so that nothing on the screen moves when an ad comes; it is nothing at all when there are none. */
    @Composable fun Banner(modifier: Modifier)
    /** A game was played to its end. */
    fun finished()
    /** Between two games: shows a full-screen ad if one is due and ready, and calls `then` when it is closed (at once if none is shown). */
    fun between(then: () -> Unit)
}

/** No ads: where they cannot be (the previews). */
object NoAds : Ads {
    override val on = false
    @Composable override fun Banner(modifier: Modifier) {}
    override fun finished() {}
    override fun between(then: () -> Unit) = then()
}

/**
 * Google's ads. Nothing of it is started while the ads are bought off (`free`). `tell`, if given, is told what happens ("ads ready", "ads between loaded", "ads between none 3", "ads between shown",
 * "ads between closed", "ads banner loaded", "ads banner none 3").
 */
class PlayAds(private val activity: Activity, private val free: () -> Boolean, private val breaks: Breaks, private val tell: ((String) -> Unit)? = null) : Ads {
    private val main = Handler(Looper.getMainLooper())
    private var started = false
    private var ready by mutableStateOf(false)
    private var next: InterstitialAd? = null
    private var loading = false

    override val on get() = !free()

    init { start() }

    /** Starts the ads, once, and off the main thread as their maker asks. */
    private fun start() {
        if (started || free()) return
        started = true
        thread(name = "ads") {
            MobileAds.initialize(activity.applicationContext, InitializationConfig.Builder(ADS_APP).build())
            main.post { ready = true; tell?.invoke("ads ready"); load() }
        }
    }

    /** Gets the next full-screen ad ready, unless one is. (The ads' answers come on threads of their own: each is taken to the main thread.) */
    private fun load() {
        if (!ready || next != null || loading || free()) return
        loading = true
        InterstitialAd.load(AdRequest.Builder(ADS_BETWEEN).build(), object : AdLoadCallback<InterstitialAd> {
            override fun onAdLoaded(ad: InterstitialAd) { main.post { next = ad; loading = false; tell?.invoke("ads between loaded") } }
            override fun onAdFailedToLoad(adError: LoadAdError) { main.post { loading = false; tell?.invoke("ads between none ${adError.code}") } }
        })
    }

    override fun finished() { breaks.finished(); start(); load() }

    override fun between(then: () -> Unit) {
        val ad = next; val now = SystemClock.elapsedRealtime() / 1000
        if (free() || ad == null || !breaks.due(now)) { then(); return }
        next = null; breaks.shown(now)
        var gone = false
        fun on() { main.post { if (!gone) { gone = true; tell?.invoke("ads between closed"); then(); load() } } }
        ad.adEventCallback = object : InterstitialAdEventCallback {
            override fun onAdShowedFullScreenContent() { tell?.invoke("ads between shown") }
            override fun onAdDismissedFullScreenContent() = on()
            override fun onAdFailedToShowFullScreenContent(fullScreenContentError: FullScreenContentError) = on()
        }
        ad.show(activity)
    }

    @Composable
    override fun Banner(modifier: Modifier) {
        if (!on) return
        LaunchedEffect(Unit) { start() }
        // (As wide as the screen: a turned screen gets a new one.)
        val width = LocalConfiguration.current.screenWidthDp
        val size = remember(width) { AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(activity, width) }
        val high = with(LocalDensity.current) { size.getHeightInPixels(activity).toDp() }
        Box(modifier.fillMaxWidth().height(high), contentAlignment = Alignment.Center) { if (ready) Band(size) }
    }

    @Composable
    private fun Band(size: AdSize) {
        val view = remember(size) { AdView(activity) }
        LaunchedEffect(view) {
            view.loadAd(BannerAdRequest.Builder(ADS_BANNER, size).build(), object : AdLoadCallback<BannerAd> {
                override fun onAdLoaded(ad: BannerAd) { tell?.invoke("ads banner loaded") }
                override fun onAdFailedToLoad(adError: LoadAdError) { tell?.invoke("ads banner none ${adError.code}") }
            })
        }
        DisposableEffect(view) { onDispose { view.destroy() } }
        AndroidView({ view }, Modifier.wrapContentSize())
    }
}
