# Buckshot Roulette Plugin (PaperMC 26.3)

Plugin minigame bergaya **Buckshot Roulette** multiplayer untuk Minecraft Paper **26.3** (Java 25).

## Fitur
- **Multiplayer (2–8 pemain)**: Sistem giliran bergantian (*turn-based*).
- **Arena & Kursi Tetap**: Admin bisa menentukan lokasi kursi mengelilingi meja dan lokasi lobi. Pemain otomatis duduk di kursi selama permainan berlangsung dan kembali ke lobi saat tereliminasi/selesai.
- **GUI Pilih Target**: Klik kanan **Shotgun**, **Borgol**, atau **Adrenalin** untuk membuka GUI kepala pemain (termasuk tombol *Tembak Diri Sendiri* untuk Shotgun), atau tetap bisa klik kanan langsung ke pemain.
- **Dukungan Resource Pack (`CustomModelDataComponent`)**: Setiap item otomatis mendapat nilai `float` (dari `config.yml`) dan `string` (`shotgun`, `handcuffs`, dll.) untuk model kustom Paper 26.3.
- **Peluru Live & Blank**: Diacak setiap ronde, jumlah *Live* dan *Blank* diumumkan lewat Title & chat.
- **Aturan Self-Shot**: Menembak diri sendiri dengan peluru *Blank* memberikan giliran tambahan.
- **Item Taktis**:
  - **Shotgun**: Buka GUI pilih target (lawan / diri sendiri) atau klik kanan pemain langsung.
  - **Kaca Pembesar**: Mengintip peluru paling depan di chamber.
  - **Gergaji**: Menggandakan damage tembakan berikutnya (x2).
  - **Borgol**: Pilih lawan agar giliran berikutnya dilewati.
  - **Rokok**: Memulihkan +1 HP.
  - **Bir**: Membuang peluru paling depan dari chamber tanpa menembak.
  - **Inverter**: Membalik jenis peluru paling depan (`LIVE` ↔ `BLANK`).
  - **Adrenalin**: Pilih lawan untuk mencuri 1 item acak miliknya.

## Perintah
**Pemain (`buckshot.play`):**
- `/buckshot join` — Masuk ke lobi permainan.
- `/buckshot leave` — Keluar dari permainan/lobi.
- `/buckshot start` — Memulai permainan.
- `/buckshot status` — Melihat daftar pemain dan sisa nyawa.

**Admin (`buckshot.admin`):**
- `/buckshot setlobby` — Menentukan lokasi lobi / titik kembali setelah game selesai.
- `/buckshot addseat` — Menambahkan posisi kursi arena sesuai posisi & arah pandang Anda.
- `/buckshot seats` — Melihat jumlah kursi yang sudah terpasang.
- `/buckshot clearseats` — Menghapus semua kursi arena.
- `/buckshot stop` — Menghentikan permainan paksa.

## Cara Build
Pastikan **JDK 25** dan **Maven** sudah terinstal, lalu jalankan:

```bash
mvn clean package
```

File `.jar` hasil build akan tersedia di folder `target/`.
