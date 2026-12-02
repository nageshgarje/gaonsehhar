CREATE TABLE IF NOT EXISTS bills (
  id BIGSERIAL PRIMARY KEY,
  order_id BIGINT NOT NULL UNIQUE REFERENCES orders(id),
  bill_number VARCHAR(40) NOT NULL UNIQUE,
  issued_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
  total NUMERIC(12,2) NOT NULL CHECK (total >= 0),
  recipient_phone VARCHAR(20),
  sms_status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
  sms_reference VARCHAR(120),
  sms_error VARCHAR(500),
  sms_sent_at TIMESTAMPTZ,
  version BIGINT NOT NULL DEFAULT 0
);
CREATE INDEX IF NOT EXISTS idx_products_low_stock ON products(active, stock);
