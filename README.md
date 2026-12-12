# Arka Ekran — Xiaomi 17 Pro Max

Telefonun arka ekranı için tek uygulamada 84 sayfa. Bu uygulama Gökhan Ergün tarafından yapılmıştır.

![Önizleme](docs/onizleme.png)

*Resimler bilgisayarda üretilmiş örnek verili önizlemedir; telefonda yazı tipi biraz farklı görünür.*

## LED ve animasyonlar

![LED](docs/led.png)

- **LED Yazı Stüdyosu:** 22 efekt (kayan, yanıp sönen, nefes alan, dalga, daktilo, neon, glitch…), 14 renk modu, LED nokta stili, 5 hız, hazır mesajlar. Kaydır: sağ-sol efekt, yukarı-aşağı renk. Dokun: düğmeler.
- **LED Işık Efektleri:** 20 desen. Basılı tut: otomatik değişsin.
- **Emoji Gösterisi:** 8 grupta emoji, 10 animasyon. Dokun: sıradaki, yukarı-aşağı: grup, sağ-sol: animasyon, basılı tut: otomatik.
- **Piksel Animasyonlar** ve 10 **sayfa geçiş animasyonu**, otomatik gösteri modu.

Efektler kesilmesin istiyorsan *Arka ekran hep açık kalsın* seçeneğini aç.

## Kurulum

1. [Son sürümden](../../releases/tag/son-surum) `ArkaEkran.apk` dosyasını indirip kur.
2. **Shizuku** uygulamasını kur ve başlat (Geliştirici seçenekleri → Kablosuz hata ayıklama ile, bilgisayarsız). Telefon yeniden başlayınca Shizuku'yu tekrar başlatman gerekir.
3. Arka Ekran'ı aç → **Shizuku izni ver** → telefonun kilidi açıkken **Arka ekrana gönder**.
4. Kapanıyorsa uygulama ayarlarından *Otomatik başlatma*yı aç, pil tasarrufunu *Kısıtlama yok* yap.

Shizuku olmadan **Bu ekranda dene** ile bütün sayfaları ön ekranda deneyebilirsin.

## Kullanım

- Sola / sağa kaydır veya alttaki `‹ ›`: sayfa değiştir
- Ortadaki düğme veya yukarı kaydırma: kategori menüsü
- Oyunlarda ve bildirimlerde kaydırma sayfaya gider; sayfa değiştirmek için `‹ ›` kullan

## Sayfalar

| Kategori | İçerik |
|---|---|
| Saat | Dijital, analog, dev rakamlar, yazıyla, ikili, dünya saatleri, takvim, zaman ilerlemesi, gün sayacı |
| Telefon | Pil, müzik kontrol, bildirimler, selfie kamera, sistem bilgisi |
| Araçlar | Kronometre, geri sayım, pomodoro, hesap makinesi, fener, pusula, su terazisi, hız, adım, ışık ölçer, zikirmatik, sayaç, skor, metronom, tempo, cetvel, hesap bölüşme |
| Oyunlar | Yılan, 2048, XOX, hafıza, zıplayan top, tuğla kırma, mayın tarlası, 15 yapboz, renk hafızası, refleks |
| Şans | Zar, yazı tura, çarkıfelek, rastgele sayı, sihirli küre, atasözleri, ne yesem |
| Eğlence | Meraklı gözler, sanal evcil |
| Ekran | Fotoğraf çerçevesi, isim kartı, kayan yazı, matrix, yıldızlar, havai fişek, akvaryum, dalgalar, nefes egzersizi |

## Bilinmesi gerekenler

- Henüz gerçek bir cihazda denenmedi. HyperOS sürümüne göre arka ekrana açılma davranışı değişebilir.
- "Arka ekran hep açık" seçeneği pili hızlı tüketir.
- İnternet izni yoktur; bildirimler yalnızca ekranda gösterilir, kaydedilmez.

## Geliştirme

Sayfalar `core/` içinde saf Kotlin'dir. Yeni sayfa: `Page` sınıfından türet, `Deck.kt` içindeki listeye ekle.
`tools/preview.sh` çekirdeği telefonsuz sınar ve önizleme resimlerini üretir.

## Teşekkür

Arka ekrana Shizuku ile açılma yöntemi için [mi-back-screen](https://github.com/totallynotkasai/mi-back-screen) (MIT) ve [xiaomi-rear-vibe](https://github.com/ranshuo-ICer/xiaomi-rear-vibe) projelerinin notlarından yararlanıldı.
