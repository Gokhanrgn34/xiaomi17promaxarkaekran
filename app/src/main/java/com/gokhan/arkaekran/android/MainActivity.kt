package com.gokhan.arkaekran.android

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.StatusBarManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.provider.Settings
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.gokhan.arkaekran.R
import com.gokhan.arkaekran.core.CONTROL_MODES
import com.gokhan.arkaekran.core.Charge
import com.gokhan.arkaekran.core.CallScreen
import com.gokhan.arkaekran.core.Col
import com.gokhan.arkaekran.core.Deck
import com.gokhan.arkaekran.core.EmojiShow
import com.gokhan.arkaekran.core.FONTS
import com.gokhan.arkaekran.core.LENS_STYLES
import com.gokhan.arkaekran.core.Led
import com.gokhan.arkaekran.core.LedLights
import com.gokhan.arkaekran.core.LedStudio
import com.gokhan.arkaekran.core.MusicShow
import com.gokhan.arkaekran.core.TRANSITIONS
import com.gokhan.arkaekran.core.allPages
import com.gokhan.arkaekran.core.getInt
import com.gokhan.arkaekran.core.putInt
import rikka.shizuku.Shizuku

/** Telefondaki ayar ekranı: ana sayfada kategoriler, her kategorinin kendi sayfası. */
class MainActivity : Activity() {
    private val app get() = application as App
    private val env get() = app.env
    private lateinit var column: LinearLayout
    private lateinit var scroll: ScrollView
    private var status: TextView? = null
    private var section: String? = null
    private val permissionResult = Shizuku.OnRequestPermissionResultListener { _, _ -> refresh() }
    private val binderArrived = Shizuku.OnBinderReceivedListener { refresh() }

    private val sections = listOf(
        "ekran" to "🖥  Ekran ve düzen", "led" to "✨  LED yazı ve efektler", "rutin" to "🔁  Rutin ve otomatik gösteri",
        "guc" to "⏱  Açılma, kapanma, süreler", "sarj" to "🔋  Şarj animasyonları", "bildirim" to "🔔  Bildirim ve arama",
        "medya" to "🖼  Medya, müzik, hava", "kartim" to "🪪  Kartım: QR ve acil bilgi", "uygulama" to "📱  Uygulama yansıtma ve kısayollar", "ozel" to "🛠  Spor, kendi saatim, emojim, kutularım",
        "sayfalar" to "🧩  Sayfalar (aç / kapat)", "istatistik" to "📊  İstatistik, izinler, hakkında",
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(10), dp(18), dp(40))
        }
        scroll = ScrollView(this).apply {
            setBackgroundColor(0xFF000000.toInt())
            addView(column)
        }
        scroll.setOnApplyWindowInsetsListener { v, insets ->
            val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        setContentView(scroll)
        Shizuku.addRequestPermissionResultListener(permissionResult)
        Shizuku.addBinderReceivedListenerSticky(binderArrived)
        show(savedInstanceState?.getString("bolum"))
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("bolum", section)
    }

    override fun onResume() {
        super.onResume()
        Library.forgetGallery()
        refresh()
    }

    override fun onDestroy() {
        simulation?.stop(env)
        Shizuku.removeRequestPermissionResultListener(permissionResult)
        Shizuku.removeBinderReceivedListener(binderArrived)
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (section != null) show(null) else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    private fun show(name: String?) {
        section = name
        status = null
        column.removeAllViews()
        scroll.scrollTo(0, 0)
        if (name == null) home() else {
            column.button("‹  Ana sayfa") { show(null) }
            column.title(sections.first { it.first == name }.second, 22f)
            when (name) {
                "ekran" -> screenSection()
                "led" -> ledSection()
                "ozel" -> customSection()
                "rutin" -> routineSection()
                "guc" -> powerSection()
                "sarj" -> chargeSection()
                "bildirim" -> notificationSection()
                "medya" -> mediaSection()
                "kartim" -> cardSection()
                "uygulama" -> appsSection()
                "sayfalar" -> pagesSection()
                "istatistik" -> statsSection()
            }
        }
        refresh()
    }

    private var simulation: Deck? = null

    /** Ana sayfadaki canlı arka ekran benzetimi: dokunulur, kaydırılır, sayfa seçilir. */
    private fun simulator() {
        simulation?.stop(env)
        val deck = Deck(allPages(), persist = false)
        deck.start(env)
        simulation = deck
        column.title("Arka ekran benzetimi — dokun, kaydır, dene", 13f)
        val view = PanelView(this, deck, true)
        val width = resources.displayMetrics.widthPixels - dp(36)
        column.add(view, width * 596 / 976)
        val row = LinearLayout(this)
        fun small(label: String, weight: Float, action: () -> Unit) {
            val b = Button(this)
            b.text = label
            b.isAllCaps = false
            b.textSize = 14f
            b.setTextColor(0xFFF5F5F7.toInt())
            b.background = rounded(Col.DARK)
            b.stateListAnimator = null
            b.setOnClickListener { action(); view.invalidate() }
            row.addView(b, LinearLayout.LayoutParams(0, WRAP_CONTENT, weight).apply { marginEnd = dp(6) })
        }
        small("‹", 1f) { deck.step(-1, env) }
        small("Sayfa seç", 2.4f) {
            val categories = deck.pages.groupBy { it.category }
            AlertDialog.Builder(this).setTitle("Kategori").setItems(categories.keys.toTypedArray()) { _, c ->
                val pages = categories.values.toList()[c]
                AlertDialog.Builder(this).setTitle(categories.keys.toList()[c])
                    .setItems(pages.map { it.title }.toTypedArray()) { _, i -> deck.open(pages[i], env); view.invalidate() }.show()
            }.show()
        }
        small("›", 1f) { deck.step(1, env) }
        column.add(row)
    }

    private fun profileDialog() {
        val names = env.profiles()
        val items = (names.map { it } + "＋ Şu anki ayarları yeni profil olarak kaydet").toTypedArray()
        AlertDialog.Builder(this).setTitle("Ayar profilleri").setItems(items) { _, i ->
            if (i == names.size) {
                val edit = EditText(this); edit.hint = "Profil adı (ör. Gece)"
                AlertDialog.Builder(this).setTitle("Yeni profil").setView(edit).setPositiveButton("Kaydet") { _, _ ->
                    val n = edit.text.toString().trim().replace(".", " ")
                    if (n.isNotEmpty()) { env.saveProfile(n); toast("“$n” kaydedildi") }
                }.setNegativeButton("Vazgeç", null).show()
            } else {
                val n = names[i]
                AlertDialog.Builder(this).setTitle(n).setItems(arrayOf("Bu profili yükle", "Şu anki ayarlarla üzerine yaz", "Sil")) { _, a ->
                    when (a) {
                        0 -> { val c = env.loadProfile(n); toast(if (c >= 0) "“$n” yüklendi, ayar ekranı yenilendi" else "Profil okunamadı"); recreate() }
                        1 -> { env.saveProfile(n); toast("“$n” güncellendi") }
                        else -> { env.deleteProfile(n); toast("“$n” silindi") }
                    }
                }.show()
            }
        }.show()
    }

    private fun home() {
        column.title("Arka Ekran", 30f).setTypeface(null, Typeface.BOLD)
        column.title("Bu uygulama Gökhan Ergün tarafından yapılmıştır", 14f).setTextColor(env.accent)
        status = column.title("", 15f)
        simulator()
        column.button("▶  Arka ekrana gönder", env.accent) {
            if (!Rear.ready()) askShizuku() else {
                // Benzetimde şu an görünen sayfa arka ekrana gitsin.
                simulation?.page?.let { shown ->
                    env.put("sayfa", shown.id)
                    app.deck.find(shown.id)?.let { app.deck.open(it, env) }
                }
                KeeperService.start(this)
                if (env.getInt("ekran.gecikme", 0) > 0) toast("${env.getInt("ekran.gecikme", 0)} saniye sonra açılacak")
            }
        }
        column.button("■  Durdur (Xiaomi ekranına dön)") { KeeperService.stop(this) }
        column.button("👁  Bu ekranda dene (birebir benzetim)") { startActivity(Intent(this, PreviewActivity::class.java)) }
        column.button("Shizuku izni ver") { askShizuku() }
        column.title("Ayarlar", 18f)
        for ((id, label) in sections) column.button(label) { show(id) }
        column.title("Ayar profilleri", 18f)
        column.title("Bütün ayarlarını (saat, süs, renk, sayfa düzeni) bir isimle kaydet, sonra tek dokunuşla geri getir. Örnek: Gündüz, Gece, Araba.", 13f)
        column.button("Profilleri aç") { profileDialog() }
        column.title("Yedek", 18f)
        column.title("Güncelleme ayarları silmez. Yine de telefonu değiştirirsen ya da uygulamayı kaldırıp kurarsan ayarlarını buradan geri yükleyebilirsin. (Eklediğin resim ve videolar yedeğe girmez.)", 13f)
        column.button("Ayarları dosyaya kaydet (yedekle)") {
            startActivityForResult(
                Intent(Intent.ACTION_CREATE_DOCUMENT).setType("application/json").addCategory(Intent.CATEGORY_OPENABLE)
                    .putExtra(Intent.EXTRA_TITLE, "ArkaEkran-ayarlar.json"),
                BACKUP,
            )
        }
        column.button("Ayarları dosyadan geri yükle") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE), RESTORE)
        }
    }

    private fun screenSection() {
        column.preview("dijital")
        column.toggle("Tam ekran (efektler kameraların çevresini de doldurur)", "tam", "1")
        column.choice("Arka ekran kontrolü", "kontrol", 0, CONTROL_MODES)
        column.slider("Düğmeler kaç saniyede gizlensin", "buton.sure", 4, 2, 15, "sn")
        column.title("Kaydırma: sağ-sol sayfa, yukarı menü, aşağı kontrol paneli. Kamera bölgesine basılı tutmak menüyü açar.", 13f)
        column.slider("Arka ekran parlaklığı", "parlaklik", 100, 10, 100, "%")
        column.toggle("Otomatik parlaklık (ortam ışığına göre, elle ayarın yerine geçer)", "parlaklik.oto", "0")
        column.title("Parlaklık, arka ekranda açtığın uygulamalara da uygulanır (ekran karartılarak). Otomatik için “Arka ekrana gönder” açık olmalı.", 13f)
        column.title("Pil tasarrufu", 17f)
        column.choice("Pil tasarruf modu", "pil.mod", 0, listOf("Kapalı", "Açık (animasyon yavaşlar)", "Otomatik (pil azalınca)"))
        column.choice("Tasarruftayken en çok kare/saniye", "pil.fps", 0, listOf("10", "15", "20", "30"))
        column.choice("Otomatik mod pil eşiği", "pil.esik", 2, listOf("%10", "%15", "%20", "%30", "%40"))
        column.title("Tema paketleri", 17f)
        column.title("Tek dokunuşla tema rengi, kamera süsü, hava teması, duvar kâğıdı, ambiyans ve kendi saatimin renklerini birlikte değiştirir. İstersen sonra tek tek değiştirebilirsin. Önce “Ayar profilleri”nden şimdiki ayarlarını kaydetmeni öneririm.", 13f)
        column.button("Tema paketi seç") { themePackDialog() }
        column.title("Tema", 17f)
        val colors = listOf("Turuncu", "Mavi", "Yeşil", "Mor", "Pembe", "Camgöbeği", "Sarı", "Beyaz")
        column.choice("Tema rengi", "renk", 0, colors) { i -> com.gokhan.arkaekran.core.DigitalClock() to mapOf("renk" to i.toString()) }
        column.title("Kameraların çevresi", 17f)
        column.toggle("Kamera süsü açık", "lens.acik", "1")
        column.toggle("Sese tepki ver (müzik veya mikrofon sesiyle atan halkalar eklenir)", "lens.ses", "0")
        column.multi("Kamera süsü", "lens.sus", LENS_STYLES, 0, groups = com.gokhan.arkaekran.core.LENS_GROUPS) { i -> Pair(com.gokhan.arkaekran.core.LensPreview(i), emptyMap()) }
        column.choice("Süs ne zaman görünsün", "lens.tam", 0, com.gokhan.arkaekran.core.LENS_MODES)
        column.choice("Üst kamera rengi", "lens.c1", 0, com.gokhan.arkaekran.core.LENS_COLORS) { i -> com.gokhan.arkaekran.core.LensPreview(env.getInt("lens.sus", 0)) to mapOf("lens.c1" to i.toString()) }
        column.choice("Alt kamera rengi", "lens.c2", 0, listOf("Üsttekiyle aynı") + com.gokhan.arkaekran.core.LENS_COLORS) { i -> com.gokhan.arkaekran.core.LensPreview(env.getInt("lens.sus", 0)) to mapOf("lens.c2" to i.toString()) }
        column.choice("Kameraların zamanlaması", "lens.zaman", 0, com.gokhan.arkaekran.core.LENS_TIMING) { i -> com.gokhan.arkaekran.core.LensPreview(env.getInt("lens.sus", 0)) to mapOf("lens.zaman" to i.toString()) }
        column.slider("Merceklerin yatay yeri", "lens.x", 148, 60, 240, "")
        column.slider("Üst mercek yüksekliği", "lens.y1", 160, 60, 280, "")
        column.slider("Alt mercek yüksekliği", "lens.y2", 436, 300, 540, "")
        column.slider("Mercek büyüklüğü", "lens.r", 105, 60, 140, "")
        column.slider("Kameralara ayrılan genişlik", "kamera.pay", 296, 0, 330, "")
        column.toggle("Kameralar sağ tarafta (görüntü ters yerdeyse)", "kamera.sag", "0")
        column.title("Sayfa geçişleri", 17f)
        column.toggle("Geçiş animasyonu", "gecis.acik", "1")
        column.multi("Geçiş türü", "gecis.tur", TRANSITIONS.drop(1), 0)
        column.slider("Geçiş süresi", "gecis.ms", 550, 200, 1500, "ms")
        column.toggle("Titreşim", "titresim", "1")
        column.title("OLED yanma önleyici", 17f)
        column.toggle("Görüntü dakikada bir birkaç piksel kaysın (ekranda iz kalmasını önler)", "oled.kaydir", "0")
        column.title("Retro masa saati", 17f)
        column.multi("Görünüm (${com.gokhan.arkaekran.core.FlipClock.NAMES.size} seçenek)", "retro.tema", com.gokhan.arkaekran.core.FlipClock.NAMES, 0) { i ->
            com.gokhan.arkaekran.core.FlipClock() to mapOf("retro.tema" to i.toString(), "retro.tema.mod" to "0")
        }
        column.toggle("24 saat biçimi", "retro.24", "1")
        column.toggle("Tarih satırında saniye ve ilerleme çubuğu", "retro.sn", "1")
        column.button("Retro saati arka ekranda göster") { run("sayfa:retrosaat") }
        column.title("Teleprompter", 17f)
        column.field("Metin", "tele.metin", "Teleprompter metnini uygulamadan Ayarlar bölümüne yazabilirsin. Ekrana dokunursan kayma durur ya da devam eder.", multiline = true)
        column.slider("Kayma hızı", "tele.hiz", 5, 1, 20, "")
        column.slider("Yazı boyutu", "tele.boyut", 64, 30, 140, "")
        column.toggle("Ayna görüntüsü (cam yansıtmalı teleprompter için)", "tele.ayna", "0")
        column.button("Teleprompter'ı arka ekranda göster") { run("sayfa:teleprompter") }
        column.title("Araç konumu", 17f)
        column.title("Arka ekranda “Araç Konumu” sayfasında tek dokunuşla konumu kaydedersin; geri dönerken ok ve metre cinsinden mesafe gösterir. Konum izni gerekir.", 13f)
        column.button("Konum izni") { ask(Manifest.permission.ACCESS_FINE_LOCATION) }
        column.button("Kayıtlı araç konumunu sil") { env.put("park.lat", ""); env.put("park.lon", "") }
        column.button("Araç konumunu arka ekranda göster") { run("sayfa:park") }
    }

    private fun themePackDialog() {
        fun lens(key: String) = com.gokhan.arkaekran.core.LENS_STYLES.indexOfFirst { it.contains(key) }.coerceAtLeast(0)
        fun wall(n: String) = com.gokhan.arkaekran.core.LiveWallpaper.NAMES.indexOf(n).coerceAtLeast(0)
        fun amb(n: String) = com.gokhan.arkaekran.core.AmbientLights.NAMES.indexOf(n).coerceAtLeast(0)
        class Pack(val name: String, val values: Map<String, Int>)
        val packs = listOf(
            Pack("Neon gece", mapOf("renk" to 5, "lens.sus" to lens("Neon tüp (RGB)"), "hava.tema" to 1, "duvar.stil" to wall("Mor gece · Şehir ışıkları"), "ambiyans.stil" to amb("Mor gece · Disko"), "oc.renk1" to 5, "oc.renk2" to 4, "oc.cerceve" to 4, "oc.arka" to 3)),
            Pack("Gün batımı", mapOf("renk" to 0, "lens.sus" to lens("Nefes alan halka (RGB)"), "hava.tema" to 4, "duvar.stil" to wall("Gün batımı · Kum tepeleri"), "ambiyans.stil" to amb("Gün batımı · Aurora şeridi"), "oc.renk1" to 0, "oc.renk2" to 4, "oc.cerceve" to 1, "oc.arka" to 1)),
            Pack("Orman", mapOf("renk" to 2, "lens.sus" to lens("Parlayan halka (RGB)"), "hava.tema" to 4, "duvar.stil" to wall("Orman · Ateş böcekleri"), "ambiyans.stil" to amb("Orman · Mum ışığı"), "oc.renk1" to 2, "oc.renk2" to 6, "oc.cerceve" to 2, "oc.arka" to 2)),
            Pack("Okyanus", mapOf("renk" to 1, "lens.sus" to lens("Çift halka"), "hava.tema" to 4, "duvar.stil" to wall("Okyanus · Dalgalanan su"), "ambiyans.stil" to amb("Okyanus · Dalga"), "oc.renk1" to 5, "oc.renk2" to 1, "oc.cerceve" to 4, "oc.arka" to 1)),
            Pack("Ateş", mapOf("renk" to 0, "lens.sus" to lens("Flaş"), "hava.tema" to 2, "duvar.stil" to wall("Ateş · Lav lambası"), "ambiyans.stil" to amb("Ateş · Ateş"), "oc.renk1" to 6, "oc.renk2" to 0, "oc.cerceve" to 3, "oc.arka" to 0)),
            Pack("Uzay", mapOf("renk" to 3, "lens.sus" to lens("Dönen neon tüp"), "hava.tema" to 4, "duvar.stil" to wall("Mor gece · Galaksi"), "ambiyans.stil" to amb("Mor gece · Gezen spot"), "oc.renk1" to 3, "oc.renk2" to 5, "oc.cerceve" to 0, "oc.arka" to 2)),
            Pack("Sade beyaz", mapOf("renk" to 7, "lens.sus" to 0, "hava.tema" to 3, "duvar.stil" to wall("Okyanus · Kutup ışığı"), "ambiyans.stil" to amb("Okyanus · Sinema kenarı"), "oc.renk1" to 7, "oc.renk2" to 7, "oc.cerceve" to 0, "oc.arka" to 0)),
            Pack("Parti", mapOf("renk" to 4, "lens.sus" to lens("Strobo"), "hava.tema" to 1, "duvar.stil" to wall("Mor gece · Dönen çokgenler"), "ambiyans.stil" to amb("Mor gece · Bas flaşı"), "oc.renk1" to 4, "oc.renk2" to 5, "oc.cerceve" to 4, "oc.arka" to 3)),
        )
        AlertDialog.Builder(this).setTitle("Tema paketi").setItems(packs.map { it.name }.toTypedArray()) { _, i ->
            val pack = packs[i]
            AlertDialog.Builder(this).setTitle(pack.name).setMessage("Tema rengi, kamera süsü, hava teması, duvar kâğıdı, ambiyans ve kendi saatimin renkleri bu pakete göre değişecek. Uygulansın mı?")
                .setPositiveButton("Uygula") { _, _ ->
                    for ((k, v) in pack.values) env.putInt(k, v)
                    for (k in listOf("lens.sus", "duvar.stil", "ambiyans.stil")) env.putInt("$k.mod", 0)
                    env.put("lens.acik", "1")
                    toast("“${pack.name}” uygulandı"); recreate()
                }.setNegativeButton("Vazgeç", null).show()
        }.show()
    }

    private fun customSection() {
        column.title("Spor sayfası", 17f)
        column.title("Adım sayısı telefonun sensöründen gelir. Nabız ve oksijen gibi saat verilerini okuyamıyorum (Samsung Sağlık / Health Connect bağlantısı gerekir), bu yüzden onları eklemedim. Gösterilecek kutuları işaretle:", 13f)
        val tiles = com.gokhan.arkaekran.core.SportPage.TILES
        val cur = env.get("spor.goster", "0,1,2,4").split(',').mapNotNull { it.toIntOrNull() }.toMutableSet()
        for ((i, name) in tiles.withIndex()) {
            val box = CheckBox(this); box.text = name; box.setTextColor(0xFFF5F5F7.toInt()); box.isChecked = i in cur
            box.setOnCheckedChangeListener { _, on -> if (on) cur.add(i) else cur.remove(i); env.put("spor.goster", cur.sorted().joinToString(",")) }
            column.addView(box)
        }
        column.picker("Günlük adım hedefi", "spor.hedef", listOf(5000, 7500, 10000, 12500, 15000, 20000), { "$it adım" }, 10000)
        column.button("Spor sayfasını arka ekranda göster") { run("sayfa:spor") }

        column.title("Kendi saatimi tasarla", 17f)
        column.preview("ozelsaat")
        column.choice("Saat türü", "oc.tur", 0, com.gokhan.arkaekran.core.CustomClock.KINDS)
        column.choice("Yazı biçimi (dijitalde)", "oc.font", 0, FONTS) { i -> com.gokhan.arkaekran.core.CustomClock() to mapOf("oc.font" to i.toString(), "oc.tur" to "0") }
        column.choice("Ana renk", "oc.renk1", 0, COLORS8) { i -> com.gokhan.arkaekran.core.CustomClock() to mapOf("oc.renk1" to i.toString()) }
        column.choice("İkinci renk", "oc.renk2", 5, COLORS8) { i -> com.gokhan.arkaekran.core.CustomClock() to mapOf("oc.renk2" to i.toString()) }
        column.choice("Çerçeve", "oc.cerceve", 0, com.gokhan.arkaekran.core.CustomClock.FRAMES) { i -> com.gokhan.arkaekran.core.CustomClock() to mapOf("oc.cerceve" to i.toString()) }
        column.choice("Arka plan", "oc.arka", 0, com.gokhan.arkaekran.core.CustomClock.BACKS) { i -> com.gokhan.arkaekran.core.CustomClock() to mapOf("oc.arka" to i.toString()) }
        column.slider("Yazı büyüklüğü", "oc.boyut", 100, 60, 130, "%")
        column.toggle("Tarih göster", "oc.tarih", "1")
        column.toggle("Saniye göster", "oc.saniye", "1")
        column.toggle("24 saat biçimi", "oc.24", "1")
        column.toggle("Parıltı", "oc.parilti", "1")
        column.button("Kendi saatimi arka ekranda göster") { run("sayfa:ozelsaat") }

        column.title("Kendi avatarım", 17f)
        column.title("Yüzünü, saçını, gözlerini, aksesuarlarını seçerek kendi çizgi avatarını yap. Arka ekranda dokunursan gülümser, şaşırır, göz kırpar, kalp gözlü olur ya da dil çıkarır; telefonu yatırınca bakışı takip eder. Her listede avatarın hareketli önizlemesi görünür.", 13f)
        column.preview("avatar")
        val A = com.gokhan.arkaekran.core.AvatarPage
        for ((label, key, opts) in A.PARTS) column.choice(label, key, A.defaults[key] ?: 0, opts) { i -> com.gokhan.arkaekran.core.AvatarPage() to mapOf(key to i.toString()) }
        column.title("Fotoğrafımdan avatar", 15f)
        column.title("Bir fotoğraf seç: yüzü bulup çizgi film tarzında yüksek çözünürlüklü avatar yapar, ten/saç/göz rengini ve sakalı çizim avatara da aktarır. Tek yüzün net göründüğü, önden çekilmiş, aydınlık bir fotoğraf en iyi sonucu verir. Fotoğraf telefondan çıkmaz.", 13f)
        column.button("📷  Fotoğraf seç ve avatarımı oluştur") {
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).setType("image/*").addCategory(Intent.CATEGORY_OPENABLE), AVATAR)
        }
        column.choice("Avatar türü", "av.mod", 0, listOf("Çizim avatar (parça parça)", "Çizgi film fotoğraf avatarı", "Gerçek fotoğraf (çerçeveli)"))
        column.button("🎲  Rastgele avatar", env.accent) { for ((_, key, opts) in A.PARTS) env.putInt(key, opts.indices.random()); recreate() }
        column.button("Avatarımı arka ekranda göster") { run("sayfa:avatar") }

        column.title("Kendi kutularım (widget oluşturucu)", 17f)
        column.title("Düzeni seç, sonra her kutunun içeriğini seç. Arka ekranda bir kutuya dokunursan içeriği sıradakine geçer (kronometre hariç).", 13f)
        column.preview("widget")
        column.choice("Düzen", "wg.duzen", 0, com.gokhan.arkaekran.core.WidgetBuilder.LAYOUTS) { i -> com.gokhan.arkaekran.core.WidgetBuilder() to mapOf("wg.duzen" to i.toString()) }
        for (i in 0 until 6) column.choice("Kutu ${i + 1}", "wg.k$i", i, com.gokhan.arkaekran.core.WidgetBuilder.TYPES)
        column.field("Notum (“Notum” kutusunda görünür)", "wg.not", "Notunu buraya yaz")
        column.toggle("Kutular farklı renkte olsun", "wg.renkli", "1")
        column.button("Kutularımı arka ekranda göster") { run("sayfa:widget") }
    }

    private val COLORS8 = listOf("Turuncu", "Mavi", "Yeşil", "Mor", "Pembe", "Camgöbeği", "Sarı", "Beyaz")

    private fun ledSection() {
        val preview = column.preview("led")
        column.field("Yazıların (birden fazlaysa | ile ayır, emoji olur)", "led.yazi", "MERHABA ✨")
        column.choice("Gösterilecek yazı", "led.mesaj", 0) { Led.messages(env) }
        column.multi("Yazı hareketi", "led.efekt", Led.EFFECTS, 0) { i -> LedStudio() to mapOf("led.efekt" to i.toString(), "led.efekt.mod" to "0") }
        column.multi("Renk", "led.renk", Led.COLORS, 9) { i -> LedStudio() to mapOf("led.renk" to i.toString(), "led.renk.mod" to "0") }
        column.choice("Yazı tipi", "led.stil", 1, Led.STYLES) { i -> LedStudio() to mapOf("led.stil" to i.toString()) }
        column.choice("Yazı biçimi (Normal yazıda)", "led.font", 0, FONTS) { i -> LedStudio() to mapOf("led.font" to i.toString(), "led.stil" to "0") }
        column.slider("Yazı büyüklüğü", "led.boyut", 100, 30, 200, "%")
        column.choice("Hız", "led.hiz", 2, listOf("1 (yavaş)", "2", "3", "4", "5 (hızlı)"))
        column.button("🎲  Rastgele karıştır", env.accent) {
            env.putInt("led.efekt.mod", 0); env.putInt("led.renk.mod", 0)
            env.putInt("led.efekt", (0 until Led.EFFECTS.size).random())
            env.putInt("led.renk", (0 until Led.COLORS.size).random())
            env.putInt("led.stil", (0..1).random())
            env.putInt("led.font", FONTS.indices.random())
            show("led")
        }
        column.button("Arka ekranda göster") { run("sayfa:led") }

        column.title("Işık efektleri", 17f)
        val lights = column.preview("isiklar")
        column.multi("Işık deseni", "isik.desen", LedLights.NAMES, 0) { i -> LedLights() to mapOf("isik.desen" to i.toString(), "isik.desen.mod" to "0") }
        column.toggle("Desenin üstünde yazımı göster (yukarıdaki yazı ve hareketle)", "isik.yazi", "0")
        column.button("Arka ekranda göster") { run("sayfa:isiklar") }

        column.title("Emoji ve piksel", 17f)
        column.choice("Emoji grubu", "emoji.grup", 0, EmojiShow.GROUPS.map { it.first }) { i -> EmojiShow() to mapOf("emoji.grup" to i.toString()) }
        column.multi("Emoji animasyonu", "emoji.anim", EmojiShow.ANIMS, 0) { i -> EmojiShow() to mapOf("emoji.anim" to i.toString(), "emoji.anim.mod" to "0") }
        column.button("Emojileri göster") { run("sayfa:emoji") }
        column.button("Piksel animasyonları göster") { run("sayfa:piksel") }
        column.choice("LED fotoğraf alanı (arka ekranda iki parmakla da değişir)", "ledfoto.alan", 1, listOf("Kameralardan sonrası", "Bütün ekran"))
        column.choice("LED fotoğraf çözünürlüğü", "ledfoto.piksel", 2, listOf("16 sütun", "24 sütun", "32 sütun", "48 sütun", "64 sütun", "Otomatik"))
        column.button("Eklediğim resimleri LED olarak göster") { run("sayfa:ledfoto") }
        preview.invalidate()
        lights.invalidate()
    }

    private fun routineSection() {
        column.title("Hangi sayfaların hangi sırayla, kaç saniye görüneceğini sen belirle. Farklı kategorileri karıştırabilirsin.", 14f)
        column.toggle("Rutinim çalışsın", "rutin.acik", "0")
        column.toggle("Rutini rastgele sırayla oynat", "rutin.rastgele", "0")
        val seconds = listOf(5, 10, 15, 20, 30, 45, 60, 120, 300)
        fun steps() = env.get("rutin", "").split(',').filter { it.contains(':') }.toMutableList()
        fun save(list: List<String>) {
            env.put("rutin", list.joinToString(","))
            show("rutin")
        }
        column.button("＋  Adım ekle", env.accent) {
            val pages = app.deck.pages
            val names = pages.map { "${it.category} · ${it.title}" }.toTypedArray()
            AlertDialog.Builder(this).setTitle("Hangi sayfa?").setItems(names) { _, p ->
                AlertDialog.Builder(this).setTitle("Kaç saniye?")
                    .setItems(seconds.map { "$it sn" }.toTypedArray()) { _, s -> save(steps() + "${pages[p].id}:${seconds[s]}") }.show()
            }.show()
        }
        for ((i, step) in steps().withIndex()) {
            val page = app.deck.find(step.substringBefore(':')) ?: continue
            column.button("${i + 1}. ${page.title} — ${step.substringAfter(':')} sn   (düzenle)") {
                AlertDialog.Builder(this).setTitle(page.title).setItems(arrayOf("Yukarı taşı", "Aşağı taşı", "Sil")) { _, a ->
                    val list = steps()
                    val item = list.removeAt(i)
                    when (a) {
                        0 -> list.add(maxOf(0, i - 1), item)
                        1 -> list.add(minOf(list.size, i + 1), item)
                    }
                    save(list)
                }.show()
            }
        }
        column.button("Rutini temizle") { save(emptyList()) }
        column.title("Rutin kapalıyken: otomatik gösteri", 17f)
        val auto = listOf(0, 3, 5, 10, 15, 20, 30, 60, 120)
        column.picker("Bütün sayfaları sırayla gez", "oto", auto, { if (it == 0) "Kapalı" else "$it sn'de bir" }, 0)
        column.slider("Sırayla/rastgele efekt değişme süresi (LED hareketi)", "led.efekt.sure", 6, 2, 60, "sn")
        column.slider("Renk değişme süresi", "led.renk.sure", 6, 2, 60, "sn")
        column.slider("Işık deseni değişme süresi", "isik.desen.sure", 6, 2, 60, "sn")
        column.title("Gösteri sırasında düğmeler gizlidir; arka ekrana bir kez dokununca çıkar.", 13f)
    }

    private fun powerSection() {
        column.toggle("Arka ekran hep açık kalsın (pil harcar)", "acik", "0")
        column.picker("Dokunulmazsa kapansın", "ekran.sure", listOf(0, 10, 30, 60, 120, 300, 600, 1800), { time(it, "Kapanmasın") }, 0)
        column.picker("“Gönder” dedikten sonra gecikmeli aç", "ekran.gecikme", listOf(0, 3, 5, 10, 30, 60), { time(it, "Hemen") }, 0)
        column.title("Ön ekran kapanınca", 17f)
        column.choice("Davranış", "kapali.mod", 0, listOf("Bir şey yapma", "Arka ekranı aç", "Arka ekranı kapat"))
        column.picker("Açıksa ne kadar kalsın", "kapali.sure", listOf(0, 10, 30, 60, 300, 900), { time(it, "Süresiz") }, 0)
        column.title("Sensör", 17f)
        column.toggle("Telefon düz konunca (arka ekran masaya bakınca) kapat, kaldırınca aç. Müzik veya bildirim gelse de açılmaz", "duz.kapat", "0")
        column.title("Saat planı (SS:DD, boşsa kapalı)", 17f)
        column.field("Her gün şu saatte aç", "plan.ac", "")
        column.field("Her gün şu saatte kapat", "plan.kapa", "")
        column.title("Kapalıyken arka ekrana dokunmak yeniden açar. Bu ayarlar “Arka ekrana gönder” açıkken çalışır.", 13f)
    }

    private fun chargeSection() {
        column.preview("sarj")
        column.toggle("Şarja takılınca / çıkarılınca arka ekranda göster", "sarj.acik", "1")
        column.multi("Animasyon (${Charge.STYLES.size} seçenek)", "sarj.stil", Charge.STYLES, 0) { i -> com.gokhan.arkaekran.core.ChargePage() to mapOf("sarj.stil" to i.toString(), "sarj.stil.mod" to "0") }
        column.picker("Takılınca ne kadar görünsün", "sarj.sure", listOf(5, 12, 30, 60, 0), { time(it, "Şarj boyunca") }, 12)
        column.slider("Sırayla/rastgele değişme süresi", "sarj.stil.sure", 6, 3, 60, "sn")
        column.button("Arka ekranda göster") { run("sayfa:sarj") }
        column.title("Sıvı ve baloncuk animasyonları telefonu eğince hareket eder.", 13f)
    }

    private fun notificationSection() {
        column.button("Bildirim ve müzik erişimi ver") { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        column.toggle("Yeni bildirim arka ekranda açılır pencereyle gelsin", "bildirim.acilir", "1")
        column.slider("Açılır pencere süresi", "bildirim.sure", 6, 2, 30, "sn")
        column.toggle("Bildirim gelince arka ekranı uyandır", "bildirim.uyandir", "1")
        column.toggle("Telefon kilitliyken içerikleri gizle (yanıt da kapalı)", "gizle", "1")
        column.button("Hangi uygulamalar gösterilsin?") { appList("Bildirimi gösterilen uygulamalar", "bildirim.kapali", inverted = true) }
        column.button("Hangilerinin içeriği gizlensin?") { appList("İçeriği gizli uygulamalar", "bildirim.gizli", inverted = false) }
        column.field("Hazır cevaplar (| ile ayır, en fazla 5)", "hizli", "Tamam 👍|Geliyorum|Müsait değilim|Sonra ararım|Teşekkürler 🙏")
        column.title("Arama", 17f)
        column.toggle("Gelen aramayı arka ekranda göster (telefon ve WhatsApp vb.)", "arama.acik", "1")
        column.title("Arama ekranı görünümü", 14f)
        column.toggle("Telefon çalarken profil resmi görünsün (kapalıysa yalnızca isim)", "arama.foto.caldir", "0")
        column.toggle("Konuşurken profil resmi görünsün", "arama.foto.konusma", "1")
        column.toggle("Telefon çalarken isim görünsün", "arama.isim.caldir", "1")
        column.toggle("Konuşurken isim görünsün", "arama.isim.konusma", "1")
        column.button("Konuşma görselleri (işaretlediklerin sırayla gösterilir)") {
            val chosen = CallScreen.chosen(env).toMutableSet()
            val marks = BooleanArray(CallScreen.VISUALS.size) { it in chosen }
            previewDialog("Görselleri seç", CallScreen.VISUALS, true, marks,
                { i -> CallScreen() to mapOf("arama.gorseller" to i.toString(), "arama.donus" to "3600") },
                {}) { env.put("arama.gorseller", marks.indices.filter { marks[it] }.joinToString(",").ifEmpty { "1" }) }
        }
        column.picker("Görsel değişme süresi", "arama.donus", listOf(5, 10, 20, 30, 60), { "$it sn" }, 10)
        column.picker("Görsel rengi", "arama.renk", CallScreen.COLORS.indices.toList(), { CallScreen.COLORS[it] }, 0)
        column.field("Afiş başlığı (boşsa görsele göre hazır başlık)", "arama.baslik", "")
        column.toggle("Konuşurken uyarı yazısını göster", "arama.yazi.goster", "1")
        column.field("Uyarı yazısı (boş bırakırsan görünmez)", "arama.yazi", CallScreen.DEFAULT_TEXT)
        column.title("Hazır yazılar: Şu an görüşme yapılıyor · Rahatsız etmeyin / Toplantıdayım, sonra ararım / Lütfen sessiz olun / Canlı yayındayım", 12f)
        column.picker("Hoparlör / Sessiz / Bitir düğmeleri kaç saniye sonra gizlensin", "arama.dugme", listOf(2, 3, 5, 8, 0), { if (it == 0) "Hiç gizlenmesin" else "$it sn" }, 3)
        column.button("Arama yanıtlama izni") { ask(Manifest.permission.ANSWER_PHONE_CALLS) }
    }

    private fun mediaSection() {
        column.preview("slayt")
        column.button("＋  Resim, GIF veya video ekle", env.accent) {
            startActivityForResult(
                Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE)
                    .putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
                    .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true),
                PICK,
            )
        }
        val files = Library.files(this)
        column.title("Eklenen dosya: ${files.size}", 14f)
        if (files.isNotEmpty()) column.button("Dosya sil") {
            AlertDialog.Builder(this).setTitle("Silinecek dosya")
                .setItems(files.map { it.name }.toTypedArray()) { _, i ->
                    files[i].delete()
                    Library.changed()
                    show("medya")
                }.show()
        }
        column.slider("Slayt süresi", "slayt.sure", 5, 2, 60, "sn")
        column.toggle("Rastgele sıra", "slayt.rastgele", "0")
        column.toggle("Ekranı doldur (kırp)", "slayt.doldur", "1")
        column.toggle("Resmin üstünde saat", "slayt.saat", "0")
        column.toggle("Video sesi", "slayt.ses", "0")
        column.button("Slaytı arka ekranda göster") { run("sayfa:slayt") }
        column.button("Galeri izni") { ask(Manifest.permission.READ_MEDIA_IMAGES) }
        column.title("Müzik ışık gösterisi", 17f)
        column.button("Ses analizi izni (mikrofon izni olarak sorulur; kayıt yapılmaz)") { ask(Manifest.permission.RECORD_AUDIO) }
        column.multi("Gösteri türü", "muzik.stil", MusicShow.STYLES, 0, groups = MusicShow.STYLES.indices.map { if (it < MusicShow.BASE_STYLES.size) "Işık gösterileri" else "Görsel animasyonları (senin resimlerin)" }) { i -> MusicShow() to mapOf("muzik.stil" to i.toString(), "muzik.stil.mod" to "0") }
        column.toggle("Parça adını göster", "muzik.bilgi", "1")
        column.toggle("Müzik çalınca ışık gösterisi kendiliğinden açılsın (bitince eski sayfaya dön)", "muzik.oto", "1")
        column.title("Canlı duvar kâğıtları (50)", 17f)
        column.multi("Duvar kâğıdı", "duvar.stil", com.gokhan.arkaekran.core.LiveWallpaper.NAMES, 0, groups = com.gokhan.arkaekran.core.LiveWallpaper.GROUPS) { i -> com.gokhan.arkaekran.core.LiveWallpaper() to mapOf("duvar.stil" to i.toString(), "duvar.stil.mod" to "0") }
        column.choice("Duvar kâğıdı hızı", "duvar.hiz", 2, listOf("Çok yavaş", "Yavaş", "Normal", "Hızlı", "Çok hızlı"))
        column.button("Duvar kâğıdını arka ekranda göster") { run("sayfa:duvar") }
        column.title("Ambiyans ışıkları (100)", 17f)
        column.title("Ekranın kenarlarında yanan ışıklar. Sinema modu gibi müziğe, mikrofon sesine ya da çalan parçaya göre değişebilir. Bu sayfa açıkken ses analizi çalışır (kayıt yapılmaz). Ekrandaki videonun rengini okuyamaz; video için ses ritmini kullanır.", 13f)
        column.multi("Ambiyans modu", "ambiyans.stil", com.gokhan.arkaekran.core.AmbientLights.NAMES, 0, groups = com.gokhan.arkaekran.core.AmbientLights.GROUPS) { i -> com.gokhan.arkaekran.core.AmbientLights() to mapOf("ambiyans.stil" to i.toString(), "ambiyans.stil.mod" to "0", "ambiyans.kaynak" to "1") }
        column.choice("Ambiyans kaynağı", "ambiyans.kaynak", 0, com.gokhan.arkaekran.core.AmbientLights.SOURCES)
        column.button("Ambiyans ışıklarını arka ekranda göster") { run("sayfa:ambiyans") }
        column.title("Hava durumu", 17f)
        column.field("Şehir", "hava.sehir", "İstanbul")
        lateinit var themeButton: Button
        fun themeText() { themeButton.text = "Hava animasyon teması:  ${com.gokhan.arkaekran.core.WeatherPage.THEMES[env.getInt("hava.tema", 4).mod(com.gokhan.arkaekran.core.WeatherPage.THEMES.size)]}" }
        themeButton = column.button("") {
            previewDialog("Hava animasyon teması", com.gokhan.arkaekran.core.WeatherPage.THEMES, false, BooleanArray(com.gokhan.arkaekran.core.WeatherPage.THEMES.size),
                { i -> com.gokhan.arkaekran.core.WeatherPage() to mapOf("hava.tema" to i.toString(), "hava.onizle" to "4") }, { i -> env.putInt("hava.tema", i); themeText() }, {})
        }
        themeText()
        column.picker("Hava animasyonunu elle dene (normalde gerçek hava)", "hava.onizle", listOf(-1, 0, 1, 2, 3, 4, 5, 6), { if (it < 0) "Gerçek havaya göre" else com.gokhan.arkaekran.core.WeatherPage.NAMES[it] }, -1)
        column.button("Hava durumunu yenile ve göster") {
            env.reloadWeather()
            run("sayfa:hava")
        }
        column.title("Hava verisi Open-Meteo'dan alınır (anahtarsız, ücretsiz). Hava animasyonu dokununca değişmez; gerçek duruma göre sabit kalır.", 13f)
        column.title("Bak Buraya!", 17f)
        column.toggle("Fotoğraf çekerken kendiliğinden ses çıkar", "bak.ses", "0")
        column.button("Dikkat çekici animasyonu göster") { run("sayfa:bakburaya") }
    }

    private fun cardSection() {
        column.preview("qr")
        column.title("Karekodlar (boş bırakılanlar gösterilmez)", 17f)
        column.field("Instagram kullanıcı adı", "qr.instagram", "")
        column.field("Wi-Fi adı", "qr.wifi.ad", "")
        column.field("Wi-Fi şifresi", "qr.wifi.sifre", "")
        column.field("IBAN", "qr.iban", "")
        column.field("IBAN sahibi", "qr.iban.ad", "")
        column.field("WhatsApp numarası (90... şeklinde)", "qr.whatsapp", "")
        column.field("Başka bağlantı veya metin", "qr.ozel", "")
        column.button("Karekodu arka ekranda göster") { run("sayfa:qr") }
        column.title("Acil durum bilgisi", 17f)
        column.title("Bu bilgiler yalnızca telefonda saklanır. Arka ekranı gören herkes okuyabilir.", 13f)
        column.field("Ad soyad", "ice.ad", "")
        column.field("Kan grubu", "ice.kan", "")
        column.field("Alerjiler", "ice.alerji", "")
        column.field("Not / kullanılan ilaç", "ice.not", "")
        column.field("Aranacak kişi", "ice.kisi", "")
        column.field("Telefonu", "ice.tel", "")
        column.toggle("Telefon kilitliyken arka ekranda “ACİL” düğmesi dursun", "ice.kilit", "0")
        column.title("İsim kartı", 17f)
        column.field("Ad", "kart.ad", "Gökhan")
        column.field("Alt yazı", "kart.alt", "Telefondan düzenle")
    }

    private fun appsSection() {
        column.title("Uygulamayı arka ekrana almak Shizuku ister ve HyperOS sürümüne göre değişebilir.", 13f)
        column.button("Mini başlatıcıyı arka ekranda aç", env.accent) { run("sayfa:launcher") }
        column.button("Son uygulama açma günlüğü (sorun olursa bana gönder)") {
            val tv = android.widget.TextView(this).apply { setTextIsSelectable(true); setPadding(40, 20, 40, 20); text = Rear.log.ifEmpty { "Henüz kayıt yok" } }
            AlertDialog.Builder(this).setTitle("Açma günlüğü").setView(tv).setPositiveButton("Tamam", null).show()
        }
        column.button("Başlatıcıda önce gelecek uygulamalar") { appList("Favoriler", "favori", inverted = false) }
        column.button("Ön ekranı karart (arka ekranı kullan)") { run("karart") }
        column.button("Arka ekran düğmeleri izni (üstte gösterme)") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        column.choice("Mini başlatıcı yönü", "launcher.yon", 1, listOf("Otomatik (telefonu yan çevirince)", "Yatay", "Dikey (sağa yatık)", "Dikey (sola yatık)"))
        column.choice("Mini başlatıcı alanı (arka ekranda iki parmakla da değişir)", "launcher.tam", 1, listOf("Kameralardan sonrası", "Bütün ekran", "Otomatik (yatay: kameradan sonra, dikey: tam)"))
        column.picker("Mini başlatıcı sütun sayısı", "launcher.sutun", listOf(0, 3, 4, 5, 6, 7, 8), { if (it == 0) "Otomatik" else "$it" }, 0)
        column.choice("Sağdan çekince geri yöntemi (biri çalışmazsa diğerini dene)", "geri.yontem", 0, listOf("Geri tuşu", "Kenar hareketi (sistem geri hareketi)", "Önce tuş, olmazsa hareket"))
        column.picker("Arka ekranda açılan uygulamanın yoğunluğu (düşük = daha çok sığar)", "dpi", listOf(0, 200, 240, 280, 320, 380), { if (it == 0) "Değiştirme" else "$it" }, 240)
        column.title("Hızlı ayar kutucukları ve widget", 17f)
        column.button("“Arka Ekran” kutucuğunu panele ekle") { addTile(ToggleTile::class.java, "Arka Ekran") }
        column.button("“Arkaya Yansıt” kutucuğunu panele ekle") { addTile(MirrorTile::class.java, "Arkaya Yansıt") }
        column.button("Ana ekrana widget ekle") {
            val manager = getSystemService(AppWidgetManager::class.java)
            if (!manager.requestPinAppWidget(ComponentName(this, PanelWidget::class.java), null, null)) {
                toast("Ana ekranda boş yere basılı tutup widget listesinden Arka Ekran'ı ekle")
            }
        }
        column.title("Kontrol paneli: arka ekranda aşağı kaydır.", 13f)
    }

    private fun pagesSection() {
        column.title("İşareti kaldırılan sayfalar menüde ve gezinmede görünmez. Toplam ${app.deck.pages.size} sayfa.", 13f)
        for ((category, pages) in app.deck.pages.groupBy { it.category }) {
            column.title(category, 17f)
            for (page in pages) {
                val box = CheckBox(this)
                box.text = page.title
                box.isChecked = page.id !in set("kapali")
                box.setOnCheckedChangeListener { _, checked -> mark("kapali", page.id, !checked) }
                column.addView(box)
            }
        }
    }

    private fun statsSection() {
        val u = env.usage()
        column.title("Arka ekran bugün: ${u.todayMin} dk\nToplam: ${u.totalMin} dk · ${u.sessions} açılış\nAçıkken pilde düşen: %${u.batteryUsed} (telefonun tamamı)", 16f)
        column.preview("kullanim")
        column.button("İstatistiği sıfırla") {
            Stats.clear(env)
            show("istatistik")
        }
        column.title("İzinler", 17f)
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
        column.title("Hakkında", 17f)
        column.title("Arka Ekran\nBu uygulama Gökhan Ergün tarafından yapılmıştır.\nHava durumu: Open-Meteo.com", 15f)
    }

    // ---- yardımcılar ----

    private fun time(seconds: Int, zero: String) = when {
        seconds == 0 -> zero
        seconds < 60 -> "$seconds sn"
        else -> "${seconds / 60} dk"
    }

    private fun run(command: String) {
        Actions.run(this, command)
        if (command.startsWith("sayfa:")) toast("Arka ekrana gönderildi")
    }

    private fun addTile(tile: Class<*>, label: String) {
        getSystemService(StatusBarManager::class.java).requestAddTileService(
            ComponentName(this, tile), label, Icon.createWithResource(this, R.drawable.ic_app), mainExecutor,
        ) { }
    }

    private fun ask(permission: String) {
        if (checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED) toast("İzin zaten verilmiş")
        else requestPermissions(arrayOf(permission), 2)
    }

    private fun set(key: String) = env.get(key, "").split(',').filter { it.isNotEmpty() }.toSet()

    private fun mark(key: String, item: String, on: Boolean) {
        val items = env.get(key, "").split(',').filter { it.isNotEmpty() && it != item }
        env.put(key, (if (on) items + item else items).joinToString(","))
    }

    private fun appList(title: String, key: String, inverted: Boolean) {
        val apps = env.apps()
        val chosen = set(key)
        val checked = BooleanArray(apps.size) { (apps[it].pkg in chosen) != inverted }
        AlertDialog.Builder(this).setTitle(title)
            .setMultiChoiceItems(apps.map { it.label }.toTypedArray(), checked) { _, i, on -> mark(key, apps[i].pkg, on != inverted) }
            .setPositiveButton("Tamam", null).show()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (requestCode == BACKUP && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            val ok = runCatching { contentResolver.openOutputStream(uri, "wt")!!.use { it.write(env.exportSettings().toByteArray()) } }.isSuccess
            toast(if (ok) "Ayarlar kaydedildi" else "Kaydedilemedi")
            return
        }
        if (requestCode == RESTORE && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            val text = runCatching { contentResolver.openInputStream(uri)!!.use { String(it.readBytes()) } }.getOrNull()
            val n = if (text == null) -1 else env.importSettings(text)
            toast(if (n < 0) "Bu bir Arka Ekran yedeği değil" else "$n ayar geri yüklendi")
            if (n >= 0) recreate()
            return
        }
        if (requestCode == AVATAR && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            toast("Avatar hazırlanıyor, birkaç saniye sürer…")
            Thread {
                val r = runCatching { AvatarMaker.build(this, uri) { env.getInt(it, 0) } }
                runOnUiThread {
                    val res = r.getOrNull()
                    if (res == null) { toast("Fotoğraf işlenemedi"); return@runOnUiThread }
                    for ((k, v) in res.settings) env.putInt(k, v)
                    env.put("av.foto.var", "1"); env.putInt("av.mod", 1)
                    val tail = if (res.faceFound) res.notes.joinToString(", ") else "yüz bulunamadı, fotoğrafı ortadan kırptım; ayarlar değişmedi"
                    AlertDialog.Builder(this).setTitle("Avatarın hazır").setMessage("Avatar türü “Çizgi film fotoğraf avatarı” oldu. Çizim avatara aktarılanlar: $tail.\n\nİstersen “Avatar türü”nden gerçek fotoğrafı ya da çizim avatarı seçebilirsin.").setPositiveButton("Tamam") { _, _ -> recreate() }.show()
                }
            }.start()
            return
        }
        if (requestCode != PICK || resultCode != RESULT_OK || data == null) return
        val clip = data.clipData
        val uris = if (clip != null) (0 until clip.itemCount).map { clip.getItemAt(it).uri } else listOfNotNull(data.data)
        val folder = Library.folder(this)
        var added = 0
        for ((i, uri) in uris.withIndex()) {
            val name = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null } ?: "dosya"
            // Dosya adı yalnızca uzantısı için kullanılır; klasör dışına yazılamaz.
            val extension = name.substringAfterLast('.', "jpg").filter { it.isLetterOrDigit() }.take(5)
            val target = java.io.File(folder, "${System.currentTimeMillis()}-$i.$extension")
            val ok = runCatching {
                contentResolver.openInputStream(uri)!!.use { input -> target.outputStream().use { input.copyTo(it) } }
            }.isSuccess
            if (ok) added++ else target.delete()
        }
        Library.changed()
        toast("$added dosya eklendi")
        show("medya")
    }

    private fun askShizuku() {
        val running = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!running) toast("Shizuku uygulamasını kurup başlat, sonra tekrar dene")
        else if (Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) Shizuku.requestPermission(1)
        else toast("İzin zaten verilmiş")
        refresh()
    }

    private fun refresh() {
        val view = status ?: return
        val running = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        view.text = when {
            Rear.ready() -> "✅ Shizuku hazır" + if (KeeperService.running) " · arka ekran açık" else ""
            running -> "⚠️ Shizuku çalışıyor, izin ver"
            else -> "❌ Shizuku çalışmıyor (arka ekran için gerekli)"
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_SHORT).show()

    private fun rounded(color: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(16).toFloat()
    }

    private fun LinearLayout.add(view: View, height: Int = WRAP_CONTENT) {
        addView(view, LinearLayout.LayoutParams(MATCH_PARENT, height).apply { topMargin = dp(8) })
    }

    private fun LinearLayout.title(text: String, size: Float): TextView {
        val view = TextView(context)
        view.text = text
        view.textSize = size
        view.setTextColor(0xFFE5E5EA.toInt())
        view.setPadding(dp(4), dp(8), dp(4), 0)
        add(view)
        return view
    }

    private fun LinearLayout.button(text: String, color: Int = Col.DARK, action: () -> Unit): Button {
        val view = Button(context)
        view.text = text
        view.isAllCaps = false
        view.textSize = 15f
        view.gravity = Gravity.CENTER_VERTICAL or Gravity.START
        view.setPadding(dp(18), dp(12), dp(18), dp(12))
        view.background = rounded(color)
        view.setTextColor(if (color == Col.DARK) 0xFFF5F5F7.toInt() else 0xFF000000.toInt())
        view.stateListAnimator = null
        view.setOnClickListener { action() }
        add(view)
        return view
    }

    /** Canlı, dokunulabilir arka ekran önizlemesi. */
    private fun LinearLayout.preview(page: String): PanelView {
        // Kendi sayfa listesi var; arka ekrandaki oyunları ve açık sayfayı etkilemez.
        val deck = Deck(allPages(), persist = false)
        deck.find(page)?.let { deck.open(it, env) }
        val view = PanelView(context, deck, true)
        val width = resources.displayMetrics.widthPixels - dp(36)
        add(view, width * 596 / 976)
        return view
    }

    private fun LinearLayout.choice(label: String, key: String, def: Int, options: List<String>, thumb: ((Int) -> Pair<com.gokhan.arkaekran.core.Page, Map<String, String>>)? = null) =
        choice(label, key, def, thumb) { options }

    /** Dokununca bütün seçenekleri listeleyen düğme. */
    private fun LinearLayout.choice(label: String, key: String, def: Int, options: () -> List<String>) = choice(label, key, def, null, options)

    private fun LinearLayout.choice(label: String, key: String, def: Int, thumb: ((Int) -> Pair<com.gokhan.arkaekran.core.Page, Map<String, String>>)?, options: () -> List<String>) {
        lateinit var button: Button
        fun update() {
            val list = options()
            button.text = "$label:  ${list[env.getInt(key, def).mod(list.size)]}"
        }
        button = button("") {
            if (thumb != null) {
                thumbCache.evictAll(); thumbScope = key
                val list = options()
                previewDialog(label, list, false, BooleanArray(list.size), thumb, { i -> env.putInt(key, i); update() }, null, {})
            } else AlertDialog.Builder(context).setTitle(label)
                .setItems(options().toTypedArray()) { _, i -> env.putInt(key, i); update() }
                .show()
        }
        update()
    }

    private fun LinearLayout.picker(label: String, key: String, values: List<Int>, name: (Int) -> String, def: Int) {
        lateinit var button: Button
        fun update() { button.text = "$label:  ${name(env.getInt(key, def))}" }
        button = button("") {
            AlertDialog.Builder(context).setTitle(label)
                .setItems(values.map(name).toTypedArray()) { _, i -> env.putInt(key, values[i]); update() }
                .show()
        }
        update()
    }

    /** Tek seçim, ya da işaretlenenleri sırayla / rastgele oynatma. */
    private val thumbCache = android.util.LruCache<String, android.graphics.Bitmap>(340)
    private var thumbScope = ""

    /** Hareketli küçük önizleme: sayfa, gerçek ekrandaki gibi her karede yeniden çizilir. */
    private inner class AnimThumb(pair: Pair<com.gokhan.arkaekran.core.Page, Map<String, String>>) {
        val bitmap: android.graphics.Bitmap = android.graphics.Bitmap.createBitmap(320, 240, android.graphics.Bitmap.Config.ARGB_8888)
        private val canvas = android.graphics.Canvas(bitmap)
        private val page = pair.first
        private val demo = com.gokhan.arkaekran.core.DemoEnv(env, pair.second)
        private val painter = CanvasPainter(this@MainActivity).also { it.canvas = canvas }
        init {
            page.vw = com.gokhan.arkaekran.core.Page.W
            page.vh = com.gokhan.arkaekran.core.Page.H
            page.inset = 0f
            render()
        }
        fun render() {
            runCatching {
                canvas.drawColor(android.graphics.Color.BLACK)
                canvas.save(); canvas.scale(0.5f, 0.5f)
                page.draw(painter, demo)
                canvas.restore()
            }
        }
    }

    private fun <V : Any> android.util.LruCache<Int, V>.getOrPut(k: Int, make: () -> V): V = get(k) ?: make().also { put(k, it) }

    /** Seçeneğin küçük canlı önizlemesi; gerçek ayarlara dokunmaz. */
    private fun thumbnail(id: String, factory: () -> Pair<com.gokhan.arkaekran.core.Page, Map<String, String>>): android.graphics.Bitmap {
        thumbCache.get(id)?.let { return it }
        val bitmap = android.graphics.Bitmap.createBitmap(320, 240, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        runCatching {
            val (page, over) = factory()
            val demo = com.gokhan.arkaekran.core.DemoEnv(env, over)
            page.vw = com.gokhan.arkaekran.core.Page.W
            page.vh = com.gokhan.arkaekran.core.Page.H
            page.inset = 0f
            val painter = CanvasPainter(this)
            painter.canvas = canvas
            repeat(5) {
                canvas.drawColor(android.graphics.Color.BLACK)
                canvas.save()
                canvas.scale(0.5f, 0.5f)
                page.draw(painter, demo)
                canvas.restore()
            }
        }
        thumbCache.put(id, bitmap)
        return bitmap
    }

    /** Görselli seçim listesi: tek seçimde dokununca seçer, çoklu seçimde işaretler. */
    private fun previewDialog(
        title: String, options: List<String>, multi: Boolean, checked: BooleanArray,
        factory: (Int) -> Pair<com.gokhan.arkaekran.core.Page, Map<String, String>>,
        onPick: (Int) -> Unit, onOk: () -> Unit,
    ) = previewDialog(title, options, multi, checked, factory, onPick, null, onOk)

    private fun previewDialog(
        title: String, options: List<String>, multi: Boolean, checked: BooleanArray,
        factory: (Int) -> Pair<com.gokhan.arkaekran.core.Page, Map<String, String>>,
        onPick: (Int) -> Unit, groups: List<String>?, onOk: () -> Unit,
    ) {
        val list = android.widget.ListView(this)
        val live = object : android.util.LruCache<Int, AnimThumb>(36) {}
        lateinit var dialog: AlertDialog
        // Satırlar: >= 0 süs numarası, -1 genel başlık, <= -2 grup başlığı (-2 - grup sırası)
        val rows = ArrayList<Int>()
        val groupNames = ArrayList<String>()
        val groupItems = ArrayList<List<Int>>()
        if (groups != null) {
            if (multi) rows.add(-1)
            var last: String? = null
            for (i in options.indices) {
                val g = groups.getOrElse(i) { "" }
                if (g != last) { groupNames.add(g); groupItems.add(ArrayList()); rows.add(-2 - (groupNames.size - 1)); last = g }
                (groupItems.last() as ArrayList<Int>).add(i); rows.add(i)
            }
        } else { if (multi) rows.add(-1); for (i in options.indices) rows.add(i) }
        lateinit var adapter: android.widget.BaseAdapter
        fun headerButton(text: String, action: () -> Unit) = Button(this).apply {
            this.text = text; textSize = 12f; isAllCaps = false
            setPadding(dp(8), 0, dp(8), 0); minHeight = 0; minimumHeight = dp(34)
            setOnClickListener { action(); adapter.notifyDataSetChanged() }
        }
        adapter = object : android.widget.BaseAdapter() {
            override fun getCount() = rows.size
            override fun getItem(position: Int) = rows[position]
            override fun getItemId(position: Int) = position.toLong()
            override fun getView(pos: Int, convertView: android.view.View?, parent: android.view.ViewGroup?): android.view.View {
                val code = rows[pos]
                if (code < 0) {
                    val head = LinearLayout(this@MainActivity)
                    head.orientation = LinearLayout.HORIZONTAL
                    head.gravity = android.view.Gravity.CENTER_VERTICAL
                    head.setPadding(dp(10), dp(8), dp(10), dp(4))
                    head.setBackgroundColor(if (code == -1) 0xFF2C2C2E.toInt() else 0xFF1C1C1E.toInt())
                    val label = android.widget.TextView(this@MainActivity)
                    label.textSize = if (code == -1) 14f else 15f
                    label.setTypeface(null, android.graphics.Typeface.BOLD)
                    label.setTextColor(if (code == -1) 0xFFF5F5F7.toInt() else 0xFFFF9F0A.toInt())
                    if (code == -1) {
                        label.text = "Hepsi"
                        head.addView(label, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                        head.addView(headerButton("Tümünü seç") { checked.fill(true) })
                        head.addView(headerButton("Seçimi kaldır") { checked.fill(false) })
                    } else {
                        val g = -2 - code
                        val items = groupItems[g]
                        label.text = if (multi) "${groupNames[g]}  (${items.count { checked[it] }}/${items.size})" else "${groupNames[g]}  (${items.size})"
                        head.addView(label, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                        if (multi) {
                            head.addView(headerButton("Tümü") { items.forEach { checked[it] = true } })
                            head.addView(headerButton("Hiçbiri") { items.forEach { checked[it] = false } })
                        }
                    }
                    return head
                }
                val position = code
                val row = LinearLayout(this@MainActivity)
                row.orientation = LinearLayout.HORIZONTAL
                row.gravity = android.view.Gravity.CENTER_VERTICAL
                row.setPadding(dp(10), dp(6), dp(10), dp(6))
                val image = android.widget.ImageView(this@MainActivity)
                image.setImageBitmap(live.getOrPut(position) { AnimThumb(factory(position)) }.bitmap)
                row.tag = position
                row.addView(image, LinearLayout.LayoutParams(dp(150), dp(112)))
                val name = android.widget.TextView(this@MainActivity)
                name.text = options[position]
                name.textSize = 15f
                name.setTextColor(0xFFF5F5F7.toInt())
                name.setPadding(dp(12), 0, dp(8), 0)
                row.addView(name, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                if (multi) {
                    val box = CheckBox(this@MainActivity)
                    box.isChecked = checked[position]
                    box.isClickable = false
                    box.isFocusable = false
                    row.addView(box)
                }
                return row
            }
        }
        list.adapter = adapter
        list.setOnItemClickListener { _, _, pos, _ ->
            val i = rows[pos]
            if (i < 0) return@setOnItemClickListener
            if (multi) { checked[i] = !checked[i]; adapter.notifyDataSetChanged() }
            else { onPick(i); dialog.dismiss() }
        }
        val builder = AlertDialog.Builder(this).setTitle(title).setView(list)
        if (multi) builder.setPositiveButton("Tamam") { _, _ -> onOk() } else builder.setNegativeButton("Kapat", null)
        dialog = builder.create()
        val handler = android.os.Handler(android.os.Looper.getMainLooper())
        val tick = object : Runnable {
            override fun run() {
                for (c in 0 until list.childCount) {
                    val row = list.getChildAt(c) as? LinearLayout ?: continue
                    val pos = row.tag as? Int ?: continue
                    val img = row.getChildAt(0) as? android.widget.ImageView ?: continue
                    live.get(pos)?.let { it.render(); img.invalidate() }
                }
                handler.postDelayed(this, 70)
            }
        }
        dialog.setOnDismissListener { handler.removeCallbacks(tick) }
        dialog.show()
        handler.post(tick)
    }

    private fun LinearLayout.multi(label: String, key: String, options: List<String>, def: Int, groups: List<String>? = null, thumb: ((Int) -> Pair<com.gokhan.arkaekran.core.Page, Map<String, String>>)? = null) {
        lateinit var button: Button
        fun update() {
            button.text = "$label:  " + when (env.getInt("$key.mod", 0)) {
                1 -> "Sırayla (${count(key, options.size)})"
                2 -> "Rastgele (${count(key, options.size)})"
                else -> options[env.getInt(key, def).mod(options.size)]
            }
        }
        button = button("") {
            thumbScope = key
            AlertDialog.Builder(context).setTitle(label)
                .setItems(arrayOf("Tek bir tane seç", "İşaretlediklerimi sırayla oynat", "İşaretlediklerimi rastgele oynat")) { _, mode ->
                    if (mode == 0) {
                        if (thumb != null) {
                            previewDialog(label, options, false, BooleanArray(options.size), thumb, { i -> env.putInt("$key.mod", 0); env.putInt(key, i); update() }, groups, {})
                        } else AlertDialog.Builder(context).setTitle(label).setItems(options.toTypedArray()) { _, i ->
                            env.putInt("$key.mod", 0); env.putInt(key, i); update()
                        }.show()
                    } else if (thumb != null) {
                        val marked = set("$key.sec")
                        val checked = BooleanArray(options.size) { marked.isEmpty() || it.toString() in marked }
                        previewDialog("Hangileri?", options, true, checked, thumb, {}, groups, {
                            env.put("$key.sec", checked.indices.filter { checked[it] }.joinToString(","))
                            env.putInt("$key.mod", mode)
                            update()
                        })
                    } else {
                        val marked = set("$key.sec")
                        val checked = BooleanArray(options.size) { marked.isEmpty() || it.toString() in marked }
                        AlertDialog.Builder(context).setTitle("Hangileri?")
                            .setMultiChoiceItems(options.toTypedArray(), checked) { _, i, on -> checked[i] = on }
                            .setPositiveButton("Tamam") { _, _ ->
                                env.put("$key.sec", checked.indices.filter { checked[it] }.joinToString(","))
                                env.putInt("$key.mod", mode)
                                update()
                            }.show()
                    }
                }.show()
        }
        update()
    }

    private fun count(key: String, all: Int) = set("$key.sec").size.let { if (it == 0) "hepsi" else "$it tane" }

    private fun LinearLayout.slider(label: String, key: String, def: Int, min: Int, max: Int, unit: String) {
        val text = title("", 14f)
        fun update(v: Int) { text.text = "$label:  $v $unit" }
        val bar = SeekBar(context)
        bar.min = min
        bar.max = max
        bar.progress = env.getInt(key, def)
        update(bar.progress)
        bar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(s: SeekBar, value: Int, fromUser: Boolean) {
                if (fromUser) env.putInt(key, value)
                update(value)
            }
            override fun onStartTrackingTouch(s: SeekBar) {}
            override fun onStopTrackingTouch(s: SeekBar) {}
        })
        add(bar)
    }

    private fun LinearLayout.field(label: String, key: String, def: String, multiline: Boolean = false) {
        title(label, 13f)
        val edit = EditText(context)
        edit.setText(env.get(key, def))
        edit.setTextColor(0xFFFFFFFF.toInt())
        edit.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or (if (multiline) InputType.TYPE_TEXT_FLAG_MULTI_LINE else 0)
        if (multiline) edit.minLines = 4
        edit.background = rounded(Col.DARK)
        edit.setPadding(dp(14), dp(12), dp(14), dp(12))
        edit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable) { env.put(key, s.toString()) }
        })
        add(edit)
    }

    private fun LinearLayout.toggle(label: String, key: String, def: String) {
        val view = Switch(context)
        view.text = label
        view.textSize = 15f
        view.setTextColor(0xFFF5F5F7.toInt())
        view.isChecked = env.get(key, def) == "1"
        view.setPadding(dp(14), dp(12), dp(14), dp(12))
        view.background = rounded(Col.DARK)
        view.setOnCheckedChangeListener { _, checked -> env.put(key, if (checked) "1" else "0") }
        add(view)
    }

    private companion object {
        const val PICK = 3
        const val BACKUP = 4
        const val RESTORE = 5
        const val AVATAR = 6
    }
}
