package com.gokhan.arkaekran.android

import android.app.Activity
import android.os.Bundle
import android.view.Display
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.VideoView
import com.gokhan.arkaekran.core.Panel
import com.gokhan.arkaekran.core.getInt
import java.io.File
import java.lang.ref.WeakReference

/** Arka ekrandaki tek penceremiz. */
open class RearActivity : Activity() {
    protected open val isRear get() = (display?.displayId ?: Display.DEFAULT_DISPLAY) != Display.DEFAULT_DISPLAY
    protected open val simulate get() = false

    private val app get() = application as App
    private lateinit var root: FrameLayout
    private lateinit var view: PanelView
    private var video: VideoView? = null
    private var videoFile: File? = null
    private var visible = false
    private var appliedBrightness = -1
    private var keptOn = false

    /** Pencere gerçekten arka ekranda mı (ön ekrandan taşınmış olabilir). */
    val onRear get() = isRear
    val showing get() = visible

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        view = PanelView(this, app.deck, simulate)
        view.onVideo = { file -> view.post { showVideo(file) } }
        root = FrameLayout(this)
        root.addView(view)
        setContentView(root)
        window.setDecorFitsSystemWindows(false)
        window.insetsController?.hide(WindowInsets.Type.systemBars())
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
    }

    private fun showVideo(file: File?) {
        applyWindow()
        if (file == videoFile) return
        videoFile = file
        video?.let { it.stopPlayback(); root.removeView(it) }
        video = null
        if (file == null || root.width == 0) return
        val player = VideoView(this)
        val scale = minOf(root.width / Panel.W, root.height / Panel.H)
        val full = app.env.getInt("tam", 1) == 1
        val left = if (full) 0f else Panel.pageX(app.env)
        val width = if (full) Panel.W else 640f
        // Alttaki düğmeler görünür kalsın diye video çubuğun üstünde biter.
        val params = FrameLayout.LayoutParams((width * scale).toInt(), (500 * scale).toInt(), Gravity.TOP or Gravity.START)
        params.leftMargin = ((root.width - Panel.W * scale) / 2 + left * scale).toInt()
        params.topMargin = ((root.height - Panel.H * scale) / 2).toInt()
        player.setVideoPath(file.path)
        player.setOnPreparedListener { media ->
            media.isLooping = true
            if (app.env.getInt("slayt.ses", 0) != 1) media.setVolume(0f, 0f)
            player.start()
        }
        player.setZOrderMediaOverlay(true)
        player.isClickable = false
        root.addView(player, params)
        video = player
    }

    /** Parlaklık ve "ekran açık kalsın" ayarlarını pencereye uygular. */
    private fun applyWindow() {
        val brightness = if (Rear.sleeping && !simulate) 1 else app.env.getInt("parlaklik", 100).coerceIn(10, 100)
        if (brightness != appliedBrightness) {
            appliedBrightness = brightness
            window.attributes = window.attributes.apply {
                screenBrightness = if (brightness >= 100) -1f else brightness / 100f
            }
        }
        val keep = app.env.get("acik", "0") == "1" && !Rear.sleeping
        if (keep != keptOn) {
            keptOn = keep
            if (keep) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    fun refresh() = runOnUiThread {
        applyWindow()
        view.invalidate()
    }

    override fun onStart() {
        super.onStart()
        visible = true
        if (this !is PreviewActivity) {
            current = WeakReference(this)
            cameraOpen = false
        }
        applyWindow()
        app.deck.start(app.env)
        view.invalidate()
    }

    override fun onStop() {
        visible = false
        showVideo(null)
        view.release()
        // Önizleme kapanırken arka ekrandaki sayfa durdurulmaz.
        if (this !is PreviewActivity || current?.get()?.showing != true) app.deck.stop(app.env)
        super.onStop()
    }

    override fun onDestroy() {
        if (current?.get() === this) current = null
        super.onDestroy()
    }

    companion object {
        /** Arka ekranda yaşayan pencere (varsa). */
        var current: WeakReference<RearActivity>? = null
        /** Kamera üstümüzdeyken pencereyi öne çekme. */
        var cameraOpen = false
    }
}

/** Telefonun ön ekranında, kameralarıyla birlikte arka ekran benzetimi. */
class PreviewActivity : RearActivity() {
    override val isRear get() = false
    override val simulate get() = true
}
