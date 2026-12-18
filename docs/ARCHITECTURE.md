# Arsitektur sistem CoachBook

Status: draf 2. Pelengkap `PLAN.md`; dokumen ini menjawab "bagaimana sistemnya disusun dan kenapa". Tabel lengkap ada di `DATABASE.md`, alur per fitur ada di `FLOWS.md`.

Perubahan dari draf 1: API key dan header identitas polos diganti JWT HS256 dengan otorisasi per peran di backend; mockpay hanya mengirim webhook bertanda tangan; ditambah anti-replay, cek nominal, dan cek status ke gateway.

## 1. Gambaran besar

```mermaid
flowchart TB
  U[Browser: admin, coach, customer] -->|HTTPS, cookie sesi| FE[frontend<br/>Spring Boot + Thymeleaf<br/>Spring Security OAuth2 login]
  FE -->|login| G[Google OAuth 2.0]
  FE -->|REST + Bearer JWT<br/>RestTemplate| BE[backend<br/>Spring Boot REST API :8090<br/>Spring Security resource server]
  BE --> DB[(MySQL 8<br/>schema coachbook<br/>Flyway migration)]
  BE -->|buat tagihan, cek status| MP[mockpay<br/>gateway pembayaran tiruan :8095]
  MP -->|webhook bertanda tangan HMAC| BE
```

| Komponen | Tugas | Teknologi |
|---|---|---|
| `frontend` | semua halaman (publik, customer, coach, admin), login Google, membuat JWT untuk setiap panggilan ke backend | Spring Boot 3, Thymeleaf, Spring Security OAuth2 Client, RestTemplate |
| `backend` | aturan bisnis, CRUD, validasi relasi, bentrok jadwal, pembayaran, event; memeriksa JWT dan peran | Spring Boot 3, Spring Data JPA, Spring Security resource server, Flyway |
| `mockpay` | meniru payment gateway: membuat tagihan, halaman bayar, mengirim hasil lewat webhook, menjawab cek status | Spring Boot 3, Thymeleaf (kecil) |
| MySQL 8 | penyimpanan, satu schema `coachbook` | Docker |

Pola backend tetap pola kuliah (controller, service, repository, `Status` response), supaya setiap alur bisa dijelaskan sama seperti di Pertemuan 5 sampai 14.

## 2. Pengguna, login, dan peran

Login memakai Google OAuth 2.0 (client pribadi milik pemilik proyek). Login hanya ada di `frontend`; backend tidak berbicara dengan Google.

Di halaman masuk, pengguna memilih **mode** dulu: Pelanggan atau Coach. Admin tidak ditampilkan sebagai pilihan.

| Peran | Cara ditentukan | Bisa |
|---|---|---|
| `ADMIN` | email ada di daftar `COACHBOOK_ADMIN_EMAILS`; berlaku apa pun mode yang dipilih | semua CRUD master dan transaksi, lihat semua pembayaran |
| `COACH` | mode Coach dan email Google sama dengan `coach.email` | jadwal sendiri, tandai sesi selesai, kelola paket sendiri (opsional) |
| `CUSTOMER` | mode Pelanggan; akun dibuat otomatis jika belum ada | lihat paket, cari coach terdekat, booking, bayar, batalkan booking sendiri, ubah profil sendiri |
| `PUBLIC` | pengunjung yang belum masuk | membaca data katalog (olahraga, lapangan, coach, paket) |
| `SYSTEM` | frontend sendiri, tepat setelah Google mengembalikan email dan sebelum peran diketahui | hanya `POST /auth/resolve` |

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
  F->>A: POST /auth/resolve {email, nama, mode} (JWT peran SYSTEM)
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
  F->>F: simpan peran dan id di sesi
  F-->>B: cookie sesi, redirect ke halaman sesuai peran
```

- Customer baru dibuat otomatis saat login pertama di mode Pelanggan (nama dan email dari Google). Nomor HP dilengkapi di halaman profil sebelum booking pertama.
- Coach tidak bisa mendaftar sendiri; admin menambahkan data coach beserta emailnya. Satu email yang terdaftar sebagai coach tetap boleh masuk sebagai pelanggan untuk booking pribadi.
- Halaman admin bisa dibuka langsung di `/admin`; jika belum login, diarahkan ke halaman masuk, dan setelah login hanya email admin yang diterima.
- Profil `demo` dengan tiga tombol akun contoh (admin, coach Made, pelanggan Raka) ada untuk pengujian E2E dan selama Google belum dikonfigurasi, bukan jalur utama. Tanpa `GOOGLE_CLIENT_ID`, tombol Google di halaman masuk dinonaktifkan dengan penjelasan.
- Email Google yang belum terverifikasi ditolak sebelum menyentuh backend.
- Client ID dan secret Google tidak pernah di-commit: di laptop lewat `.env`, di homelab lewat Vault (bagian 7). Redirect URI yang didaftarkan di Google Console: `http://localhost:8080/login/oauth2/code/google` dan `https://coachbook-app.arisjirat.com/login/oauth2/code/google`.

### Dua hubungan, dua cara

| Hubungan | Cara | Kenapa |
|---|---|---|
| Browser ke frontend | **sesi** (cookie `JSESSIONID`, HttpOnly, Secure di produksi) | bawaan Spring Security OAuth2 login; cookie HttpOnly tidak bisa dibaca JavaScript, jadi lebih aman dari XSS daripada menyimpan token di localStorage. Logout menghapus sesi ini |
| Frontend ke backend | **JWT HS256** di header `Authorization: Bearer` | backend adalah REST API tanpa sesi. JWT membawa bukti identitasnya sendiri, jadi backend cukup memeriksa tanda tangan tanpa query database dan tanpa bertanya ke frontend. Bisa juga dibuat oleh script untuk pengujian |

### Isi JWT

```json
{
  "iss": "coachbook-frontend",
  "aud": "coachbook-backend",
  "sub": "raka.pratama@gmail.com",
  "role": "CUSTOMER",
  "customerId": 1,
  "iat": 1797840000,
  "exp": 1797840300
}
```

| Aturan di backend | Akibat jika dilanggar |
|---|---|
| tanda tangan HMAC-SHA256 dengan `JWT_SECRET` (minimal 32 byte) cocok | 401 |
| `exp` belum lewat (toleransi jam 60 detik), `iat` ada | 401 |
| umur token (`exp - iat`) paling lama 10 menit | 401, supaya token yang bocor cepat basi |
| `iss` = `coachbook-frontend`, `aud` berisi `coachbook-backend` | 401 |
| peran cocok dengan aturan endpoint | 403 |
| data milik sendiri (misal `customerId` sama dengan id yang diminta) | 403 "You can only access your own data" |
| aturan peran di service (misal hanya admin yang membatalkan booking yang sudah dibayar) | 403 dengan alasannya, misal "Only an admin can cancel a paid booking" |

Frontend membuat token baru untuk setiap panggilan, berumur 5 menit, dari data di sesi. Begitu sesi berakhir, frontend tidak lagi bisa membuat token untuk pengguna itu.

### Kenapa JWT, bukan sesi, di backend

Sesi di backend butuh tempat simpan sesi bersama antara frontend dan backend (misal Redis), atau backend harus bertanya ke frontend di setiap request. Keduanya menambah komponen. JWT memindahkan bukti identitas ke dalam request itu sendiri. Logout tetap terjadi di sesi browser.

### Kenapa HS256, bukan RS256

- HS256 memakai satu secret untuk membuat dan memeriksa tanda tangan. Cocok karena pembuat token (frontend) dan pemeriksa (backend) ada di satu sistem yang sama-sama milik kita.
- RS256 memakai private key untuk membuat dan public key untuk memeriksa. Dibutuhkan jika banyak pihak memeriksa token, atau pemeriksa tidak boleh bisa membuat token (seperti token Google).
- Kelemahan HS256 yang diterima: siapa pun yang memegang secret bisa membuat token, termasuk backend dan script pengujian. Karena itu secret disimpan di Vault, tidak pernah di-commit, minimal 32 byte, dan bisa dirotasi.
- Pindah ke RS256 jika nanti ada layanan lain yang perlu memeriksa token tetapi tidak boleh membuatnya.
- Token Google tidak dipakai langsung ke backend karena tidak membawa peran CoachBook, berumur satu jam, dan tidak bisa dibuat oleh script pengujian.

### Pengujian dengan token

`scripts/token.sh PERAN [ID]` mencetak JWT yang sama persis dengan buatan frontend, memakai `JWT_SECRET` dari `.env`. Slumber (`slumber.yml`) memanggil script ini untuk setiap request, jadi mengganti peran cukup dengan memilih profil. Tidak ada endpoint pembuat token di backend, supaya tidak ada pintu belakang yang bisa terbawa ke produksi.

## 3. Data

ERD dan tabel lengkap ada di `DATABASE.md`. Payment adalah transaksi ketiga (`@ManyToOne` ke Booking). Satu booking bisa punya lebih dari satu payment jika pembayaran pertama gagal atau kedaluwarsa, tapi hanya satu yang boleh `PAID`, dijaga oleh constraint database.

Schema dibuat dengan **Flyway** (`backend/src/main/resources/db/migration`), data contoh di `db/seed` yang hanya ikut di profil `dev` dan `demo`. Hibernate diset `ddl-auto=validate`, jadi entity dan schema dicek cocok saat start.

## 4. Pembayaran

Seperti payment gateway sungguhan (Midtrans, Xendit, Stripe), mockpay mengabari hasil pembayaran lewat **HTTP webhook** ke URL yang didaftarkan, dengan tanda tangan:

```mermaid
flowchart TB
  P[mockpay] -->|HTTP webhook, X-Signature + X-Timestamp| W[backend: POST /payment/webhook]
  W -->|1. cek tanda tangan dan umur<br/>2. PaymentResultHandler.apply<br/>dalam satu transaksi| D[(MySQL: payment_event,<br/>payment, booking)]
  W -->|200 jika sukses,<br/>selain itu mockpay mencoba lagi| P
  D -->|setelah commit| N[notification_log<br/>booking.confirmed]
```

### Tahap demi tahap

```mermaid
sequenceDiagram
  participant C as Customer
  participant F as frontend
  participant A as backend
  participant P as mockpay
  C->>F: pilih paket, tanggal, jam
  F->>A: POST /booking/add (JWT CUSTOMER)
  A->>A: validasi + bentrok jadwal, simpan booking PENDING_PAYMENT dan payment PENDING
  A->>P: POST /charges {amount, reference PAY-..., callbackUrl} + Idempotency-Key PAY-...
  P-->>A: providerRef, checkoutUrl
  A-->>F: booking + checkoutUrl
  C->>P: buka checkoutUrl, klik Bayar
  P->>P: event {eventId, type payment.paid, providerRef, amount, paidAt}
  P->>A: POST /payment/webhook, X-Timestamp, X-Signature
  A->>A: HMAC-SHA256(timestamp + "." + body) cocok? umur di bawah 5 menit?
  A->>A: satu transaksi: kunci payment (FOR UPDATE), simpan payment_event (eventId UNIQUE), cek nominal dan status
  A->>A: payment PAID, booking CONFIRMED
  A-->>P: 200 APPLIED
  A->>A: setelah commit: catat notifikasi booking.confirmed
  C->>F: buka halaman tagihan, status terkonfirmasi
```

| # | Tahap | Detail |
|---|---|---|
| 1 | Buat tagihan | booking dan payment disimpan dalam satu transaksi; `expiresAt` = sekarang + 15 menit |
| 2 | Minta tagihan ke gateway | nomor payment dikirim sebagai `Idempotency-Key`, jadi jika request ini terkirim dua kali (timeout lalu dicoba ulang), mockpay tetap hanya membuat satu tagihan |
| 3 | Gateway mengirim hasil | `X-Signature = HMAC-SHA256(X-Timestamp + "." + body, WEBHOOK_SECRET)`. Jika backend tidak menjawab 2xx, mockpay mencoba lagi 3 kali (jeda 2 detik, 10 detik, 30 detik). Halaman mockpay menampilkan setiap percobaan dan jawabannya, dan punya tombol "Kirim ulang webhook" dengan event yang sama |
| 4 | Webhook diterima | tanda tangan salah: 401. Timestamp lebih tua dari 5 menit: 401 (mencegah replay, yaitu webhook lama yang disadap lalu dikirim ulang). Lolos: diproses langsung, lalu dijawab 200 dengan hasilnya (`APPLIED`, `IGNORED`, atau `REJECTED`). Event yang sudah pernah diproses dijawab dengan hasil yang sama tanpa perubahan |
| 5 | Memproses hasil | dalam satu transaksi: ambil payment dengan kunci baris, simpan `payment_event`, bandingkan nominal dengan tagihan, terapkan tabel transisi di bawah |
| 6 | Pemrosesan gagal | transaksi dibatalkan seluruhnya (tidak ada perubahan setengah jadi) dan webhook dijawab bukan 2xx, sehingga mockpay mengirim ulang sesuai jadwal di tahap 3 |
| 7 | Webhook tidak pernah datang | job tiap menit membuat payment PENDING yang lewat `expiresAt` menjadi EXPIRED. Booking menjadi EXPIRED (slot terbuka lagi) jika tidak punya payment PENDING dan semua batas waktunya lewat; selama itu pelanggan masih bisa bayar ulang setelah gagal, maksimal 3 percobaan per booking. Tombol "Cek status" memanggil `POST /payment/checkStatus/{id}`, yang menanyakan `GET mockpay/charges/{providerRef}` (rekonsiliasi) lalu memproses hasilnya lewat handler yang sama dengan id event dari mockpay, sehingga webhook yang datang terlambat menjadi duplikat untuk kasus "sudah bayar tapi webhook hilang" |

### Transisi saat hasil pembayaran diproses

| Event | Kondisi | Hasil | Catatan di `payment_event.outcome` |
|---|---|---|---|
| `payment.paid` | payment PENDING, booking PENDING_PAYMENT, nominal cocok | payment PAID, booking CONFIRMED, notifikasi `booking.confirmed` | `APPLIED` |
| `payment.paid` | payment PENDING, booking PENDING_PAYMENT, nominal cocok, ada percobaan lain yang masih PENDING | percobaan lain itu menjadi EXPIRED | |
| `payment.paid` | booking sudah EXPIRED atau CANCELLED | tidak ada perubahan booking; payment menjadi `REFUND_DUE` dan muncul di `GET /payment/getAll?status=REFUND_DUE` untuk admin | `IGNORED` |
| `payment.paid` | nominal berbeda | tidak ada perubahan | `REJECTED` |
| `payment.failed` | payment PENDING | payment FAILED; booking tetap menunggu, customer bisa bayar ulang (payment baru) | `APPLIED` |
| apa pun | `eventId` sudah pernah diproses | tidak ada perubahan dan tidak ada baris baru; webhook dijawab 200 dengan outcome pertama | tetap outcome pertama |
| apa pun | `providerRef` tidak dikenal | tidak ada perubahan | `REJECTED` |
| apa pun | payment sudah PAID atau REFUND_DUE | tidak ada perubahan | `IGNORED` |

### Keamanan pembayaran

| Ancaman | Penangkal |
|---|---|
| Webhook palsu | HMAC dengan `WEBHOOK_SECRET` yang hanya diketahui mockpay dan backend |
| Webhook lama dikirim ulang | `X-Timestamp` maksimal 5 menit dan ikut ditandatangani |
| Event yang sama diproses dua kali | `payment_event.event_id` UNIQUE |
| Nominal dimanipulasi | handler membandingkan nominal event dengan tagihan |
| Satu booking dibayar dua kali | constraint `paid_booking_id` UNIQUE |
| Hasil hilang karena error | transaksi dibatalkan, mockpay mengirim ulang webhook; tombol Cek status sebagai cadangan |
| Dua event untuk payment yang sama bersamaan | kunci baris `SELECT ... FOR UPDATE` |

### Memicu pembayaran secara manual

Yang benar-benar dicoba di compose:

| Percobaan | Hasil |
|---|---|
| klik Bayar di mockpay | webhook 200, booking `CONFIRMED`, log "email to ..." dan baris `notification_log` |
| kirim ulang webhook yang sama dari halaman mockpay | 200 dengan hasil pertama, tidak ada perubahan |
| `webhook.sh` dengan secret salah | 401 "Invalid webhook signature" |
| `webhook.sh` dengan timestamp 10 menit lalu | 401 "Webhook timestamp is too old or in the future" |
| `webhook.sh` dengan nominal salah | 200 `REJECTED`, payment tetap `PENDING` |

mockpay menyimpan tagihan di memori. Setelah mockpay dinyalakan ulang, tagihan lama tidak dikenal lagi ("Cek status" menjawab "mockpay refused the request: Charge ... not found"); payment itu kedaluwarsa dengan sendirinya, lalu pelanggan membayar ulang.

| Tujuan | Cara |
|---|---|
| Uji alur lengkap seperti aslinya | klik Bayar atau Gagalkan di halaman mockpay (`checkoutUrl` dari respons `POST /booking/add`; `http://localhost:8095/` mendaftar semua tagihan) |
| Uji webhook tanpa halaman mockpay | `scripts/webhook.sh PROVIDER_REF paid AMOUNT [EVENT_ID]` membuat body, timestamp, dan tanda tangan yang benar lalu mengirimnya. EVENT_ID yang sama dua kali memperlihatkan bahwa kiriman kedua tidak mengubah apa pun; `TIMESTAMP=...` dan `SECRET=...` memperlihatkan 401. Slumber hanya punya contoh webhook tanpa tanda tangan, karena tanda tangan harus dihitung ulang setiap kali |

### Status booking

```mermaid
stateDiagram-v2
  [*] --> PENDING_PAYMENT: booking dibuat
  PENDING_PAYMENT --> CONFIRMED: payment PAID
  PENDING_PAYMENT --> EXPIRED: lewat 15 menit
  PENDING_PAYMENT --> CANCELLED: dibatalkan customer atau admin
  CONFIRMED --> COMPLETED: coach menandai selesai
  CONFIRMED --> CANCELLED: dibatalkan admin, payment PAID jadi REFUND_DUE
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
| Admin | `/admin/**` | dashboard; CRUD Sport, Venue, Coach (dengan jadwal mingguan), Customer di `/admin/sport`, `/admin/venue`, `/admin/coach`, `/admin/customer` (`/baru`, `/{id}/ubah`, `/{id}/hapus`); `/admin/paket`, `/admin/booking` (+ `/baru`, `/{id}`), `/admin/pembayaran` (+ `/{id}`) |

Syarat rubrik (form dengan datalist, tabel relasi, modal hapus, notifikasi) dipenuhi di area admin, persis seperti tugas Pertemuan 11 sampai 14.

## 6. Menjalankan

```mermaid
flowchart TB
  subgraph compose[docker compose]
    MY[(mysql:8.4, host 3317)]
    BE[backend :8090]
    FE[frontend :8080]
    MP[mockpay :8095]
  end
  FE --> BE
  BE --> MY
  BE --> MP
  MP --> BE
```

- `docker compose up --build` menjalankan semuanya. `.env` berisi `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `COACHBOOK_ADMIN_EMAILS`, `JWT_SECRET`, `WEBHOOK_SECRET`, `MOCKPAY_SERVER_KEY`.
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
```

| Domain | Ke | Kenapa publik |
|---|---|---|
| `coachbook-app.arisjirat.com` | frontend | aplikasi utama, login Google |
| `coachbook-pay.arisjirat.com` | mockpay | browser customer membuka halaman bayar |
| `coachbook-api.arisjirat.com` | backend | pengujian dengan Slumber dan webhook manual ke versi online; setiap endpoint dijaga JWT dan peran, webhook dijaga tanda tangan |

Subdomain dibuat satu tingkat (`coachbook-pay`, bukan `pay.coachbook`) karena wildcard DNS dan sertifikat Cloudflare hanya mencakup `*.arisjirat.com`. MySQL hanya ClusterIP, tidak dibuka ke internet.

| Bagian | Isi | Lokasi |
|---|---|---|
| Image | `ghcr.io/arisros/coachbook-frontend`, `-backend`, `-mockpay`, tag `<git-sha-short>` (bukan `latest`) | dibangun GitHub Actions di repo `coachbook-app` |
| Manifest | Kustomize `base/` (3 Deployment + Service NodePort, MySQL Deployment + Service + PVC, VaultStaticSecret) dan `overlays/production/` (tag image) | `homelab-platform/apps/coachbook/` |
| ArgoCD | Application `coachbook`, auto-sync dari `master` | `homelab-platform/argocd/applications/apps/coachbook.yaml` |
| Rahasia | `secret/apps/coachbook` di Vault: Google client, `JWT_SECRET`, `WEBHOOK_SECRET`, `MOCKPAY_SERVER_KEY`, password MySQL | disinkronkan VaultStaticSecret ke Secret `coachbook-secrets` |
| Jaringan | DNAT NodePort di homelab, blok Caddy di VPS per domain | seperti `apps/payslipmu/DEPLOY.md` |
| Label | 8 label wajib (`cluster`, `namespace`, `app`, `service`, `env`, `version`, `site`, `team`) | semua manifest |

Profil `dev` (data contoh, secret bawaan untuk laptop) tidak pernah dipakai di homelab; manifest memakai profil `prod`, dan backend menolak start jika `JWT_SECRET` kosong atau kurang dari 32 byte.

### Anggaran memori

Homelab sudah memakai sekitar 5,5 GB, jadi setiap komponen diberi batas:

| Komponen | Limit | Cara menekan |
|---|---|---|
| backend | 512Mi | heap maksimal 50% (`-XX:MaxRAMPercentage=50`), SerialGC, stack thread 512k, satu replica. Terukur sekitar 400 MiB setelah alur pembayaran dipakai; dengan 384Mi dan heap 75% prosesnya sudah menyentuh 366 MiB, terlalu dekat dengan OOM kill |
| frontend | 320Mi | sama |
| mockpay | 256Mi | heap 50%, SerialGC, `-XX:TieredStopAtLevel=1` (kompiler JIT ringan); terukur sekitar 190 MiB |
| MySQL 8 | 384Mi | buffer pool 128M, 50 koneksi, `--performance-schema=OFF`; terukur sekitar 230 MiB di compose |
| Total | sekitar 1,5 GiB | |

### Yang perlu dicek sebelum deploy

- Vault di homelab tercatat sering ter-seal setelah k3d restart. Jika belum dibuka, Secret dibuat sementara dengan `kubectl` seperti catatan payslipmu, lalu dipindah ke VaultStaticSecret.
- NodePort 30111 sampai 30113 belum dipakai app lain saat dicek (14 Desember 2026); dicek ulang sebelum deploy.
- Spring di belakang proxy memakai `server.forward-headers-strategy=framework`, supaya redirect login Google memakai `https://coachbook-app.arisjirat.com`.

## 8. Pengujian

| Lapisan | Isi |
|---|---|
| Unit test service | validasi relasi, bentrok jadwal, nomor transaksi, transisi status booking, `applyResult` (PAID, FAILED, event ganda, nominal salah, payment sudah PAID) |
| Unit test keamanan | token sah, kedaluwarsa, tanda tangan salah, umur terlalu panjang, peran salah, data milik orang lain; webhook dengan tanda tangan benar, salah, tidak ada, dan timestamp lama |
| Integration test | backend dengan MySQL dari Testcontainers: webhook masuk, booking menjadi CONFIRMED, event ganda diabaikan |
| Slumber | `slumber.yml` berisi semua endpoint dan kasus error, token dari `scripts/token.sh`, webhook dari `scripts/webhook.sh`; dipakai sebagai bukti uji endpoint (setara Postman) |
| E2E (opsional) | Playwright dengan profil `demo`: customer booking, bayar di mockpay, admin melihat CONFIRMED |

## 9. Yang sengaja tidak dibuat

- Refund sungguhan, email sungguhan, notifikasi push.
- Pembayaran sungguhan; semua lewat mockpay.
- Backend memeriksa token Google sendiri (OAuth resource server ke Google); token Google tidak membawa peran CoachBook.
- Lebih dari satu replica per aplikasi, autoscaling, atau database terkelola; homelab memakai satu instance per komponen.

## 10. Keputusan

| # | Keputusan | Alternatif yang ditolak |
|---|---|---|
| 1 | Login Google di frontend (sesi), frontend ke backend dengan JWT HS256 umur 5 menit, backend memeriksa tanda tangan dan peran | API key + header identitas polos (pemegang key bisa mengaku sebagai siapa saja); token Google langsung (tanpa peran, tidak bisa dibuat untuk pengujian) |
| 2 | Peran dari daftar email admin dan `coach.email`, sisanya customer | tabel user dan role terpisah (lebih banyak CRUD) |
| 3 | Payment sebagai transaksi ketiga | status bayar sebagai kolom di Booking (tidak bisa mencatat percobaan bayar yang gagal) |
| 4 | Webhook diproses langsung dalam satu transaksi; jika gagal, gateway mengirim ulang | antrean pesan (message broker) di antara webhook dan pemrosesan: menambah satu server lagi, padahal gateway sudah mengirim ulang sendiri dan trafiknya kecil |
| 5 | mockpay sebagai aplikasi terpisah | endpoint palsu di dalam backend (alur gateway tidak terlihat nyata) |
| 6 | Flyway untuk schema dan seed | `ddl-auto=update` seperti modul (schema tidak terkontrol) |
| 7 | Profil `demo` dengan tombol akun contoh untuk E2E | hanya Google (E2E tidak bisa login otomatis) |
| 8 | Deploy ke homelab lewat ArgoCD, tiga domain | hanya jalan di laptop (dosen tidak bisa mencoba sendiri) |
| 9 | Backend publik di `coachbook-api`, dijaga JWT dan peran | backend internal saja (pengujian ke versi online lewat port-forward) |
| 10 | Token pengujian dibuat oleh script dengan secret dari `.env` | endpoint pembuat token di backend (pintu belakang yang bisa terbawa ke produksi) |
