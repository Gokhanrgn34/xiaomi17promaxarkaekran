package com.gokhan.arkaekran.android

import android.app.Activity
import android.os.Bundle
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.Toast

/**
 * Ön ekranı simsiyah ve en düşük parlaklıkta tutar (OLED'de pikseller söner); telefon açık
 * kaldığı için arka ekran kullanılmaya devam eder. Çift dokunuşla çıkılır.
 */
class BlackActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val view = View(this)
        view.setBackgroundColor(0xFF000000.toInt())
        setContentView(view)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.apply { screenBrightness = 0f }
        window.setDecorFitsSystemWindows(false)
        window.insetsController?.hide(WindowInsets.Type.systemBars())
        val gestures = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDown(e: MotionEvent) = true
            override fun onDoubleTap(e: MotionEvent): Boolean {
                finish()
                return true
            }
        })
        view.setOnTouchListener { _, e -> gestures.onTouchEvent(e) }
        Toast.makeText(this, "Ön ekran karartıldı. Çıkmak için çift dokun.", Toast.LENGTH_SHORT).show()
    }
}
