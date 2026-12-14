# Arsitektur sistem CoachBook

Status: draf 1, menunggu review. Pelengkap `PLAN.md`; dokumen ini menjawab "bagaimana sistemnya disusun dan kenapa". Tabel lengkap ada di `DATABASE.md`, alur per fitur ada di `FLOWS.md`.

## 1. Gambaran besar

```mermaid
flowchart TB
  U[Browser: admin, coach, customer] -->|HTTPS 8080| FE[frontend<br/>Spring Boot + Thymeleaf<br/>Spring Security OAuth2 login]
  FE -->|login| G[Google OAuth 2.0]
  FE -->|REST + X-Api-Key<br/>RestTemplate| BE[backend<br/>Spring Boot REST API :8090]
  BE --> DB[(MySQL 8<br/>schema coachbook<br/>Flyway migration)]
  BE -->|buat tagihan| MP[mockpay<br/>gateway pembayaran tiruan :8095]
  MP -->|webhook bertanda tangan HMAC| BE
```

| Komponen | Tugas | Teknologi |
|---|---|---|
| `frontend` | semua halaman (publik, customer, coach, admin), login Google, memanggil backend | Spring Boot 3, Thymeleaf, Spring Security OAuth2 Client, RestTemplate |
| `backend` | aturan bisnis, CRUD, validasi relasi, bentrok jadwal, pembayaran, event | Spring Boot 3, Spring Data JPA, Flyway |
| `mockpay` | meniru payment gateway: membuat tagihan, halaman bayar, mengirim hasil lewat webhook | Spring Boot 3, Thymeleaf (kecil) |
| MySQL 8 | penyimpanan, satu schema `coachbook` | Docker |

Pola backend tetap pola kuliah (controller, service, repository, `Status` response), supaya setiap alur bisa dijelaskan sama seperti di Pertemuan 5 sampai 14.

## 2. Pengguna, login, dan peran

Login memakai Google OAuth 2.0 (client pribadi milik pemilik proyek). Login hanya ada di `frontend`; backend tidak berbicara dengan Google.

Di halaman masuk, pengguna memilih **mode** dulu: Pelanggan atau Coach. Admin tidak ditampilkan sebagai pilihan.

| Peran | Cara ditentukan | Bisa |
|---|---|---|
| `ADMIN` | email ada di daftar `COACHBOOK_ADMIN_EMAILS`; berlaku apa pun mode yang dipilih | semua CRUD master dan transaksi, lihat semua pembayaran |
| `COACH` | mode Coach dan email Google sama dengan `coach.email` | jadwal sendiri, tandai sesi selesai, kelola paket sendiri (opsional) |
| `CUSTOMER` | mode Pelanggan; akun dibuat otomatis jika belum ada | lihat paket, cari coach terdekat, booking, bayar, batalkan booking sendiri |

```mermaid
sequenceDiagram
  participant B as Browser
  participant F as frontend
  participant G as Google
  participant A as backend
  B->>F: GET /login, pilih mode (pelanggan atau coach)
  F->>F: simpan mode di sesi
  F->>G: redirect authorization code flow
  G-->>F: code, lalu id token (email, nama, foto)
  F->>A: GET /auth/resolve?email=...&mode=... (X-Api-Key)
  alt email admin
    A-->>F: ADMIN
  else mode coach dan email ada di data coach
    A-->>F: COACH (+ coachId)
  else mode coach tapi email bukan coach
    A-->>F: 400 "belum terdaftar sebagai coach"
    F-->>B: pesan + tombol "masuk sebagai pelanggan saja"
  else mode pelanggan
    A-->>F: CUSTOMER (+ customerId, dibuat jika baru)
  end
  F-->>B: sesi login, redirect ke halaman sesuai peran
```

- Customer baru dibuat otomatis saat login pertama di mode Pelanggan (nama dan email dari Google). Nomor HP dilengkapi di halaman profil sebelum booking pertama.
- Coach tidak bisa mendaftar sendiri; admin menambahkan data coach beserta emailnya. Satu email yang terdaftar sebagai coach tetap boleh masuk sebagai pelanggan untuk booking pribadi.
- Halaman admin bisa dibuka langsung di `/admin`; jika belum login, diarahkan ke halaman masuk, dan setelah login hanya email admin yang diterima.
- Hak akses dicek dua kali: di `frontend` per URL (`/admin/**`, `/coach/**`, `/me/**`) dan di `backend` per data (customer hanya melihat booking miliknya).
- Presentasi memakai internet pribadi, jadi login Google dipakai langsung. Profil `demo` dengan login form tiga akun contoh tetap ada untuk pengujian E2E dan untuk berjaga-jaga, tapi bukan jalur utama.
- Client ID dan secret Google tidak pernah di-commit: di laptop lewat `.env`, di homelab lewat Vault (bagian 7). Redirect URI yang didaftarkan di Google Console: `http://localhost:8080/login/oauth2/code/google` dan `https://coachbook.arisjirat.com/login/oauth2/code/google`.

### Hubungan frontend ke backend

Backend adalah API internal. Semua request dari `frontend` membawa:

| Header | Isi | Kenapa |
|---|---|---|
| `X-Api-Key` | kunci rahasia bersama | hanya `frontend` (dan Postman milik pemilik) yang boleh memanggil API |
| `X-User-Id`, `X-User-Role` | identitas pengguna yang sedang login | backend bisa membatasi data per pengguna dan mencatat siapa yang mengubah |

Pilihan ini lebih sederhana dari JWT atau resource server OAuth, dan cukup aman karena backend tidak dibuka ke internet (hanya jaringan Docker). Postman memakai `X-Api-Key` yang sama.

## 3. Data

ERD lengkap ada di `PLAN.md`. Tambahan untuk pembayaran:

```mermaid
erDiagram
  BOOKING ||--o{ PAYMENT : dibayar
  PAYMENT ||--o{ PAYMENT_EVENT : mencatat

  PAYMENT {
    Long paymentId PK
    String paymentNumber UK "PAY-yyyyMMdd-NNN"
    Long bookingId FK
    BigDecimal amount
    String method "QRIS, VA, EWALLET"
    String status "PENDING, PAID, FAILED, EXPIRED"
    String providerRef UK "id tagihan di mockpay"
    String checkoutUrl
    LocalDateTime expiresAt
    LocalDateTime paidAt
  }
  PAYMENT_EVENT {
    Long id PK
    String eventId UK "dari gateway, untuk idempotensi"
    Long paymentId FK
    String type "payment.paid, payment.failed"
    String source "WEBHOOK atau RECONCILE"
    LocalDateTime receivedAt
    String rawPayload
  }
```

Payment adalah transaksi ketiga (`@ManyToOne` ke Booking). Satu booking bisa punya lebih dari satu payment jika pembayaran pertama gagal atau kedaluwarsa, tapi hanya satu yang boleh `PAID`.

Schema dibuat dengan **Flyway** (`backend/src/main/resources/db/migration`): `V1__master.sql`, `V2__transaksi.sql`, `V3__payment.sql`, dan data contoh di `R__seed.sql` yang hanya jalan di profil `dev` dan `demo`. Hibernate diset `ddl-auto=validate`, jadi entity dan schema dicek cocok saat start.

## 4. Alur booking sampai bayar

```mermaid
sequenceDiagram
  participant C as Customer (browser)
  participant F as frontend
  participant A as backend
  participant P as mockpay
  C->>F: pilih paket, tanggal, jam
  F->>A: POST /booking/add
  A->>A: validasi relasi + bentrok jadwal
  A->>P: POST /charges (amount, bookingNumber)
  P-->>A: providerRef, checkoutUrl
  A-->>F: booking PENDING_PAYMENT + payment PENDING
  F-->>C: halaman tagihan, tombol "Bayar"
  C->>P: buka checkoutUrl, klik Bayar (atau Gagalkan)
  P->>A: POST /payment/webhook (X-Signature HMAC-SHA256)
  A->>A: cek tanda tangan, cek eventId belum pernah diproses
  A->>A: payment PAID, booking CONFIRMED
  A->>A: catat notifikasi booking.confirmed
  F-->>C: status booking terbaru saat halaman dibuka ulang
```

- **Satu handler.** Webhook dan cek status sama-sama memanggil `PaymentService.applyResult(event)`, jadi logikanya hanya ditulis sekali.
- **Idempotensi.** `eventId` disimpan unik di `payment_event`. Event yang sama dikirim dua kali hanya diproses sekali; kiriman kedua dijawab 200 tanpa perubahan.
- **Tanda tangan webhook.** `X-Signature = HMAC-SHA256(body, WEBHOOK_SECRET)`. Tanda tangan salah dijawab 401 dan tidak mengubah data.
- **Pemicu manual.** Untuk demo atau pengujian, hasil pembayaran bisa dipicu tanpa halaman mockpay: kirim webhook dari Postman.
- **Kedaluwarsa.** Job terjadwal di backend tiap menit menandai payment `PENDING` yang lewat `expiresAt` (15 menit) sebagai `EXPIRED` dan booking-nya `EXPIRED`, sehingga slot jadwal coach terbuka lagi.

### Status booking

```mermaid
stateDiagram-v2
  [*] --> PENDING_PAYMENT: booking dibuat
  PENDING_PAYMENT --> CONFIRMED: payment PAID
  PENDING_PAYMENT --> EXPIRED: lewat 15 menit
  PENDING_PAYMENT --> CANCELLED: dibatalkan customer atau admin
  CONFIRMED --> COMPLETED: coach menandai selesai
  CONFIRMED --> CANCELLED: dibatalkan admin (refund di luar cakupan)
  COMPLETED --> [*]
  CANCELLED --> [*]
  EXPIRED --> [*]
```

Booking `CANCELLED` dan `EXPIRED` tidak dihitung saat cek bentrok jadwal.

### Notifikasi booking

Setiap perubahan status penting (`booking.confirmed`, `booking.cancelled`, `booking.expired`, `booking.completed`) diumumkan sebagai event Spring di dalam backend. `NotificationListener` menangkapnya **setelah transaksi commit** (`@TransactionalEventListener`), jadi tidak ada notifikasi untuk perubahan yang dibatalkan. Listener hanya mencatat "email terkirim" ke log dan tabel `notification_log`; email sungguhan di luar cakupan.

## 5. Halaman frontend per peran

| Area | URL | Halaman |
|---|---|---|
| Publik | `/`, `/paket`, `/coach-terdekat`, `/login` | beranda, katalog paket per olahraga (mode B+), coach terdekat dengan peta |
| Customer | `/me/booking`, `/me/booking/baru`, `/me/booking/{id}`, `/me/profil` | booking saya (tiket), buat booking, tagihan dan status bayar, profil |
| Coach | `/coach/jadwal`, `/coach/paket` | jadwal per hari, tandai selesai, paket milik sendiri |
| Admin | `/admin/**` | CRUD Sport, Venue, Coach, Customer, TrainingPackage, Booking, daftar Payment, dashboard |

Syarat rubrik (form dengan datalist, tabel relasi, modal hapus, notifikasi) dipenuhi di area admin, persis seperti tugas Pertemuan 11 sampai 14.

## 6. Menjalankan

```mermaid
flowchart TB
  subgraph compose[docker compose]
    MY[(mysql:8.4 :3306)]
    BE[backend :8090]
    FE[frontend :8080]
    MP[mockpay :8095]
  end
  FE --> BE
  BE --> MY
  BE --> MP
  MP --> BE
  MP --> RB
```

- `docker compose up --build` menjalankan semuanya. `.env` berisi `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `COACHBOOK_ADMIN_EMAILS`, `API_KEY`, `WEBHOOK_SECRET`.
- Tanpa Docker untuk development: MySQL tetap dari compose (`docker compose up mysql`), aplikasi dijalankan dengan `mvn spring-boot:run` di tiap folder.
- Dosen mengizinkan Docker dan MySQL selama bisa dijelaskan, jadi XAMPP tidak diperlukan.

## 7. Deploy ke homelab

Mengikuti pola `~/homelab-platform` (GitOps dengan ArgoCD, contoh terdekat: `apps/payslipmu`, Go + MySQL).

```mermaid
flowchart TB
  I[Internet] --> CF[Cloudflare DNS + WAF<br/>*.arisjirat.com sudah wildcard]
  CF --> VPS[VPS Caddy, TLS]
  VPS -->|WireGuard| H[homelab, iptables DNAT ke node k3d]
  H --> FE[coachbook-frontend<br/>NodePort 30111]
  H --> API[coachbook-backend<br/>NodePort 30112]
  H --> MP[coachbook-mockpay<br/>NodePort 30113]
  FE --> API
  API --> MY[(coachbook-mysql<br/>ClusterIP + PVC)]
  MP --> API
  MP --> RB
```

| Domain | Ke | Kenapa publik |
|---|---|---|
| `coachbook.arisjirat.com` | frontend | aplikasi utama, login Google |
| `coachbook-pay.arisjirat.com` | mockpay | browser customer membuka halaman bayar |
| `coachbook-api.arisjirat.com` | backend | uji Postman dan pemicu webhook manual; tetap wajib `X-Api-Key`, webhook wajib tanda tangan |

Subdomain dibuat satu tingkat (`coachbook-pay`, bukan `pay.coachbook`) karena wildcard DNS dan sertifikat Cloudflare hanya mencakup `*.arisjirat.com`. MySQL hanya ClusterIP, tidak dibuka ke internet.

| Bagian | Isi | Lokasi |
|---|---|---|
| Image | `ghcr.io/arisros/coachbook-frontend`, `-backend`, `-mockpay`, tag `<git-sha-short>` (bukan `latest`) | dibangun GitHub Actions di repo `coachbook-app` |
| Manifest | Kustomize `base/` (3 Deployment + Service NodePort, MySQL Deployment + Service + PVC, VaultStaticSecret) dan `overlays/production/` (tag image) | `homelab-platform/apps/coachbook/` |
| ArgoCD | Application `coachbook`, auto-sync dari `master` | `homelab-platform/argocd/applications/apps/coachbook.yaml` |
| Rahasia | `secret/apps/coachbook` di Vault: Google client, API key, webhook secret, password MySQL | disinkronkan VaultStaticSecret ke Secret `coachbook-secrets` |
| Jaringan | DNAT NodePort di homelab, blok Caddy di VPS per domain | seperti `apps/payslipmu/DEPLOY.md` |
| Label | 8 label wajib (`cluster`, `namespace`, `app`, `service`, `env`, `version`, `site`, `team`) | semua manifest |

### Anggaran memori

Homelab sudah memakai sekitar 5,5 GB, jadi setiap komponen diberi batas:

| Komponen | Limit | Cara menekan |
|---|---|---|
| backend | 384Mi | `-XX:MaxRAMPercentage=75`, SerialGC, satu replica |
| frontend | 320Mi | sama |
| mockpay | 192Mi | aplikasi kecil, sama |
| MySQL 8 | 384Mi | argumen tuning yang sama dengan payslipmu (buffer pool 128M, 50 koneksi) ditambah `--performance-schema=OFF`; terukur sekitar 230 MiB di compose |
| Total | sekitar 1,5 GiB | |

### Yang perlu dicek sebelum deploy

- Vault di homelab tercatat sering ter-seal setelah k3d restart. Jika belum dibuka, Secret dibuat sementara dengan `kubectl` seperti catatan payslipmu, lalu dipindah ke VaultStaticSecret.
- NodePort 30111 sampai 30113 belum dipakai app lain saat dicek (14 Desember 2026); dicek ulang sebelum deploy.
- Spring di belakang proxy memakai `server.forward-headers-strategy=framework`, supaya redirect login Google memakai `https://coachbook.arisjirat.com`.

## 8. Pengujian

| Lapisan | Isi |
|---|---|
| Unit test service | validasi relasi, bentrok jadwal, nomor transaksi, transisi status booking, `applyResult` (PAID, FAILED, event ganda, payment sudah PAID) |
| Unit test webhook | tanda tangan benar, salah, dan tidak ada |
| Integration test | backend dengan MySQL dari Testcontainers: webhook masuk, booking menjadi CONFIRMED |
| Postman | collection semua endpoint, folder "alur bayar" (booking, webhook, cek status), folder "kasus error" |
| E2E (opsional) | Playwright dengan profil `demo`: customer booking, bayar di mockpay, admin melihat CONFIRMED |

## 9. Yang sengaja tidak dibuat

- Refund sungguhan, email sungguhan, notifikasi push.
- Pembayaran sungguhan; semua lewat mockpay.
- Backend sebagai OAuth resource server (diganti API key internal, lihat bagian 2).
- Lebih dari satu replica per aplikasi, autoscaling, atau database terkelola; homelab memakai satu instance per komponen.

## 10. Keputusan yang perlu direview

| # | Keputusan | Alternatif yang ditolak |
|---|---|---|
| 1 | Login Google hanya di frontend, backend dipercaya lewat API key | backend memvalidasi token Google sendiri (lebih rumit dijelaskan) |
| 2 | Peran dari daftar email admin dan `coach.email`, sisanya customer | tabel user dan role terpisah (lebih banyak CRUD) |
| 3 | Payment sebagai transaksi ketiga | status bayar sebagai kolom di Booking (tidak bisa mencatat percobaan bayar yang gagal) |
| 4 | Webhook dan cek status masuk ke satu handler, idempotensi lewat `eventId` | dua logika terpisah |
| 5 | mockpay sebagai aplikasi terpisah | endpoint palsu di dalam backend (alur gateway tidak terlihat nyata) |
| 6 | Flyway untuk schema dan seed | `ddl-auto=update` seperti modul (schema tidak terkontrol) |
| 7 | Profil `demo` dengan login form, untuk E2E dan berjaga-jaga | hanya Google (E2E tidak bisa login otomatis) |
| 8 | Deploy ke homelab lewat ArgoCD, tiga domain `coachbook`, `coachbook-pay`, `coachbook-api` | hanya jalan di laptop (dosen tidak bisa mencoba sendiri) |
| 9 | Backend dibuka publik di `coachbook-api` dengan API key | backend hanya internal (Postman dan webhook manual tidak bisa menjangkau versi online) |
