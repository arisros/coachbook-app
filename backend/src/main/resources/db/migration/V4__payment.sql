CREATE TABLE payment (
  payment_id BIGINT NOT NULL AUTO_INCREMENT,
  payment_number VARCHAR(20) NOT NULL,
  booking_id BIGINT NOT NULL,
  amount DECIMAL(12, 0) NOT NULL,
  method VARCHAR(10) NOT NULL,
  status VARCHAR(10) NOT NULL,
  provider_ref VARCHAR(40),
  checkout_url VARCHAR(500),
  expires_at DATETIME NOT NULL,
  paid_at DATETIME,
  created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  paid_booking_id BIGINT GENERATED ALWAYS AS (IF(status = 'PAID', booking_id, NULL)) STORED,
  PRIMARY KEY (payment_id),
  UNIQUE KEY uk_payment_number (payment_number),
  UNIQUE KEY uk_payment_provider_ref (provider_ref),
  UNIQUE KEY uk_payment_paid_booking (paid_booking_id),
  KEY ix_payment_status_expires (status, expires_at),
  KEY ix_payment_booking (booking_id),
  CONSTRAINT fk_payment_booking FOREIGN KEY (booking_id) REFERENCES booking (booking_id) ON DELETE RESTRICT,
  CONSTRAINT ck_payment_amount CHECK (amount > 0),
  CONSTRAINT ck_payment_method CHECK (method IN ('QRIS', 'VA', 'EWALLET')),
  CONSTRAINT ck_payment_status CHECK (status IN ('PENDING', 'PAID', 'FAILED', 'EXPIRED', 'REFUND_DUE'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE payment_event (
  id BIGINT NOT NULL AUTO_INCREMENT,
  event_id VARCHAR(64) NOT NULL,
  payment_id BIGINT,
  type VARCHAR(30) NOT NULL,
  source VARCHAR(10) NOT NULL,
  outcome VARCHAR(20) NOT NULL,
  raw_payload JSON NOT NULL,
  received_at DATETIME NOT NULL,
  PRIMARY KEY (id),
  UNIQUE KEY uk_payment_event_event_id (event_id),
  KEY ix_payment_event_payment (payment_id),
  CONSTRAINT fk_payment_event_payment FOREIGN KEY (payment_id) REFERENCES payment (payment_id) ON DELETE RESTRICT,
  CONSTRAINT ck_payment_event_source CHECK (source IN ('WEBHOOK', 'RECONCILE')),
  CONSTRAINT ck_payment_event_outcome CHECK (outcome IN ('RECEIVED', 'APPLIED', 'IGNORED', 'REJECTED'))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;

CREATE TABLE notification_log (
  id BIGINT NOT NULL AUTO_INCREMENT,
  booking_id BIGINT NOT NULL,
  event_type VARCHAR(30) NOT NULL,
  recipient VARCHAR(120) NOT NULL,
  message VARCHAR(500) NOT NULL,
  sent_at DATETIME NOT NULL,
  PRIMARY KEY (id),
  KEY ix_notification_booking (booking_id),
  CONSTRAINT fk_notification_booking FOREIGN KEY (booking_id) REFERENCES booking (booking_id) ON DELETE CASCADE
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4;
