package com.jeiel85.ppodeuk

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import com.badlogic.gdx.backends.android.AndroidApplication
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration
import com.jeiel85.ppodeuk.core.Breaks
import com.jeiel85.ppodeuk.shop.Counter
import com.jeiel85.ppodeuk.shop.PlayAds
import com.jeiel85.ppodeuk.shop.PlayShop
import com.jeiel85.ppodeuk.view.Game
import com.jeiel85.ppodeuk.view.Host
import com.jeiel85.ppodeuk.view.Trade

class MainActivity : AndroidApplication(), Host {
    private val kept by lazy { getSharedPreferences("yard", Context.MODE_PRIVATE) }
    private val vibrator by lazy { if (Build.VERSION.SDK_INT >= 31) getSystemService(VibratorManager::class.java).defaultVibrator else @Suppress("DEPRECATION") (getSystemService(Context.VIBRATOR_SERVICE) as Vibrator) }
    private lateinit var shop: PlayShop
    private var asked = false
    override lateinit var trade: Trade; private set
    override val version by lazy { packageManager.getPackageInfo(packageName, 0).versionName.orEmpty() }
    /** Whether what happens is written to the log (tag "ppodeuk"), for tools/play.py: the game is one picture, and the script has to know what is on it. */
    private val talks by lazy { applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0 }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val tell: ((String) -> Unit)? = if (talks) ::tell else null
        shop = PlayShop(this, getSharedPreferences("play", Context.MODE_PRIVATE), tell)
        // (A debug build can be started with a seed for its runs: --ei seed N, with the skilled bot scrubbing: --ez auto true, and with a full-screen ad due after the very first run: --ez eager true.)
        trade = Counter(this, shop, PlayAds(this, { shop.free }, if (talks && intent.getBooleanExtra("eager", false)) Breaks(1, 0) else Breaks(), tell))
        initialize(Game(this).also { if (talks) { it.seed = intent.getIntExtra("seed", 0); it.auto = intent.getBooleanExtra("auto", false) } }, AndroidApplicationConfiguration().apply { useImmersiveMode = true; renderUnderCutout = true; useAccelerometer = false; useCompass = false; numSamples = 0; maxSimultaneousSounds = 28 })
    }
    // (Coming back, Play is asked again what is owned: a purchase may have been made, or given back, meanwhile.)
    override fun onResume() { super.onResume(); if (asked) shop.ask(); asked = true }
    override fun onDestroy() { shop.close(); super.onDestroy() }

    override fun read(name: String) = kept.getString(name, "").orEmpty()
    override fun write(name: String, value: String) { kept.edit().putString(name, value).apply() }
    override fun open(url: String) { runOnUiThread { try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (e: ActivityNotFoundException) { Log.w("ppodeuk", "nothing here opens $url", e) } } }
    override fun knock(ms: Int, strength: Float) { if (vibrator.hasVibrator()) vibrator.vibrate(VibrationEffect.createOneShot(ms.toLong(), (strength * 255).toInt().coerceIn(1, 255))) }
    override fun leave() { runOnUiThread { moveTaskToBack(true) } }
    override val heard get() = talks
    override fun tell(words: String) { if (talks) Log.d("ppodeuk", words) }
}
