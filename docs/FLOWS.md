# Alur sistem CoachBook

Pelengkap `ARCHITECTURE.md` (gambaran besar, login, pembayaran) dan `DATABASE.md` (tabel). Dokumen ini berisi struktur kode dan setiap alur penting dalam bentuk diagram.

## 1. Struktur kode

```mermaid
flowchart TB
  subgraph FE[frontend]
    T[templates Thymeleaf<br/>admin, coach, me, publik] --> C1[controller<br/>@Controller per halaman]
    C1 --> P[process<br/>satu per entitas, memanggil BackendClient]
    P --> BC[BackendClient<br/>RestTemplate + Bearer JWT dari sesi]
    SEC[security<br/>OAuth2 login, mode, peran] --> C1
  end
  subgraph BE[backend]
    F[Spring Security<br/>periksa JWT dan peran] --> C2[controller<br/>@RestController, response Status]
    C2 --> S[service<br/>aturan bisnis, @Transactional]
    S --> R[repository<br/>Spring Data JPA]
    R --> DB[(MySQL)]
    S --> E[event booking<br/>setelah commit, ditulis ke notification_log]
    J[job terjadwal<br/>kedaluwarsa] --> S
  end
  BC --> F
```

| Paket Java (backend) | Isi |
|---|---|
| `master.sport`, `master.venue`, `master.coach`, `master.customer` | entity, repository, service, controller per master (dari UTS + Customer) |
| `transaction.trainingpackage`, `transaction.booking`, `transaction.payment` | sama, per transaksi |
| `schedule` | hitung slot dan cek bentrok, dipakai booking dan form |
| `notification` | event booking dan pencatatnya (pengganti kirim email) |
| `auth` | `SecurityConfig` (aturan peran per URL), pemeriksa JWT, `CurrentUser`, `/auth/resolve` |
| `base` | `Status`, `ServiceException`, penanganan error |

Pembagian per fitur (bukan per lapisan) memudahkan menjelaskan satu entitas dari atas sampai bawah saat tanya jawab.

## 2. Satu alur kode lengkap: admin menambah paket

Alur yang dijelaskan saat presentasi (P16 slide 7: "dari halaman Thymeleaf, controller, process, sampai service dan repository backend").

```mermaid
sequenceDiagram
  participant B as Browser (admin)
  participant TC as frontend PackageController
  participant PP as PackageProcess
  participant BC as BackendClient
  participant AC as backend TrainingPackageController
  participant PS as TrainingPackageService
  participant RP as Repositories
  participant DB as MySQL
  B->>TC: GET /admin/paket/baru
  TC->>PP: coaches(), sports(), venues()
  PP->>BC: GET /coach/getAll, /sport/getAll, /venue/getAll
  TC-->>B: paket/form.html, tiga kotak ketik dengan datalist (nama tampil, id terkirim)
  B->>TC: POST /admin/paket/simpan (form)
  TC->>PP: save(form), id coach, olahraga, lapangan wajib terpilih
  PP->>BC: POST /package/add (JSON bersarang)
  BC->>AC: + Authorization: Bearer JWT (peran ADMIN)
  Note over AC: Spring Security: tanda tangan sah, belum kedaluwarsa, peran ADMIN
  AC->>PS: savePackage(package)
  PS->>RP: findById coach, sport, venue
  RP->>DB: SELECT
  PS->>PS: aktif? durasi 30 sampai 240? peserta tidak melebihi sport.maxPlayers?
  PS->>RP: save, nomor PKT-yyyyMMdd-<id>
  RP->>DB: INSERT training_package
  AC-->>BC: 200 Status Success (atau 400 dengan pesan)
  TC-->>B: redirect /admin/paket + notifikasi (jika 400: form dibuka lagi dengan isian dan pesannya)
```

## 3. Hitung slot untuk form booking

```mermaid
sequenceDiagram
  participant F as frontend
  participant A as backend ScheduleService
  participant DB as MySQL
  F->>A: GET /booking/slots?packageId=3&date=2027-01-10
  A->>DB: paket (coach, venue, durasi)
  A->>DB: coach_availability untuk hari Sabtu
  A->>DB: jam buka venue
  A->>DB: booking coach dan venue tanggal itu (status selain CANCELLED, EXPIRED)
  A->>A: buat kandidat jam mulai tiap 30 menit
  A->>A: buang yang keluar dari jam kerja coach atau jam buka venue
  A->>A: tandai terisi jika bentrok coach atau venue penuh
  A-->>F: daftar slot {start, end, available, reason}
```

Contoh: paket 90 menit, coach bekerja 05.30 sampai 12.00, venue buka 05.30 sampai 18.00. Kandidat 05.30, 06.00, ... 10.30 (10.30 + 90 menit = 12.00). Booking lain 07.00 sampai 08.30 membuat 06.00 sampai 08.00 terisi untuk coach itu.

## 4. Buat booking, termasuk dua orang memilih slot yang sama

```mermaid
sequenceDiagram
  participant X as Pelanggan X
  participant Y as Pelanggan Y
  participant A as backend BookingService
  participant DB as MySQL
  par bersamaan
    X->>A: POST /booking/add 07.00
  and
    Y->>A: POST /booking/add 07.00
  end
  A->>DB: BEGIN lalu SELECT coach FOR UPDATE (X)
  Note over A,DB: Y menunggu kunci baris coach yang sama
  A->>DB: cek bentrok coach dan kapasitas venue: aman
  A->>DB: INSERT booking X dan payment, COMMIT
  A-->>X: 200, booking PENDING_PAYMENT
  A->>DB: BEGIN lalu SELECT coach FOR UPDATE (Y)
  A->>DB: cek bentrok: ada booking X 07.00 sampai 08.30
  A->>DB: ROLLBACK
  A-->>Y: 400 "Coach Made already has a booking on 2027-01-10 07:00-08:30"
```

- Kunci diambil pada baris `coach`, lalu `venue`, selalu dengan urutan yang sama supaya tidak terjadi deadlock.
- Transaksi ini memakai isolasi `READ COMMITTED`, bukan bawaan MySQL `REPEATABLE READ`. Dengan `REPEATABLE READ`, Y membaca snapshot yang diambil sebelum X commit, jadi setelah dapat kunci pun Y tidak melihat booking X dan ikut lolos.
- Bukti: `ApiIntegrationTest` mengirim 8 permintaan serentak untuk slot yang sama dan mengharuskan tepat satu 200 dan tujuh 400 "already has a booking".

| Percobaan | Hasil 8 permintaan serentak |
|---|---|
| kunci + `READ COMMITTED` (yang dipakai) | 1 berhasil, 7 ditolak, 3 dari 3 percobaan |
| kunci + `REPEATABLE READ` | 8 berhasil, 3 dari 3 percobaan |
| tanpa kunci + `READ COMMITTED` | 8 berhasil |
- Setelah booking tersimpan, backend meminta tagihan ke mockpay. Jika mockpay gagal dihubungi, booking tetap ada dengan payment `PENDING` tanpa `checkoutUrl`, dan halaman tagihan menampilkan tombol "Coba lagi" (`POST /payment/add`, yang meminta tagihan lagi untuk payment yang sama).

## 5. Pembayaran

Penjelasan lengkap, tabel transisi, dan keamanannya ada di `ARCHITECTURE.md` bagian 4. Ringkasnya:

```mermaid
flowchart TB
  A[mockpay: Bayar atau Gagalkan] --> C[POST /payment/webhook]
  C --> S{tanda tangan sah<br/>dan umur di bawah 5 menit?}
  S -->|tidak| R[401]
  S -->|ya| F{event_id sudah diproses?}
  F -->|ya| G[200, hasil yang sama<br/>tidak ada yang berubah]
  F -->|belum| L[satu transaksi: kunci payment,<br/>simpan payment_event]
  L --> N{nominal cocok?}
  N -->|tidak| X[REJECTED]
  N -->|ya| H{type}
  H -->|payment.paid| I[payment PAID, booking CONFIRMED<br/>catat notifikasi booking.confirmed]
  H -->|payment.failed| J[payment FAILED, booking tetap menunggu<br/>pelanggan bisa bayar ulang]
```

## 6. Kedaluwarsa

```mermaid
sequenceDiagram
  participant J as PaymentExpiryJob (tiap menit)
  participant DB as MySQL
  participant L as NotificationListener
  J->>DB: payment PENDING dengan expires_at sebelum sekarang
  loop setiap payment, satu transaksi kecil
    J->>DB: kunci payment, masih PENDING dan lewat batas? payment EXPIRED
  end
  J->>DB: booking PENDING_PAYMENT yang semua payment-nya lewat batas
  loop setiap booking, satu transaksi kecil
    J->>DB: kunci booking, tidak ada payment yang masih bisa dibayar? booking EXPIRED
    J-)L: setelah commit: booking.expired
    L->>DB: notification_log
  end
```

Setiap baris diperiksa ulang di bawah kuncinya, karena webhook bisa datang di antara pencarian dan perubahan. Slot jadwal langsung terbuka lagi karena booking `EXPIRED` tidak dihitung saat cek bentrok. Jika hasil bayar datang setelah kedaluwarsa, booking tidak dihidupkan lagi: payment menjadi `REFUND_DUE`, event dicatat `IGNORED`, dan admin melihatnya di daftar Perlu refund.

## 7. Batal dan selesai

```mermaid
stateDiagram-v2
  [*] --> PENDING_PAYMENT
  PENDING_PAYMENT --> CANCELLED: pelanggan atau admin membatalkan
  PENDING_PAYMENT --> CONFIRMED: payment PAID
  PENDING_PAYMENT --> EXPIRED: lewat 15 menit
  CONFIRMED --> COMPLETED: coach menandai selesai, setelah jam mulai
  CONFIRMED --> CANCELLED: admin membatalkan
  COMPLETED --> [*]
  CANCELLED --> [*]
  EXPIRED --> [*]
```

| Aksi | Siapa | Syarat | Event |
|---|---|---|---|
| Batalkan | pelanggan (miliknya), admin | status PENDING_PAYMENT; admin juga boleh CONFIRMED | `booking.cancelled` |
| Tandai selesai | coach (sesinya), admin | status CONFIRMED dan jam mulai sudah lewat | `booking.completed` |
| Hapus | admin | belum pernah ada payment PAID | tidak ada |

Membatalkan juga menutup pembayarannya dalam transaksi yang sama: payment `PENDING` menjadi `EXPIRED`, payment `PAID` menjadi `REFUND_DUE` (uang yang harus dikembalikan admin, tampil sebagai "Perlu refund"). Penolakan dijawab 403 dengan alasannya.

```mermaid
sequenceDiagram
  participant P as Pelanggan
  participant Ad as Admin
  participant F as frontend
  participant A as BookingService
  participant PS as PaymentService
  participant DB as MySQL
  P->>F: POST /me/booking/{id}/batal
  F->>A: PUT /booking/updateStatus/{id}?status=CANCELLED&reason=...
  A->>DB: SELECT booking FOR UPDATE
  alt booking milik pelanggan dan belum dibayar
    A->>PS: closePaymentsOfCancelledBooking
    PS->>DB: payment PENDING jadi EXPIRED
    A->>DB: booking CANCELLED, alasan disimpan
    A-->>F: 200
  else booking sudah CONFIRMED
    A-->>F: 403 "Only an admin can cancel a paid booking"
  end
  Ad->>F: POST /admin/booking/{id}/status (CANCELLED + alasan)
  F->>A: PUT /booking/updateStatus/{id}?status=CANCELLED&reason=...
  A->>DB: SELECT booking FOR UPDATE
  A->>PS: closePaymentsOfCancelledBooking
  PS->>DB: payment PAID jadi REFUND_DUE
  A->>DB: booking CANCELLED
  A-->>F: 200, booking.cancelled dicatat setelah commit
```

## 8. Coach terdekat

```mermaid
sequenceDiagram
  participant F as frontend
  participant A as backend CoachService
  participant DB as MySQL
  F->>A: GET /coach/nearest?venueId=4&sportId=3&limit=5
  A->>DB: venue acuan (latitude, longitude)
  A->>DB: paket aktif untuk olahraga itu, dengan coach aktif dan venue berkoordinat
  A->>A: jarak haversine dari venue acuan ke venue tiap paket
  A->>A: satu baris per coach (jarak terdekat), urutkan, ambil limit
  A-->>F: coach, paket, venue, jarak km
  F->>F: daftar + marker Leaflet
```

## 9. Dari commit sampai online

```mermaid
flowchart TB
  A[push ke main di repo coachbook-app] --> B[GitHub Actions: test, build 3 image]
  B --> C[push ghcr.io/arisros/coachbook-*:sha]
  C --> D[update tag di homelab-platform<br/>apps/coachbook/overlays/production]
  D --> E[ArgoCD sync ke k3d]
  E --> F[coachbook-app.arisjirat.com]
```
