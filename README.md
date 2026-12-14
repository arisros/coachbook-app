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
curl -H "X-Api-Key: dev-api-key" http://localhost:8090/sport/getAll
docker compose down               # berhenti, data tetap ada; tambah -v untuk menghapus data
```

| Layanan | Alamat di laptop |
|---|---|
| backend | http://localhost:8090 (semua endpoint wajib header `X-Api-Key`) |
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

Sukses 200 dengan `Status`; kesalahan input 400 dan error lain 500, keduanya berbentuk `{"status": {"responseCode", "responseMessage"}}`.

## Test

```sh
mvn -f backend/pom.xml verify
```

Termasuk test integrasi dengan MySQL 8.4 sungguhan lewat Testcontainers, jadi Docker harus berjalan. Dengan OrbStack, arahkan Testcontainers ke socket-nya:

```sh
DOCKER_HOST=unix://$HOME/.orbstack/run/docker.sock mvn -f backend/pom.xml verify
```
