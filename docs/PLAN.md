# Plan UAS: CoachBook

**CoachBook: Aplikasi Web Pemesanan Pelatih Olahraga Berbasis Spring Boot dan Thymeleaf**
*Kelola paket latihan, booking jadwal, dan temukan pelatih terdekat.*

Status: draf 1, menunggu review. Setiap langkah di bawah berhenti untuk direview sebelum langkah berikutnya dimulai.

## 1. Ketentuan UAS dan cara memenuhinya

Sumber: deck Pertemuan 16 (UAS) dan soal praktik UTS Pertemuan 8.

| Ketentuan | Sumber | Rencana CoachBook |
|---|---|---|
| Lanjutan backend UTS menjadi full-stack (Spring Boot + Thymeleaf) | P16 slide 5 | backend UTS (`week08-uts`) dipindah ke repo ini sebagai `backend/`, ditambah `frontend/` |
| 3 data master, CRUD backend (add, getAll, getById, update, deleteById) dan frontend (tambah, tampil, ubah, hapus) | P16 slide 6 | 4 master: Sport, Venue, Coach (dari UTS) dan Customer (baru) |
| Master minimal 5 atribut | P8 soal praktik | semua master 6 sampai 8 atribut |
| 2 data transaksi: relasi `@ManyToOne` ke master, nomor transaksi, validasi relasi, CRUD backend dan frontend | P16 slide 6 | TrainingPackage (paket latihan) dan Booking |
| Backend: entity, controller, service, repository; response `Status` konsisten; uji Postman | P16 slide 6 | pola UTS dipertahankan; uji endpoint dengan Slumber (`slumber.yml`, HTTP client seperti Postman), token dari `scripts/token.sh` |
| Frontend: pilihan relasi (datalist), tabel relasi, modal konfirmasi hapus, notifikasi | P16 slide 6 | layout menu samping seperti contoh dosen P14, datalist dengan hidden id, toast |
| Integrasi RestTemplate GET, POST, PUT, DELETE | P16 slide 6 | satu `BackendClient`, satu `*Process` per entitas |
| Git (opsional, nilai tambah) | P16 slide 6, 9 | repo terpisah, commit kecil per fitur |
| Presentasi: gambaran sistem, ERD, demo master lalu transaksi, penjelasan satu alur kode, bukti Postman, riwayat commit | P16 slide 7 | situs presentasi statis di `site/` |
| Persiapan: JDK, Maven, Eclipse, MySQL/XAMPP, Postman | P16 slide 9 | MySQL 8 lewat Docker (dosen mengizinkan selama bisa dijelaskan); Slumber sebagai pengganti Postman, siap dijelaskan jika ditanya |

Catatan: deck menyebut "3 entitas" master. CoachBook memakai 4 (Customer ditambahkan untuk Booking). Ini melebihi syarat, bukan kurang; perlu dipastikan saat menjawab pertanyaan ke dosen.

## 2. Pengguna dan alur utama

Login dengan Google. Peran ditentukan dari email (detail di `ARCHITECTURE.md` bagian 2):

- **Admin** mengelola semua master dan transaksi.
- **Coach** melihat jadwalnya sendiri dan menandai sesi selesai.
- **Customer** melihat paket, mencari coach terdekat, booking, dan membayar (pembayaran tiruan lewat mockpay).

```mermaid
flowchart TB
  A[Master: Sport, Venue, Coach, Customer] --> B[Transaksi 1: TrainingPackage<br/>coach + sport + venue, durasi, harga]
  B --> C[Transaksi 2: Booking<br/>customer + paket, tanggal, jam]
  C --> P[Transaksi 3: Payment<br/>tagihan mockpay, hasil lewat webhook]
  P --> D[Booking CONFIRMED, lalu COMPLETED oleh coach]
  A --> E[Bonus: coach terdekat dari sebuah venue + peta]
```

## 3. Rancangan data (ERD)

```mermaid
erDiagram
  SPORT ||--o{ TRAINING_PACKAGE : "dilatih di"
  COACH ||--o{ TRAINING_PACKAGE : menawarkan
  VENUE ||--o{ TRAINING_PACKAGE : bertempat
  CUSTOMER ||--o{ BOOKING : memesan
  TRAINING_PACKAGE ||--o{ BOOKING : dipesan
  COACH ||--o{ COACH_AVAILABILITY : "bisa mengajar"

  SPORT {
    Long sportId PK
    String sportName UK
    String category "INDOOR atau OUTDOOR"
    String description
    Integer minPlayers
    Integer maxPlayers
    Boolean active
    String themeColor "aksen per olahraga"
    String icon "surf, skate, soccer, swim"
  }
  VENUE {
    Long venueId PK
    String venueName
    String address
    String city
    Double latitude
    Double longitude
    String gmapsUrl
    String phoneNumber
    Integer courtCount "jumlah lapangan, sesi bersamaan"
    LocalTime openTime
    LocalTime closeTime
  }
  COACH_AVAILABILITY {
    Long availabilityId PK
    Long coachId FK
    Integer dayOfWeek "1 Senin sampai 7 Minggu"
    LocalTime startTime
    LocalTime endTime
  }
  COACH {
    Long coachId PK
    String coachName
    String phoneNumber
    String email UK
    Integer experienceYears
    Double rating
    String bio
    Boolean active
  }
  CUSTOMER {
    Long customerId PK
    String customerNumber UK "CUS-0001"
    String customerName
    String phoneNumber
    String email UK
    LocalDate dateOfBirth
    String gender
    String address
  }
  TRAINING_PACKAGE {
    Long packageId PK
    String packageNumber UK "PKT-yyyyMMdd-<id>"
    Long coachId FK
    Long sportId FK
    Long venueId FK
    String packageName
    Integer durationMinutes
    BigDecimal price
    Integer maxParticipants
    Boolean active
  }
  BOOKING {
    Long bookingId PK
    String bookingNumber UK "BKG-yyyyMMdd-<id>"
    Long customerId FK
    Long packageId FK
    LocalDate bookingDate
    LocalTime startTime
    LocalTime endTime "startTime + durationMinutes"
    Integer participants
    BigDecimal totalPrice
    String status
    String notes
  }
```

### Aturan bisnis (validasi relasi)

| Transaksi | Aturan | Pesan contoh |
|---|---|---|
| TrainingPackage | coach, sport, dan venue wajib ada dan aktif | `Coach with id 9 not found`, `Coach Andi is not active` |
| TrainingPackage | `durationMinutes` 30 sampai 240, `price` lebih dari 0 | |
| TrainingPackage | `maxParticipants` tidak melebihi `sport.maxPlayers` | |
| TrainingPackage | paket yang masih dipakai booking tidak bisa dihapus, hanya dinonaktifkan | `Package PKT-... is still used by 3 bookings` |
| Booking | customer dan paket wajib ada, paket harus aktif | |
| Booking | `bookingDate` tidak boleh di masa lalu | |
| Booking | `endTime` dihitung dari durasi paket | |
| Booking | jam booking harus berada di dalam jadwal ketersediaan coach hari itu dan di dalam jam buka lapangan | `Coach Made is not available on Sunday 07:00-08:30` |
| Booking | **bentrok jadwal**: coach yang sama tidak boleh punya booking lain yang jamnya tumpang tindih; lapangan menolak jika booking yang tumpang tindih sudah sebanyak `courtCount`. Booking CANCELLED dan EXPIRED tidak dihitung | `Coach Made already has a booking on 2027-01-10 07:00-08:30`, `Arena Kemang is full at 19:00-20:30 (3 of 3 courts)` |
| CoachAvailability | `startTime` sebelum `endTime`; rentang di hari yang sama untuk coach yang sama tidak boleh bertumpuk; mengubah jadwal tidak mengubah booking yang sudah ada | `10:00-12:00 overlaps 06:00-11:00 on Wednesday` |
| Booking | `participants` 1 sampai `package.maxParticipants` | |
| Booking | `totalPrice` = harga paket (per sesi) | |
| Booking | status hanya maju: PENDING_PAYMENT ke CONFIRMED (setelah bayar), EXPIRED, atau CANCELLED; CONFIRMED ke COMPLETED atau CANCELLED (diagram di `ARCHITECTURE.md`) | |
| Payment | hanya satu payment `PAID` per booking; event pembayaran yang sama hanya diproses sekali | |
| Master | Customer, Coach, Sport, Venue yang masih dipakai transaksi tidak bisa dihapus | `Coach Andi is still used by 2 packages` |

Nomor transaksi dibuat backend saat simpan dan tidak bisa diubah lewat update.

## 4. Endpoint backend

Pola UTS untuk setiap entitas `{e}` = `sport`, `venue`, `coach`, `customer`, `package`, `booking`:

| Method | URL | Hasil |
|---|---|---|
| POST | `/{e}/add` | `Status` |
| GET | `/{e}/getAll` | `{status, {e}: [...]}` |
| GET | `/{e}/getById/{id}` | `{status, {e}: [satu]}` |
| PUT | `/{e}/update/{id}` | `Status` |
| DELETE | `/{e}/deleteById/{id}` | `Status` |

Tambahan:

| Method | URL | Untuk |
|---|---|---|
| PUT | `/booking/updateStatus/{id}?status=CONFIRMED` | tombol konfirmasi, batal, selesai di daftar booking |
| GET | `/booking/slots?packageId=1&date=2027-01-10` | slot jam mulai untuk form booking: jadwal coach di hari itu dipotong jam buka lapangan, ditandai terisi jika bentrok coach atau lapangan penuh; langkah 30 menit |
| GET, PUT | `/coach/{id}/availability` | baca dan ganti seluruh jadwal mingguan seorang coach sekaligus (dari form coach) |
| GET | `/coach/nearest?venueId=1&sportId=2&limit=5` | bonus coach terdekat: coach yang punya paket aktif, diurutkan jarak venue paketnya dari venue acuan (rumus haversine, km); `sportId` opsional, `limit` bawaan 5 dan maksimal 20 |
| POST | `/auth/resolve` | frontend (peran SYSTEM) mengirim `{email, name, mode}`; jawabannya `identity` berisi `role`, `customerId` atau `coachId`. Email admin selalu ADMIN; mode coach butuh coach aktif dengan email itu; mode customer membuat customer jika belum ada |
| POST | `/payment/add` | bayar booking: mengembalikan payment yang masih terbuka, atau membuat percobaan baru setelah gagal atau kedaluwarsa (maksimal 3 per booking) |
| GET | `/payment/getAll?status=`, `/payment/getById/{id}`, `/payment/{id}/events` | daftar, detail, dan riwayat event; tanpa update dan delete karena payment hanya berubah lewat hasil dari gateway |
| POST | `/payment/webhook` | hasil pembayaran dari mockpay, wajib header `X-Timestamp` dan `X-Signature` |
| POST | `/payment/checkStatus/{id}` | rekonsiliasi: backend menanyakan status tagihan ke mockpay (POST karena bisa mengubah data) |

Semua endpoint kecuali webhook dan health check wajib header `Authorization: Bearer <JWT>`; peran yang boleh memanggil tiap endpoint ada di `backend/.../auth/SecurityConfig.java` dan `ARCHITECTURE.md` bagian 2.

Sukses 200, kesalahan input atau relasi 400 lewat `ServiceException`, error lain 500 dengan pesan generik. Sama seperti UTS.

## 5. Halaman frontend

Layout: menu samping (Master, Transaksi, Fitur) seperti contoh dosen P14, dengan tampilan CoachBook sendiri (sporty dan bold).

| Menu | Halaman |
|---|---|
| Dashboard | ringkasan: jumlah booking hari ini, booking terbaru, paket terpopuler |
| Master: Sport, Venue, Coach, Customer | daftar, tambah, detail, edit, hapus (modal) |
| Transaksi: Paket Latihan | daftar, tambah (datalist coach, sport, venue), detail, edit, hapus atau nonaktifkan |
| Transaksi: Booking | daftar dengan filter tanggal dan status, tambah (datalist customer dan paket, jam selesai dan harga terisi otomatis), detail, edit, ubah status, hapus |
| Fitur: Coach Terdekat | pilih venue dan sport, daftar coach dengan jarak, peta Leaflet (OpenStreetMap) dengan marker venue |

Peta butuh internet. Kalau internet mati saat presentasi, daftar jarak tetap tampil karena dihitung di backend.

## 6. Struktur repo

```
coachbook/
  backend/            Spring Boot REST API (dari UTS), port 8090
  frontend/           Spring Boot + Thymeleaf + login Google, port 8080
  mockpay/            gateway pembayaran tiruan, port 8095
  scripts/            token.sh (JWT pengujian), webhook.sh (webhook bertanda tangan)
  slumber.yml         koleksi request untuk bukti uji
  site/               situs presentasi statis: plan, brand, wireframe, deck, script demo
  docs/               PLAN.md, ARCHITECTURE.md, catatan keputusan
  compose.yml         MySQL 8, backend, frontend, mockpay
  .env.example        nama variabel rahasia tanpa isinya
  README.md
```

Port 8080 (frontend) dan 8090 (backend) mengikuti contoh dosen.

## 7. Pengujian

| Lapisan | Wajib | Isi |
|---|---|---|
| Slumber (rubrik menyebut Postman) | ya | `slumber.yml` semua endpoint plus kasus error utama: bentrok jadwal, relasi tidak ada, hapus master yang masih dipakai, token salah, peran salah |
| Unit test (JUnit + Mockito) | dari UTS | test UTS tetap jalan, ditambah service TrainingPackage dan Booking (validasi, bentrok jadwal, nomor transaksi, status) |
| E2E (Playwright) | opsional | satu skenario: tambah paket, booking, booking bentrok ditolak, konfirmasi |

## 8. Situs presentasi (`site/`)

Statis, dibuka langsung dari file atau `python -m http.server`, tanpa internet kecuali peta.

1. Beranda: judul, anggota, ringkasan
2. Plan: isi dokumen ini
3. Brand: logo, warna, tipografi, komponen
4. Wireframe: setiap halaman, low fidelity lalu high fidelity
5. Deck: urutan slide sesuai P16 slide 7 (gambaran sistem, ERD, arsitektur, demo flow, penjelasan satu alur kode, bukti uji Slumber, pengujian, riwayat commit)
6. Script demo dan persiapan tanya jawab

## 9. Langkah kerja (berhenti untuk review di setiap langkah)

| # | Langkah | Hasil yang direview |
|---|---|---|
| 0 | Plan | dokumen ini |
| 1 | Brand | 2 sampai 3 opsi logo dan palet warna sporty (surfing, skate, minisoccer, renang), dipilih satu |
| 2 | Wireframe | semua halaman di `site/wireframe/` |
| 3 | Fondasi: proyek baru (Spring Boot 3.5, struktur per fitur), compose (MySQL), Flyway; bawa entity, service, validasi, parser Google Maps, dan test dari UTS (UTS dianggap POC), tambah Customer dan CoachAvailability | backend jalan di Docker, CRUD master + test |
| 4 | Backend: TrainingPackage | endpoint + validasi + test + Slumber |
| 5 | Backend: Booking | endpoint + bentrok jadwal + status + test + Slumber |
| 6 | mockpay + Backend: Payment, webhook, kedaluwarsa, cek status, event booking | alur bayar dari halaman mockpay dan `scripts/webhook.sh` |
| 7 | Backend: coach terdekat | endpoint + test |
| 8 | Frontend: layout B+, login Google, peran, profil `demo` | login tiga peran |
| 9 | Frontend admin: 4 master | halaman CRUD master |
| 10 | Frontend admin: Paket Latihan, Booking, Payment | halaman CRUD transaksi |
| 11 | Frontend customer: katalog, booking, tagihan, booking saya | alur customer sampai bayar |
| 12 | Frontend coach: jadwal, tandai selesai | alur coach |
| 13 | Coach terdekat + peta | halaman fitur |
| 14 | Seeder, Slumber final, evidence, E2E opsional | data demo siap |
| 15 | Deck, script demo, persiapan tanya jawab | situs presentasi lengkap |
| 16 | Deploy ke homelab: GitHub Actions, manifest di `homelab-platform/apps/coachbook`, Vault, DNS dan Caddy | aplikasi hidup di `coachbook-app.arisjirat.com` |
| 17 | Gladi: demo dari versi online dan dari laptop | checklist presentasi |

Kode ditulis sesederhana pola dosen (controller, process, service, repository) supaya setiap bagian bisa dijelaskan saat tanya jawab.

## 10. Keputusan yang sudah diambil

| Topik | Keputusan |
|---|---|
| Sistem | CoachBook, lanjutan UTS |
| Transaksi | TrainingPackage dan Booking, plus bonus coach terdekat |
| Pelanggan | master Customer (master ke-4) |
| Coach terdekat | acuan dari venue, ditampilkan sebagai daftar jarak dan peta |
| Repo | terpisah dari repo tugas mingguan |
| Visual | arah B+ Grip: beton, griptape, stiker, aksen berganti per olahraga; aturan warna dan kontras di `site/brand/guide.html` |
| Bahan presentasi | situs statis di repo |
| Login | Google OAuth (client pribadi), peran admin, coach, customer; profil `demo` dengan login form untuk E2E |
| Deploy | homelab pribadi lewat ArgoCD: `coachbook-app.arisjirat.com`, `coachbook-pay.arisjirat.com`, `coachbook-api.arisjirat.com` |
| Database | MySQL 8 di Docker, schema lewat Flyway |
| Pembayaran | mockpay terpisah; hasil masuk lewat webhook bertanda tangan HMAC, satu handler, idempoten |
| Kelompok | belum pasti, rencana berlaku untuk sendiri maupun kelompok |

## 11. Asumsi yang perlu dikonfirmasi

- Booking berelasi ke TrainingPackage (transaksi lain) dan ke Customer (master). Jika dosen mewajibkan setiap transaksi langsung ke master, Booking cukup ditambah relasi langsung ke Coach dan Venue (diambil dari paket).
- 4 master diperbolehkan.
- Datalist boleh, dropdown dipakai hanya untuk pilihan tetap (status, kategori).
- Desain custom dan peta diperbolehkan.
