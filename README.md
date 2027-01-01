# Mancing Perkoro

Permainan mancing dan kehidupan desa daring untuk Android, dibangun dengan Godot 4.

Pemain masuk, berjalan di dunia kecil, memancing di lima kolam, berbicara dengan pemain lain, berteman, membeli peralatan, menanam, dan beternak. Seluruh teks permainan ditulis dalam bahasa Indonesia.

## Fitur

- Lima kolam dengan jenis ikan dan tingkat berbeda, kota dengan toko, dan ladang dengan sembilan petak serta kandang hewan.
- Menu utama setelah masuk: Profil, Teman, Chat, Peta/Area, Keranjang, Gudang, Toko, Pengaturan, dan Keluar.
- Alur mancing lengkap: lempar, tunggu, tarik, dapat ikan. Sembilan jenis ikan, pengalaman, tingkat, gelar, keranjang yang membesar, dan penjualan hasil tangkapan.
- Toko menjual joran, umpan, pakaian, rambut, wajah, bibit, dan hewan. Beli dengan uang, pakai yang dimiliki.
- Teman: cari pemain, kirim dan jawab permintaan, buka profil, pesan langsung dengan jumlah belum dibaca.
- Pertanian: beli bibit, tanam, siram, panen tiga tanaman dengan waktu tumbuh nyata. Kandang: beli kambing, beri makan, ambil susu setelah siklus selesai.
- Chat gelembung di atas kepala pemain sekitar lima detik, riwayat chat, dan pesan langsung. Pesan lewat server dengan pembatasan laju.
- Peta dan posisi disimpan di server.
- Tampilan lanskap, HUD menyesuaikan tinggi layar, aman dari takik dan potongan layar.
- Seluruh gambar berasal dari aset PNG; kode hanya menempatkan, menggerakkan, dan menyusun gambar serta menulis teks.
- APK dibangun dan dipublikasikan ke GitHub Releases melalui GitHub Actions.

## Unduh

APK terbaru tersedia di halaman [Releases](../../releases): `MancingPerkoro.apk`.

## Akun dan server

Aplikasi terhubung ke server Mancing Perkoro di
`https://mancing-perkoro-server.mancingperkoro.workers.dev`. Alamat itu tertanam di aplikasi, pemain tidak perlu mengisi apa pun. Saat pertama kali membuka, pemain mengetik nama pengguna dan kata sandi, lalu menekan Daftar. Pada pembukaan berikutnya, menekan Masuk.

Aturan akun:

- Nama pengguna: 3 sampai 16 karakter, hanya huruf, angka, dan garis bawah. Setiap nama pengguna hanya dapat dipakai sekali, tanpa memperhatikan huruf besar kecil.
- Kata sandi: minimal 4 karakter.
- Tidak ada email, langkah verifikasi, atau kolom lain.

Server adalah satu Cloudflare Worker dengan dua kelas Durable Object: satu ruang akun yang menyimpan akun, hash kata sandi, token, dan seluruh data pemain, serta satu ruang per peta yang menangani kehadiran, gerakan, siaran chat, dan mancing. Hasil tangkapan ikan, pengalaman, waktu tumbuh, harga, dan penjualan diputuskan di server, sehingga klien yang diubah tidak dapat membuat ikan atau uang. Ekonomi tidak memiliki pembelian koin, isi ulang, bonus harian, atau hadiah uang.

### Menjalankan server lokal

```bash
cd server
npm install
npx wrangler dev
```

### Men-deploy server

Gunakan akun Cloudflare sendiri. Jangan simpan token, kata sandi, atau alamat server pribadi di repositori.

```bash
cd server
npm install
export CLOUDFLARE_API_TOKEN=...
export CLOUDFLARE_ACCOUNT_ID=...
npx wrangler deploy
```

### Membangun dari sumber

Membutuhkan Godot 4.8.

```bash
godot --headless --import .
godot --headless --export-release "Android" build/MancingPerkoro.apk
cd server && npm test
```

## Tata letak proyek

```
project.godot            Konfigurasi Godot
export_presets.cfg       Preset ekspor Android
scenes/                  Berkas scene
scripts/                 Skrip GDScript (autoload, layar, dunia)
assets/                  Aset PNG dan suara
server/                  Cloudflare Worker + Durable Object
docs/releases/           Catatan rilis
.github/workflows/       Alur kerja GitHub Actions
```

## Lisensi

MIT, lihat [LICENSE](LICENSE). Aset pihak ketiga memiliki lisensi sendiri; lihat [THIRD_PARTY_ASSETS.md](THIRD_PARTY_ASSETS.md).
