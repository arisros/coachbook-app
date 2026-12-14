CREATE TABLE sport (
  sport_id BIGINT NOT NULL AUTO_INCREMENT,
  sport_name VARCHAR(60) NOT NULL,
  category VARCHAR(10) NOT NULL,
  description VARCHAR(500),
  min_players INT NOT NULL,
  max_players INT NOT NULL,
  active BIT(1) NOT NULL DEFAULT 1,
  theme_color VARCHAR(7),
  icon VARCHAR(20),
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (sport_id),
  UNIQUE KEY uk_sport_name (sport_name),
  CONSTRAINT ck_sport_category CHECK (category IN ('INDOOR', 'OUTDOOR')),
  CONSTRAINT ck_sport_players CHECK (min_players > 0 AND max_players >= min_players)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE venue (
  venue_id BIGINT NOT NULL AUTO_INCREMENT,
  venue_name VARCHAR(100) NOT NULL,
  address VARCHAR(255) NOT NULL,
  city VARCHAR(60) NOT NULL,
  latitude DOUBLE,
  longitude DOUBLE,
  gmaps_url VARCHAR(500),
  phone_number VARCHAR(20) NOT NULL,
  court_count INT NOT NULL DEFAULT 1,
  open_time TIME NOT NULL,
  close_time TIME NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (venue_id),
  KEY ix_venue_city (city),
  CONSTRAINT ck_venue_courts CHECK (court_count >= 1),
  CONSTRAINT ck_venue_hours CHECK (close_time > open_time),
  CONSTRAINT ck_venue_coordinate CHECK ((latitude IS NULL) = (longitude IS NULL))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE coach (
  coach_id BIGINT NOT NULL AUTO_INCREMENT,
  coach_name VARCHAR(100) NOT NULL,
  phone_number VARCHAR(20) NOT NULL,
  email VARCHAR(120) NOT NULL,
  experience_years INT NOT NULL,
  rating DOUBLE,
  bio VARCHAR(500),
  active BIT(1) NOT NULL DEFAULT 1,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (coach_id),
  UNIQUE KEY uk_coach_email (email),
  CONSTRAINT ck_coach_experience CHECK (experience_years >= 0),
  CONSTRAINT ck_coach_rating CHECK (rating IS NULL OR rating BETWEEN 0 AND 5)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE coach_availability (
  availability_id BIGINT NOT NULL AUTO_INCREMENT,
  coach_id BIGINT NOT NULL,
  day_of_week INT NOT NULL,
  start_time TIME NOT NULL,
  end_time TIME NOT NULL,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (availability_id),
  KEY ix_availability_coach_day (coach_id, day_of_week),
  CONSTRAINT fk_availability_coach FOREIGN KEY (coach_id) REFERENCES coach (coach_id) ON DELETE CASCADE,
  CONSTRAINT ck_availability_day CHECK (day_of_week BETWEEN 1 AND 7),
  CONSTRAINT ck_availability_time CHECK (end_time > start_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE customer (
  customer_id BIGINT NOT NULL AUTO_INCREMENT,
  customer_number VARCHAR(12) NOT NULL,
  customer_name VARCHAR(100) NOT NULL,
  email VARCHAR(120) NOT NULL,
  phone_number VARCHAR(20),
  date_of_birth DATE,
  gender VARCHAR(10),
  address VARCHAR(255),
  photo_url VARCHAR(500),
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (customer_id),
  UNIQUE KEY uk_customer_number (customer_number),
  UNIQUE KEY uk_customer_email (email)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
