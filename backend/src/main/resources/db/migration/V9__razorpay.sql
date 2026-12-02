-- Online payments through Razorpay
ALTER TABLE orders ADD COLUMN IF NOT EXISTS razorpay_order_id VARCHAR(40);
ALTER TABLE orders ADD COLUMN IF NOT EXISTS razorpay_payment_id VARCHAR(40);
ALTER TABLE orders ADD COLUMN IF NOT EXISTS paid_at TIMESTAMPTZ;
CREATE UNIQUE INDEX IF NOT EXISTS uq_orders_razorpay_order ON orders(razorpay_order_id);
CREATE INDEX IF NOT EXISTS idx_orders_unpaid_online ON orders(payment_method, payment_status, status, created_at);
