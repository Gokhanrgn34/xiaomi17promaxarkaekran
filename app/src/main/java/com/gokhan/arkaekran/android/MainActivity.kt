package com.gokhan.arkaekran.android

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.gokhan.arkaekran.core.Col
import com.gokhan.arkaekran.core.EmojiShow
import com.gokhan.arkaekran.core.Led
import com.gokhan.arkaekran.core.LedLights
import com.gokhan.arkaekran.core.TRANSITIONS
import com.gokhan.arkaekran.core.getInt
import com.gokhan.arkaekran.core.putInt
import rikka.shizuku.Shizuku

/** Telefondaki ayar ekranı. */
class MainActivity : Activity() {
    private val app get() = application as App
    private lateinit var status: TextView
    private val permissionResult = Shizuku.OnRequestPermissionResultListener { _, _ -> refresh() }
    private val binderArrived = Shizuku.OnBinderReceivedListener { refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(12), dp(20), dp(32))
        }
        val scroll = ScrollView(this).apply { addView(column) }
        scroll.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setContentView(scroll)

        column.title("Arka Ekran", 28f)
        status = column.title("", 15f)
        column.button("1) Shizuku izni ver") { askShizuku() }
        column.button("2) Arka ekrana gönder") {
            if (!Rear.ready()) toast("Önce Shizuku'yu başlatıp izin ver")
            else {
                KeeperService.start(this)
                Rear.show(this)
            }
        }
        column.button("Durdur (Xiaomi ekranına dön)") { KeeperService.stop(this) }
        column.button("Bu ekranda dene") { startActivity(Intent(this, PreviewActivity::class.java)) }

        column.title("İzinler (isteğe bağlı)", 20f)
        column.button("Bildirim ve müzik erişimi") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        column.button("Konum (hız), adım ve durum bildirimi") {
            requestPermissions(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
                    Manifest.permission.ACTIVITY_RECOGNITION, Manifest.permission.POST_NOTIFICATIONS,
                ), 2,
            )
        }
        column.button("Arka planda kapanmasın (uygulama ayarları)") {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }

        column.title("LED ve animasyonlar", 20f)
        column.field("LED yazıların (birden fazlaysa | ile ayır, emoji olur)", "led.yazi", "MERHABA ✨")
        column.choice("Yazı efekti", "led.efekt", 0, Led.EFFECTS)
        column.choice("Yazı rengi", "led.renk", 9, Led.COLORS)
        column.choice("Yazı stili", "led.stil", 1, Led.STYLES)
        column.choice("Yazı hızı", "led.hiz", 2, listOf("1 (yavaş)", "2", "3", "4", "5 (hızlı)"))
        column.choice("Gösterilecek mesaj", "led.mesaj", 0) { Led.messages(app.env) }
        column.choice("Işık deseni", "isik.desen", 0, LedLights.NAMES)
        column.choice("Emoji grubu", "emoji.grup", 0, EmojiShow.GROUPS.map { it.first })
        column.choice("Emoji animasyonu", "emoji.anim", 0, EmojiShow.ANIMS)
        column.choice("Sayfa geçiş animasyonu", "gecis", 1, TRANSITIONS)
        val seconds = listOf(0, 5, 10, 20, 30, 60)
        column.button("Otomatik gösteri (sayfaları sırayla gez)") {
            val labels = seconds.map { if (it == 0) "Kapalı" else "$it saniyede bir" }.toTypedArray()
            AlertDialog.Builder(this).setTitle("Otomatik gösteri")
                .setItems(labels) { _, i -> app.env.putInt("oto", seconds[i]) }.show()
        }
        for ((label, id) in listOf("LED yazıyı göster" to "led", "Işık efektlerini göster" to "isiklar", "Emojileri göster" to "emoji", "Piksel animasyonları göster" to "piksel")) {
            column.button("▶ $label") {
                app.deck.open(app.deck.pages.first { it.id == id }, app.env)
                toast("Seçildi. Arka ekran açık değilse “Arka ekrana gönder”e bas.")
            }
        }

        column.title("Görünüm", 20f)
        val colors = arrayOf("Turuncu", "Mavi", "Yeşil", "Mor", "Pembe", "Camgöbeği", "Sarı", "Beyaz")
        lateinit var color: Button
        fun colorIndex() = (app.env.get("renk", "0").toIntOrNull() ?: 0).mod(colors.size)
        color = column.button("") {
            app.env.put("renk", ((colorIndex() + 1) % colors.size).toString())
            color.text = "Tema rengi: ${colors[colorIndex()]}"
            color.setTextColor(Col.ACCENTS[colorIndex()])
        }
        color.text = "Tema rengi: ${colors[colorIndex()]}"
        color.setTextColor(Col.ACCENTS[colorIndex()])
        column.button("Fotoğraf çerçevesi için fotoğraf seç") {
            startActivityForResult(
                Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), 3,
            )
        }
        column.field("Kayan yazı", "tabela.yazi", "Merhaba! 👋")
        column.field("İsim kartı: ad", "kart.ad", "Gökhan")
        column.field("İsim kartı: alt yazı", "kart.alt", "Telefondan düzenle")
        column.field("Çarkıfelek seçenekleri (virgülle)", "cark.secenek", "Evet,Hayır,Belki,Sonra,Kesinlikle,Asla")
        column.field("Kamera boşluğu (0-400, varsayılan 296)", "kamera.pay", "296")

        column.title("Davranış", 20f)
        column.toggle("Arka ekran hep açık kalsın (pil harcar)", "acik", "0")
        column.toggle("Kilitliyken bildirim içeriğini gizle", "gizle", "1")
        column.toggle("Titreşim", "titresim", "1")
        column.toggle("Kameralar sağ tarafta (görüntü ters yerdeyse)", "kamera.sag", "0")

        column.title("Sayfalar (${app.deck.pages.size})", 20f)
        for ((category, pages) in app.deck.pages.groupBy { it.category }) {
            column.title(category, 16f)
            for (page in pages) {
                val box = CheckBox(this)
                box.text = page.title
                box.isChecked = page.id !in off()
                box.setOnCheckedChangeListener { _, checked ->
                    val set = off().toMutableSet()
                    if (checked) set.remove(page.id) else set.add(page.id)
                    app.env.put("kapali", set.joinToString(","))
                }
                column.addView(box)
            }
        }

        Shizuku.addRequestPermissionResultListener(permissionResult)
        Shizuku.addBinderReceivedListenerSticky(binderArrived)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionResult)
        Shizuku.removeBinderReceivedListener(binderArrived)
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        val uri = data?.data ?: return
        if (requestCode != 3 || resultCode != RESULT_OK) return
        val ok = runCatching {
            contentResolver.openInputStream(uri)!!.use { input ->
                CanvasPainter.photoFile(this).outputStream().use { input.copyTo(it) }
            }
        }.isSuccess
        toast(if (ok) "Fotoğraf kaydedildi" else "Fotoğraf okunamadı")
    }

    private fun off() = app.env.get("kapali", "").split(',').filter { it.isNotEmpty() }.toSet()

    private fun askShizuku() {
        val running = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!running) toast("Shizuku uygulamasını kurup başlat, sonra tekrar dene")
        else if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) Shizuku.requestPermission(1)
        else toast("İzin zaten verilmiş")
        refresh()
    }

    private fun refresh() {
        val running = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        status.text = when {
            Rear.ready() -> "✅ Shizuku hazır"
            running -> "⚠️ Shizuku çalışıyor, izin ver"
            else -> "❌ Shizuku çalışmıyor (arka ekran için gerekli)"
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    private fun LinearLayout.title(text: String, size: Float): TextView {
        val view = TextView(context)
        view.text = text
        view.textSize = size
        view.setPadding(0, dp(14), 0, dp(6))
        addView(view)
        return view
    }

    private fun LinearLayout.button(text: String, action: (View) -> Unit): Button {
        val view = Button(context)
        view.text = text
        view.isAllCaps = false
        view.setOnClickListener(action)
        addView(view, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
        return view
    }

    private fun LinearLayout.choice(label: String, key: String, def: Int, options: List<String>) =
        choice(label, key, def) { options }

    /** Dokununca bütün seçenekleri listeleyen düğme. */
    private fun LinearLayout.choice(label: String, key: String, def: Int, options: () -> List<String>) {
        lateinit var button: Button
        fun update() {
            val list = options()
            button.text = "$label: ${list[app.env.getInt(key, def).mod(list.size)]}"
        }
        button = button("") {
            AlertDialog.Builder(context).setTitle(label)
                .setItems(options().toTypedArray()) { _, i -> app.env.putInt(key, i); update() }
                .show()
        }
        update()
    }

    private fun LinearLayout.field(label: String, key: String, def: String) {
        title(label, 13f)
        val edit = EditText(context)
        edit.setText(app.env.get(key, def))
        edit.maxLines = 1
        edit.setSingleLine()
        edit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable) = app.env.put(key, s.toString())
        })
        addView(edit, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }

    private fun LinearLayout.toggle(label: String, key: String, def: String) {
        val view = Switch(context)
        view.text = label
        view.isChecked = app.env.get(key, def) == "1"
        view.setPadding(0, dp(10), 0, dp(10))
        view.setOnCheckedChangeListener { _, checked -> app.env.put(key, if (checked) "1" else "0") }
        addView(view, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
    }
}
