# Struktur database CoachBook

Satu schema MySQL 8 `coachbook`, dibuat dengan Flyway. Hibernate diset `ddl-auto=validate`, jadi aplikasi menolak start jika entity dan tabel tidak cocok.

## 1. ERD lengkap

```mermaid
erDiagram
  SPORT ||--o{ TRAINING_PACKAGE : "olahraga"
  COACH ||--o{ TRAINING_PACKAGE : "pelatih"
  VENUE ||--o{ TRAINING_PACKAGE : "tempat"
  COACH ||--o{ COACH_AVAILABILITY : "jam kerja"
  CUSTOMER ||--o{ BOOKING : "pemesan"
  TRAINING_PACKAGE ||--o{ BOOKING : "paket"
  COACH ||--o{ BOOKING : "salinan dari paket"
  VENUE ||--o{ BOOKING : "salinan dari paket"
  BOOKING ||--o{ PAYMENT : "tagihan"
  PAYMENT ||--o{ PAYMENT_EVENT : "hasil dari gateway"
  BOOKING ||--o{ NOTIFICATION_LOG : "notifikasi"

  SPORT { bigint sport_id PK }
  VENUE { bigint venue_id PK }
  COACH { bigint coach_id PK }
  CUSTOMER { bigint customer_id PK }
  COACH_AVAILABILITY { bigint availability_id PK }
  TRAINING_PACKAGE { bigint package_id PK }
  BOOKING { bigint booking_id PK }
  PAYMENT { bigint payment_id PK }
  PAYMENT_EVENT { bigint id PK }
  NOTIFICATION_LOG { bigint id PK }
```

Kolom lengkap ada di bagian 3. Diagram ini sengaja hanya menampilkan relasi supaya terbaca di slide.

| Kelompok | Tabel | Asal |
|---|---|---|
| Master | `sport`, `venue`, `coach` | UTS, ditambah kolom |
| Master | `customer` | baru |
| Pendukung master | `coach_availability` | baru, milik coach |
| Transaksi | `training_package`, `booking`, `payment` | baru |
| Log | `payment_event`, `notification_log` | baru, hanya ditambah, tidak pernah diubah |

## 2. Keputusan desain

| Keputusan | Kenapa |
|---|---|
| `booking` menyimpan `coach_id`, `venue_id`, `duration_minutes`, `total_price` salinan dari paket | paket bisa diedit atau dinonaktifkan setelah booking dibuat; booking lama tetap menunjukkan apa yang dibeli. Cek bentrok cukup membaca satu tabel |
| Relasi langsung `booking` ke `coach` dan `venue` | juga menjawab syarat UAS "transaksi berelasi ke master", tidak hanya ke paket |
| Satu payment `PAID` per booking dijaga database, bukan hanya kode | kolom `paid_booking_id` (generated) berisi `booking_id` hanya jika status `PAID`, lalu dibuat UNIQUE. MySQL tidak punya partial index, ini penggantinya |
| `payment_event.event_id` UNIQUE | idempotensi: webhook yang sama dikirim ulang hanya tersimpan dan diproses sekali |
| Nomor transaksi (`PKT-`, `BKG-`, `PAY-`) UNIQUE dan dibuat backend | mudah dibaca manusia, tidak bisa diubah lewat update |
| Bagian belakang nomor adalah id baris (`BKG-20270109-0042`), bukan urutan per hari | "nomor terakhir hari itu + 1" membuat dua permintaan bersamaan mendapat nomor yang sama; id AUTO_INCREMENT pasti unik. Baris disimpan dulu dengan nomor sementara 12 karakter, lalu nomornya diganti dalam transaksi yang sama |
| Hapus master yang masih dipakai ditolak | FK `ON DELETE RESTRICT`, service memberi pesan yang jelas sebelum database menolak |
| Waktu disimpan sebagai `DATE` + `TIME` tanpa zona, dan aplikasi tidak mengonversinya | jam latihan selalu jam lokal tempat latihan. Mengaktifkan `hibernate.jdbc.time_zone` pernah menggeser jam 7 jam di container (JVM UTC); test integrasi sekarang berjalan dengan JVM UTC supaya kesalahan ini tertangkap |
| Uang `DECIMAL(12,0)` | Rupiah tanpa desimal, tidak ada pembulatan floating point |
| Koordinat dan rating `DOUBLE`, boolean `BIT(1)`, hari `INT` | tipe yang dipetakan Hibernate apa adanya ke `Double`, `Boolean`, `Integer`, sehingga `ddl-auto=validate` lolos tanpa konversi khusus |

## 3. Tabel

Semua tabel memakai `ENGINE=InnoDB`, `utf8mb4`, dan kolom `created_at`, `updated_at` (`DATETIME`, diisi otomatis). Kolom itu tidak diulang di bawah.

### sport

| Kolom | Tipe | Null | Kunci dan aturan |
|---|---|---|---|
| sport_id | BIGINT AUTO_INCREMENT | tidak | PK |
| sport_name | VARCHAR(60) | tidak | UNIQUE |
| category | VARCHAR(10) | tidak | `INDOOR` atau `OUTDOOR` |
| description | VARCHAR(500) | ya | |
| min_players | INT | tidak | lebih dari 0 |
| max_players | INT | tidak | tidak kurang dari `min_players` |
| active | BIT(1) | tidak | default 1 |
| theme_color | VARCHAR(7) | ya | contoh `#19C3CF`; kosong berarti oranye skate; kontras dengan tinta minimal 4.5 |
| icon | VARCHAR(20) | ya | `surf`, `skate`, `soccer`, `swim` |

### venue

| Kolom | Tipe | Null | Kunci dan aturan |
|---|---|---|---|
| venue_id | BIGINT AUTO_INCREMENT | tidak | PK |
| venue_name | VARCHAR(100) | tidak | |
| address | VARCHAR(255) | tidak | |
| city | VARCHAR(60) | tidak | INDEX |
| latitude | DOUBLE | ya | -90 sampai 90; diisi bersama longitude |
| longitude | DOUBLE | ya | -180 sampai 180 |
| gmaps_url | VARCHAR(500) | ya | sumber koordinat jika diisi |
| phone_number | VARCHAR(20) | tidak | |
| court_count | INT | tidak | default 1, minimal 1 |
| open_time | TIME | tidak | |
| close_time | TIME | tidak | setelah `open_time` |

### coach

| Kolom | Tipe | Null | Kunci dan aturan |
|---|---|---|---|
| coach_id | BIGINT AUTO_INCREMENT | tidak | PK |
| coach_name | VARCHAR(100) | tidak | |
| phone_number | VARCHAR(20) | tidak | |
| email | VARCHAR(120) | tidak | UNIQUE; email Google untuk mode Coach |
| experience_years | INT | tidak | minimal 0 |
| rating | DOUBLE | ya | 0 sampai 5 |
| bio | VARCHAR(500) | ya | |
| active | BIT(1) | tidak | coach nonaktif tidak bisa dibooking |

### coach_availability

| Kolom | Tipe | Null | Kunci dan aturan |
|---|---|---|---|
| availability_id | BIGINT AUTO_INCREMENT | tidak | PK |
| coach_id | BIGINT | tidak | FK `coach`, ON DELETE CASCADE |
| day_of_week | INT | tidak | 1 Senin sampai 7 Minggu |
| start_time | TIME | tidak | |
| end_time | TIME | tidak | setelah `start_time` |

INDEX `(coach_id, day_of_week)`. Rentang yang bertumpuk dicek di service, karena MySQL tidak punya exclusion constraint.

### customer

| Kolom | Tipe | Null | Kunci dan aturan |
|---|---|---|---|
| customer_id | BIGINT AUTO_INCREMENT | tidak | PK |
| customer_number | VARCHAR(12) | tidak | UNIQUE, `CUS-0001` |
| customer_name | VARCHAR(100) | tidak | dari Google saat daftar |
| email | VARCHAR(120) | tidak | UNIQUE |
| phone_number | VARCHAR(20) | ya | wajib sebelum booking pertama |
| date_of_birth | DATE | ya | |
| gender | VARCHAR(10) | ya | |
| address | VARCHAR(255) | ya | |
| photo_url | VARCHAR(500) | ya | foto profil Google |

### training_package

| Kolom | Tipe | Null | Kunci dan aturan |
|---|---|---|---|
| package_id | BIGINT AUTO_INCREMENT | tidak | PK |
| package_number | VARCHAR(20) | tidak | UNIQUE, `PKT-yyyyMMdd-<id>` |
| coach_id | BIGINT | tidak | FK `coach` RESTRICT |
| sport_id | BIGINT | tidak | FK `sport` RESTRICT |
| venue_id | BIGINT | tidak | FK `venue` RESTRICT |
| package_name | VARCHAR(100) | tidak | |
| duration_minutes | INT | tidak | 30 sampai 240, kelipatan 15 |
| price | DECIMAL(12,0) | tidak | lebih dari 0 |
| max_participants | INT | tidak | 1 sampai `sport.max_players` |
| active | BIT(1) | tidak | paket nonaktif tidak muncul di katalog |

INDEX `(sport_id, active)` untuk katalog per olahraga.

### booking

| Kolom | Tipe | Null | Kunci dan aturan |
|---|---|---|---|
| booking_id | BIGINT AUTO_INCREMENT | tidak | PK |
| booking_number | VARCHAR(20) | tidak | UNIQUE, `BKG-yyyyMMdd-<id>` |
| customer_id | BIGINT | tidak | FK `customer` RESTRICT |
| package_id | BIGINT | tidak | FK `training_package` RESTRICT |
| coach_id | BIGINT | tidak | FK `coach` RESTRICT, salinan |
| venue_id | BIGINT | tidak | FK `venue` RESTRICT, salinan |
| booking_date | DATE | tidak | tidak boleh di masa lalu saat dibuat |
| start_time | TIME | tidak | kelipatan 30 menit |
| end_time | TIME | tidak | `start_time` + `duration_minutes` |
| duration_minutes | INT | tidak | salinan |
| participants | INT | tidak | 1 sampai `max_participants` paket |
| total_price | DECIMAL(12,0) | tidak | salinan harga paket |
| status | VARCHAR(20) | tidak | `PENDING_PAYMENT`, `CONFIRMED`, `COMPLETED`, `CANCELLED`, `EXPIRED` |
| notes | VARCHAR(500) | ya | catatan untuk coach |
| cancelled_reason | VARCHAR(255) | ya | |

INDEX `(coach_id, booking_date, status)` dan `(venue_id, booking_date, status)` untuk cek bentrok dan kalender. INDEX `(customer_id, booking_date)` untuk "booking saya".

### payment

| Kolom | Tipe | Null | Kunci dan aturan |
|---|---|---|---|
| payment_id | BIGINT AUTO_INCREMENT | tidak | PK |
| payment_number | VARCHAR(20) | tidak | UNIQUE, `PAY-yyyyMMdd-<id>` |
| booking_id | BIGINT | tidak | FK `booking` RESTRICT |
| amount | DECIMAL(12,0) | tidak | sama dengan `booking.total_price` |
| method | VARCHAR(10) | tidak | `QRIS`, `VA`, `EWALLET` |
| status | VARCHAR(10) | tidak | `PENDING`, `PAID`, `FAILED`, `EXPIRED`, `REFUND_DUE` (uang masuk setelah booking batal atau hangus) |
| provider_ref | VARCHAR(40) | ya | UNIQUE, id tagihan di mockpay |
| checkout_url | VARCHAR(500) | ya | |
| expires_at | DATETIME | tidak | dibuat + 15 menit |
| paid_at | DATETIME | ya | |
| paid_booking_id | BIGINT | ya | GENERATED `IF(status = 'PAID', booking_id, NULL)` STORED, UNIQUE |

INDEX `(status, expires_at)` untuk job kedaluwarsa.

### payment_event

| Kolom | Tipe | Null | Kunci dan aturan |
|---|---|---|---|
| id | BIGINT AUTO_INCREMENT | tidak | PK |
| event_id | VARCHAR(64) | tidak | UNIQUE |
| payment_id | BIGINT | ya | FK `payment`; kosong jika `provider_ref` tidak dikenal |
| type | VARCHAR(30) | tidak | `payment.paid`, `payment.failed` |
| source | VARCHAR(10) | tidak | `WEBHOOK`, `RECONCILE` (dari tombol cek status) |
| outcome | VARCHAR(20) | tidak | `APPLIED`, `IGNORED`, `REJECTED`. Event ganda tidak membuat baris baru karena `event_id` UNIQUE |
| raw_payload | JSON | tidak | isi asli, untuk ditunjukkan saat demo. MySQL menyimpan JSON dalam bentuk normal, jadi urutan kunci bisa berbeda dari yang dikirim; tanda tangan sudah diperiksa sebelum disimpan |
| received_at | DATETIME | tidak | |

### notification_log

| Kolom | Tipe | Null | Kunci dan aturan |
|---|---|---|---|
| id | BIGINT AUTO_INCREMENT | tidak | PK |
| booking_id | BIGINT | tidak | FK `booking` |
| event_type | VARCHAR(30) | tidak | `booking.confirmed`, `booking.cancelled`, `booking.expired`, `booking.completed` |
| recipient | VARCHAR(120) | tidak | email pelanggan |
| message | VARCHAR(500) | tidak | isi notifikasi simulasi |
| sent_at | DATETIME | tidak | |

## 4. File migration

| File | Isi |
|---|---|
| `V1__master.sql` | `sport`, `venue`, `coach`, `coach_availability`, `customer` |
| `V2__training_package.sql` | `training_package` |
| `V3__booking.sql` | `booking` dan index bentrok |
| `V4__payment.sql` | `payment`, `payment_event` |
| `V5__notification.sql` | `notification_log` |
| `R__seed.sql` | data contoh, hanya di profil `dev` dan `demo` (lokasi Flyway tambahan `db/seed`) |

Perubahan schema setelah ini selalu lewat file `V6__...` baru; file lama tidak pernah diedit setelah dijalankan.

## 5. Data contoh

| Tabel | Isi |
|---|---|
| sport | Surfing, Skateboard, Minisoccer, Renang, dengan warna dan ikon |
| venue | Pantai Batu Bolong, Pantai Kuta, Skatepark Kuningan, Arena Kemang (3 lapangan), Arena Cibubur (2), Kolam Senayan (8) |
| coach | Made, Wayan, Dimas, Bayu, Rendy, Lestari, Yoga (nonaktif), masing-masing dengan jadwal mingguan; Rendy sengaja tanpa jadwal |
| customer | 5 pelanggan |
| training_package | 10 paket, satu nonaktif |
| booking | campuran semua status selama dua minggu, termasuk satu yang akan kedaluwarsa untuk demo |
| payment | sesuai booking: PAID untuk yang terkonfirmasi, FAILED lalu PAID untuk satu booking |
