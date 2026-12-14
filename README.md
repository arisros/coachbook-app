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
| Transaksi: paket latihan, booking, pembayaran | berikutnya |
| Frontend, mockpay | belum |

## Menjalankan

```sh
cp .env.example .env              # sekali saja; isi rahasia di sini
docker compose up -d --build      # MySQL 8.4, backend
curl -H "Authorization: Bearer $(scripts/token.sh ADMIN)" http://localhost:8090/sport/getAll
docker compose down               # berhenti, data tetap ada; tambah -v untuk menghapus data
```

| Layanan | Alamat di laptop |
|---|---|
| backend | http://localhost:8090 (semua endpoint kecuali health check wajib `Authorization: Bearer <JWT>`) |
| MySQL | `localhost:3317`, database `coachbook` |

Profil `dev` (bawaan di compose) mengisi data contoh: 4 olahraga, 6 lapangan, 7 coach dengan jadwalnya, dan 5 pelanggan.

## Endpoint master

Pola yang sama untuk `sport`, `venue`, `coach`, `customer`:

| Method | URL |
|---|---|
| POST | `/{e}/add` |
| GET | `/{e}/getAll` |
| GET | `/{e}/getById/{id}` |
| PUT | `/{e}/update/{id}` |
| DELETE | `/{e}/deleteById/{id}` |
| GET, PUT | `/coach/{id}/availability` (seluruh jadwal mingguan sekaligus) |

Sukses 200 dengan `Status`; kesalahan input 400, token tidak ada atau tidak sah 401, peran tidak boleh 403, error lain 500, semuanya berbentuk `{"status": {"responseCode", "responseMessage"}}`.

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
| `PUBLIC`, `CUSTOMER`, `COACH`, `ADMIN` | membaca olahraga, lapangan, coach, jadwal coach |
| `CUSTOMER` | membaca dan mengubah data pelanggannya sendiri (email tetap) |
| `ADMIN` | semua |

Koleksi request ada di `slumber.yml`, satu profil per peran. Setiap request membuat token baru lewat `scripts/token.sh`.

```sh
slumber                                   # TUI
slumber request customer_get_other -p customer   # CLI: customer 1 membaca data customer 2, hasilnya 403
```

## Test

```sh
mvn -f backend/pom.xml verify
```

Termasuk test integrasi dengan MySQL 8.4 sungguhan lewat Testcontainers, jadi Docker harus berjalan. Dengan OrbStack, arahkan Testcontainers ke socket-nya:

```sh
DOCKER_HOST=unix://$HOME/.orbstack/run/docker.sock mvn -f backend/pom.xml verify
```
