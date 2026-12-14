INSERT INTO sport (sport_id, sport_name, category, description, min_players, max_players, active, theme_color, icon)
VALUES
  (1, 'Surfing', 'OUTDOOR', 'Berselancar di ombak pantai', 1, 2, 1, '#19C3CF', 'surf'),
  (2, 'Skateboard', 'OUTDOOR', 'Skateboard di skatepark', 1, 4, 1, '#FF6B1A', 'skate'),
  (3, 'Minisoccer', 'OUTDOOR', 'Sepak bola lapangan kecil', 5, 10, 1, '#3FBF55', 'soccer'),
  (4, 'Renang', 'INDOOR', 'Renang di kolam', 1, 3, 1, '#7AA0FF', 'swim')
AS seed
ON DUPLICATE KEY UPDATE sport_name = seed.sport_name;

INSERT INTO venue (venue_id, venue_name, address, city, latitude, longitude, gmaps_url, phone_number, court_count, open_time, close_time)
VALUES
  (1, 'Pantai Batu Bolong', 'Jl. Pantai Batu Bolong, Canggu', 'Badung', -8.659000, 115.130200, NULL, '0361111001', 1, '05:30', '18:00'),
  (2, 'Pantai Kuta', 'Jl. Pantai Kuta', 'Badung', -8.718400, 115.168600, NULL, '0361111002', 1, '06:00', '18:00'),
  (3, 'Skatepark Kuningan', 'Jl. HR Rasuna Said', 'Jakarta Selatan', -6.221100, 106.832000, NULL, '0217199002', 1, '08:00', '21:00'),
  (4, 'Arena Kemang', 'Jl. Kemang Raya 10', 'Jakarta Selatan', -6.261500, 106.813100, NULL, '0217199001', 3, '06:00', '23:00'),
  (5, 'Arena Cibubur', 'Jl. Alternatif Cibubur 5', 'Jakarta Timur', NULL, NULL, NULL, '0218455001', 2, '07:00', '22:00'),
  (6, 'Kolam Senayan', 'Kompleks Gelora Bung Karno', 'Jakarta Pusat', -6.218600, 106.802300, NULL, '0215700001', 8, '05:30', '20:00')
AS seed
ON DUPLICATE KEY UPDATE venue_name = seed.venue_name;

INSERT INTO coach (coach_id, coach_name, phone_number, email, experience_years, rating, bio, active)
VALUES
  (1, 'Coach Made', '081234567001', 'made.surf@example.com', 8, 4.9, 'Surfer lokal Canggu, spesialis pemula dan anak.', 1),
  (2, 'Coach Wayan', '081234567002', 'wayan.surf@example.com', 6, 4.7, 'Pelatih surf skate dan keseimbangan.', 1),
  (3, 'Coach Dimas', '081234567003', 'dimas.skate@example.com', 5, 4.7, 'Skater street, mengajar dasar sampai kickflip.', 1),
  (4, 'Coach Bayu', '081234567004', 'bayu.soccer@example.com', 10, 4.8, 'Mantan pemain futsal, fokus taktik tim.', 1),
  (5, 'Coach Rendy', '081234567005', 'rendy.gk@example.com', 3, 4.5, 'Pelatih kiper muda.', 1),
  (6, 'Coach Lestari', '081234567006', 'lestari.swim@example.com', 9, 4.9, 'Pelatih renang anak dan gaya bebas.', 1),
  (7, 'Coach Yoga', '081234567007', 'yoga.swim@example.com', 6, 4.6, 'Pelatih persiapan lomba renang.', 0)
AS seed
ON DUPLICATE KEY UPDATE coach_name = seed.coach_name;

INSERT INTO coach_availability (availability_id, coach_id, day_of_week, start_time, end_time)
VALUES
  (1, 1, 1, '06:00', '11:00'), (2, 1, 1, '15:00', '18:00'), (3, 1, 2, '06:00', '11:00'), (4, 1, 3, '06:00', '11:00'),
  (5, 1, 4, '06:00', '11:00'), (6, 1, 5, '06:00', '11:00'), (7, 1, 6, '05:30', '12:00'),
  (8, 2, 6, '06:00', '12:00'), (9, 2, 7, '06:00', '12:00'),
  (10, 3, 3, '14:00', '20:00'), (11, 3, 4, '14:00', '20:00'), (12, 3, 5, '14:00', '20:00'), (13, 3, 6, '14:00', '20:00'), (14, 3, 7, '09:00', '15:00'),
  (15, 4, 1, '16:00', '22:00'), (16, 4, 3, '16:00', '22:00'), (17, 4, 5, '16:00', '22:00'), (18, 4, 6, '16:00', '22:00'),
  (19, 6, 1, '05:30', '11:00'), (20, 6, 2, '05:30', '11:00'), (21, 6, 3, '05:30', '11:00'), (22, 6, 6, '05:30', '11:00')
AS seed
ON DUPLICATE KEY UPDATE start_time = seed.start_time;

INSERT INTO training_package (package_id, package_number, coach_id, sport_id, venue_id, package_name, duration_minutes, price, max_participants, active)
VALUES
  (1, 'PKT-20261201-0001', 1, 1, 1, 'Surfing pemula', 90, 350000, 2, 1),
  (2, 'PKT-20261201-0002', 1, 1, 1, 'Surfing menengah', 120, 450000, 2, 1),
  (3, 'PKT-20261203-0003', 2, 1, 2, 'Surf skate drill', 60, 250000, 2, 1),
  (4, 'PKT-20261202-0004', 3, 2, 3, 'Skateboard dasar', 60, 150000, 3, 1),
  (5, 'PKT-20261202-0005', 3, 2, 3, 'Ollie sampai kickflip', 90, 220000, 3, 1),
  (6, 'PKT-20261204-0006', 4, 3, 4, 'Minisoccer taktik', 90, 600000, 10, 1),
  (7, 'PKT-20261204-0007', 5, 3, 5, 'Kiper muda', 60, 300000, 4, 1),
  (8, 'PKT-20261205-0008', 6, 4, 6, 'Renang gaya bebas', 60, 200000, 2, 1),
  (9, 'PKT-20261205-0009', 6, 4, 6, 'Renang anak', 45, 150000, 3, 1),
  (10, 'PKT-20261205-0010', 7, 4, 6, 'Persiapan lomba', 120, 400000, 1, 0)
AS seed
ON DUPLICATE KEY UPDATE package_name = seed.package_name, package_number = seed.package_number;

INSERT INTO customer (customer_id, customer_number, customer_name, email, phone_number, date_of_birth, gender, address)
VALUES
  (1, 'CUS-0001', 'Raka Pratama', 'raka.pratama@example.com', '081300000001', '2001-03-14', 'L', 'Jakarta Selatan'),
  (2, 'CUS-0002', 'Nadia Putri', 'nadia.putri@example.com', '081300000002', '2003-07-02', 'P', 'Jakarta Selatan'),
  (3, 'CUS-0003', 'Salsa Ramadhani', 'salsa.r@example.com', '081300000003', '2000-11-20', 'P', 'Jakarta Pusat'),
  (4, 'CUS-0004', 'Dewi Anggraini', 'dewi.a@example.com', '081300000004', '1998-05-09', 'P', 'Badung'),
  (5, 'CUS-0005', 'Garuda FC', 'garuda.fc@example.com', '081300000005', NULL, NULL, 'Jakarta Selatan')
AS seed
ON DUPLICATE KEY UPDATE customer_name = seed.customer_name;
