# CoachBook

Aplikasi web pemesanan pelatih olahraga berbasis Spring Boot dan Thymeleaf. Proyek UAS Pemrograman Java Web dan Enterprise (PG191), lanjutan backend UTS.

| Dokumen | Isi |
|---|---|
| [`docs/PLAN.md`](docs/PLAN.md) | ketentuan UAS, aturan bisnis, endpoint, langkah kerja |
| [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md) | arsitektur, login, pembayaran, deploy |
| [`docs/DATABASE.md`](docs/DATABASE.md) | ERD dan tabel |
| [`docs/FLOWS.md`](docs/FLOWS.md) | sequence diagram setiap alur |
| [`site/`](site/) | panduan brand dan wireframe (buka `site/wireframe/index.html`) |

## Status

| Bagian | Status |
|---|---|
| Backend master: Sport, Venue, Coach (+ jadwal ketersediaan), Customer | selesai |
| Backend transaksi 1: paket latihan | selesai |
| Backend transaksi 2: booking (slot, bentrok jadwal, status) | selesai |
| Backend transaksi 3: pembayaran (mockpay, webhook HMAC, kedaluwarsa, cek status) | selesai |
| mockpay (gateway tiruan) | selesai |
| Coach terdekat (backend) | selesai |
| Frontend: layout, login Google, peran, mode demo | selesai |
| Frontend admin: 4 master (olahraga, lapangan, coach dengan jadwal mingguan, pelanggan) | selesai |
| Frontend admin: paket latihan, booking, pembayaran | selesai |
| Frontend: area customer, area coach, coach terdekat dengan peta | selesai |
| Data contoh, profil `seed`, workflow GitHub Actions, manifest homelab | selesai (`docs/` dan repo homelab-platform, `apps/coachbook/DEPLOY.md`) |
| Deck presentasi, script demo, tanya jawab | selesai (`site/index.html`) |

## Menjalankan

```sh
cp .env.example .env              # sekali saja; isi rahasia di sini
docker compose up -d --build      # MySQL 8.4, backend, mockpay, frontend
curl -H "Authorization: Bearer $(scripts/token.sh ADMIN)" http://localhost:8090/sport/getAll
docker compose down               # berhenti, data tetap ada; tambah -v untuk menghapus data
```

| Layanan | Alamat di laptop |
|---|---|
| backend | http://localhost:8090 (semua endpoint kecuali health check wajib `Authorization: Bearer <JWT>`) |
| MySQL | `localhost:3317`, database `coachbook` |
| frontend | http://localhost:8080 (profil `demo`: tiga akun contoh tanpa Google) |
| mockpay | http://localhost:8095 (daftar tagihan; halaman bayar di `/checkout/{providerRef}`) |

Profil `dev` (bawaan di compose) mengisi data contoh: 4 olahraga, 6 lapangan, 7 coach dengan jadwalnya, 10 paket, dan 5 pelanggan.

## Endpoint

Pola yang sama untuk `sport`, `venue`, `coach`, `customer`, `package`:

| Method | URL |
|---|---|
| POST | `/{e}/add` |
| GET | `/{e}/getAll` |
| GET | `/{e}/getById/{id}` |
| PUT | `/{e}/update/{id}` |
| DELETE | `/{e}/deleteById/{id}` |
| GET, PUT | `/coach/{id}/availability` (seluruh jadwal mingguan sekaligus) |
| GET | `/package/getAll?sportId=&activeOnly=` (katalog per olahraga) |
| GET | `/coach/nearest?venueId=&latitude=&longitude=&sportId=&limit=` (coach terdekat, lihat di bawah) |

Booking memakai pola yang sama ditambah:

| Method | URL | Isi |
|---|---|---|
| GET | `/booking/slots?packageId=&date=` | slot per 30 menit, yang terisi ditandai |
| GET | `/booking/getAll?date=` | admin semua, customer miliknya, coach sesinya |
| PUT | `/booking/updateStatus/{id}?status=&reason=` | hanya `CANCELLED` atau `COMPLETED`; `CONFIRMED` datang dari pembayaran |

Paket dibuat cukup dengan id relasinya (`{"coach":{"coachId":3},"sport":{"sportId":2},"venue":{"venueId":3},...}`); backend mengganti id itu dengan data lengkap, membuat nomor `PKT-yyyyMMdd-<id>`, dan menolak coach atau olahraga nonaktif, durasi di luar 30 sampai 240 menit (kelipatan 15), harga tidak bulat, dan peserta melebihi batas olahraga. Coach, olahraga, dan lapangan yang masih dipakai paket tidak bisa dihapus.

Booking dibuat dengan `{"trainingPackage":{"packageId":1},"bookingDate":"2027-01-09","startTime":"07:00","participants":1}`. Coach, lapangan, durasi, dan harga disalin dari paket. Backend menolak jam yang bukan kelipatan 30 menit, jam yang sudah lewat, jam di luar jadwal coach atau jam buka lapangan, coach yang sudah punya sesi di jam itu, dan lapangan yang semua court-nya terpakai. Dua permintaan bersamaan untuk slot yang sama hanya meloloskan satu (`docs/FLOWS.md` bagian 4).

`POST /booking/add` juga membuat payment pertama dan mengembalikan `payment[0].checkoutUrl` dari mockpay. Booking menjadi `CONFIRMED` setelah mockpay mengabari lewat webhook.

| Method | URL | Isi |
|---|---|---|
| POST | `/payment/add` | `{"booking":{"bookingId":1},"method":"VA"}`: payment yang masih terbuka, atau percobaan baru (maksimal 3) |
| GET | `/payment/getAll?status=`, `/payment/getById/{id}`, `/payment/{id}/events` | daftar, detail, riwayat event |
| POST | `/payment/checkStatus/{id}` | tanya mockpay langsung, untuk webhook yang hilang |
| POST | `/payment/webhook` | dari mockpay, tanpa JWT, wajib `X-Timestamp` dan `X-Signature` |

Coach terdekat (`GET /coach/nearest?venueId=4&sportId=3`, boleh dipanggil semua peran termasuk publik) menghitung jarak garis lurus dari lapangan acuan ke lapangan setiap paket aktif. Coach atau olahraga nonaktif dan lapangan tanpa koordinat dilewati; coach yang punya paket di beberapa lapangan muncul sekali, di lapangan terdekatnya. Respons berisi `venue` (lapangan acuan, untuk marker peta) dan `nearest[]` berisi `coach`, `trainingPackage`, dan `distanceKm`. Lapangan acuan tanpa koordinat ditolak dengan 400. Tanpa `venueId`, titik awalnya bisa posisi pengunjung (`?latitude=-6.262&longitude=106.813`), dan `venue` di respons kosong.

Semua nomor (`CUS-0001`, `PKT-20261201-0001`, `BKG-20270109-0001`) diambil dari id baris, jadi dua permintaan bersamaan tidak bisa mendapat nomor yang sama.

Sukses 200 dengan `Status`; kesalahan input 400, token tidak ada atau tidak sah 401, peran tidak boleh 403 (pesannya menyebut alasan), error lain 500, semuanya berbentuk `{"status": {"responseCode", "responseMessage"}}`.

## Login dan frontend

Frontend (`frontend/`, port 8080) memakai sesi untuk browser dan JWT HS256 5 menit untuk memanggil backend (`docs/ARCHITECTURE.md` bagian 2).

| Profil | Cara masuk |
|---|---|
| `demo` (bawaan di compose) | tiga tombol di halaman masuk: Admin, Coach (Made, id 1), Pelanggan (Raka, id 1). Tanpa Google, untuk pengujian dan E2E |
| tanpa `demo` | login Google. Isi `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, dan `COACHBOOK_ADMIN_EMAILS` (email admin, pisahkan dengan koma) di `.env`, lalu kosongkan `FRONTEND_PROFILES`. Redirect URI di Google Console: `http://localhost:8080/login/oauth2/code/google` |

Pengguna memilih mode Pelanggan atau Coach dulu, lalu Google. Email admin selalu masuk sebagai admin. Mode Coach hanya diterima jika emailnya ada di data coach dan coach itu aktif; kalau tidak, halaman masuk menjelaskan alasannya dan menawarkan masuk sebagai pelanggan.

### Halaman admin master

| URL | Isi |
|---|---|
| `/admin/sport`, `/admin/venue`, `/admin/coach`, `/admin/customer` | tabel dengan pencarian (lapangan: filter kota, coach: filter olahraga), tombol Ubah, dan Hapus dengan dialog konfirmasi |
| `.../baru`, `.../{id}/ubah` | form; isian wajib ditandai di HTML, aturan lainnya diperiksa backend dan pesannya tampil di atas form dengan isian yang tetap terisi |

Jadwal mingguan coach diisi satu baris per hari, misalnya `06:00-11:00, 15:00-18:00`, dan dikosongkan untuk hari libur. Coach disimpan lebih dulu, lalu jadwalnya; jika jadwal ditolak (misalnya bentrok) form dibuka lagi pada coach yang sudah tersimpan dengan pesan dan jam yang tadi diketik. Hapus data yang masih dipakai (olahraga, lapangan, coach, atau pelanggan dengan booking) ditolak backend dan alasannya tampil sebagai pesan.

### Halaman admin transaksi

| URL | Isi |
|---|---|
| `/admin/paket` | daftar paket dengan filter olahraga; form memakai kotak ketik dengan daftar (coach, olahraga, lapangan) yang mengirim id-nya |
| `/admin/booking` | daftar dengan filter tanggal, status, dan pelanggan; tombol Tandai selesai dan Hapus muncul hanya jika status mengizinkan |
| `/admin/booking/baru` | dua langkah: pilih pelanggan, paket, dan hari; lalu pilih jam dari slot kosong (jam yang terisi tidak bisa dipilih) |
| `/admin/booking/{id}` | detail, pindah jadwal, batalkan dengan alasan, tandai selesai, hapus, dan riwayat pembayarannya |
| `/admin/pembayaran` | daftar dengan filter status (termasuk "Perlu refund"); detail menampilkan riwayat event webhook dan cek status beserta isi aslinya, dan tombol Cek status ke mockpay |

Pembayaran tidak bisa diubah atau dihapus dari sini; ia berubah hanya lewat hasil dari mockpay.

## Token dan pengujian endpoint

Backend menerima JWT HS256 yang ditandatangani dengan `JWT_SECRET` (penjelasan di `docs/ARCHITECTURE.md` bagian 2).

```sh
scripts/token.sh ADMIN            # admin
scripts/token.sh CUSTOMER 1       # customer dengan customerId 1
scripts/token.sh COACH 1          # coach dengan coachId 1
scripts/token.sh PUBLIC           # pengunjung
```

| Peran | Boleh |
|---|---|
| `SYSTEM` | hanya `POST /auth/resolve`, dipakai frontend sesaat setelah Google mengembalikan email |
| `PUBLIC`, `CUSTOMER`, `COACH`, `ADMIN` | membaca olahraga, lapangan, coach, jadwal coach, paket |
| `CUSTOMER` | membaca dan mengubah data pelanggannya sendiri (email tetap); membuat, melihat, dan membatalkan booking sendiri yang belum dibayar |
| `CUSTOMER` | membayar booking sendiri, melihat dan mengecek status pembayarannya |
| `COACH` | melihat booking sesinya dan menandainya selesai setelah jam mulai |
| tanpa token | hanya `POST /payment/webhook`, dijaga tanda tangan HMAC |
| `ADMIN` | semua |

Koleksi request ada di `slumber.yml`, satu profil per peran. Setiap request membuat token baru lewat `scripts/token.sh`.

```sh
slumber                                   # TUI
slumber request customer_get_other -p customer   # CLI: customer 1 membaca data customer 2, hasilnya 403
slumber request booking_cancel -p customer -o booking_id=3   # ganti nilai profil dengan -o
```

Memicu hasil pembayaran tanpa membuka halaman mockpay (penjelasan lengkap di `docs/ARCHITECTURE.md` bagian 4):

```sh
scripts/webhook.sh mp_1a2b3c4d5e paid 350000              # webhook bertanda tangan, seperti mockpay
scripts/webhook.sh mp_1a2b3c4d5e paid 350000 evt_demo1    # kirim dua kali: DUPLICATE
TIMESTAMP=$(( $(date +%s) - 600 )) scripts/webhook.sh mp_1a2b3c4d5e paid 350000   # 401
```

## Test

```sh
mvn verify                         # backend dan mockpay
```

Backend termasuk test integrasi dengan MySQL 8.4 sungguhan lewat Testcontainers, jadi Docker harus berjalan. Dengan OrbStack, arahkan Testcontainers ke socket-nya:

```sh
DOCKER_HOST=unix://$HOME/.orbstack/run/docker.sock mvn verify
```
