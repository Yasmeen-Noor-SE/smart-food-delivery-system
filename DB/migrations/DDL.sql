CREATE TABLE users (
                       id              BIGSERIAL PRIMARY KEY,
                       email           VARCHAR(255) UNIQUE NOT NULL,
                       password_hash   VARCHAR(255) NOT NULL,
                       full_name       VARCHAR(255) NOT NULL,
                       phone_number    VARCHAR(30),
                       role            VARCHAR(20) NOT NULL,
                       is_active       BOOLEAN NOT NULL DEFAULT TRUE,
                       created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
INSERT INTO users (email, password_hash, full_name, phone_number, role, is_active)
VALUES (
           'admin@app.com',
           '$2a$10$S1rvdVmxWPBSTTu03lhUC.uDxmNMzAZRphAKfnNHqPXKAtJjFT87.',
           'Admin',
           '0000000000',
           'ADMIN',
           true
       );
CREATE TABLE restaurants (
                             id                      BIGSERIAL PRIMARY KEY,
                             manager_id              BIGINT NOT NULL REFERENCES users(id),
                             name                    VARCHAR(255) NOT NULL,
                             street                  VARCHAR(255),
                             city                    VARCHAR(255),
                             latitude                DOUBLE PRECISION NOT NULL,
                             longitude               DOUBLE PRECISION NOT NULL,
                             status                  VARCHAR(20) NOT NULL DEFAULT 'PENDING',
                             proof_url               TEXT,
                             icon_url                TEXT,
                             is_open                 BOOLEAN NOT NULL DEFAULT FALSE,
                             delivery_zone_radius_km DOUBLE PRECISION NOT NULL DEFAULT 5.0,
                             minimum_order_value     NUMERIC(10,2) NOT NULL DEFAULT 10.00,
                             created_at              TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE TABLE menu_items (
                            id            BIGSERIAL PRIMARY KEY,
                            restaurant_id BIGINT NOT NULL REFERENCES restaurants(id),
                            name          VARCHAR(255) NOT NULL,
                            description   TEXT,
                            price         NUMERIC(10,2) NOT NULL,
                            image_url     TEXT,
                            is_available  BOOLEAN NOT NULL DEFAULT TRUE,
                            is_active     BOOLEAN NOT NULL DEFAULT TRUE,
                            created_at    TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
CREATE TABLE orders (
                        id BIGSERIAL PRIMARY KEY,
                        customer_id BIGINT NOT NULL REFERENCES users(id),
                        restaurant_id BIGINT NOT NULL REFERENCES restaurants(id),
                        status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
                        delivery_address VARCHAR(255),
                        delivery_latitude DOUBLE PRECISION NOT NULL,
                        delivery_longitude DOUBLE PRECISION NOT NULL,
                        total_amount NUMERIC(10, 2) NOT NULL,
                        created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE order_items (
                             id BIGSERIAL PRIMARY KEY,
                             order_id BIGINT NOT NULL REFERENCES orders(id) ON DELETE CASCADE,
                             menu_item_id BIGINT NOT NULL REFERENCES menu_items(id),
                             item_name VARCHAR(255) NOT NULL,
                             unit_price NUMERIC(10, 2) NOT NULL,
                             quantity INT NOT NULL
);

BEGIN;
CREATE TABLE drivers (
                         id BIGSERIAL PRIMARY KEY,
                         full_name VARCHAR(255) NOT NULL CHECK (length(btrim(full_name)) > 0),
                         phone_number VARCHAR(16) NOT NULL UNIQUE CHECK (phone_number ~ '^\+?[0-9]{7,15}$'),
    latitude DOUBLE PRECISION NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude DOUBLE PRECISION NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    average_speed_kmh DOUBLE PRECISION NOT NULL CHECK (average_speed_kmh > 0 AND average_speed_kmh <= 200),
    vehicle_type VARCHAR(30) NOT NULL CHECK (vehicle_type IN ('BICYCLE','MOTORCYCLE','CAR','ELECTRIC_VEHICLE')),
    status VARCHAR(20) NOT NULL DEFAULT 'OFFLINE' CHECK (status IN ('AVAILABLE','BUSY','OFFLINE')),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0 CHECK (version >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CHECK (is_active OR status = 'OFFLINE')
);
ALTER TABLE orders ADD COLUMN driver_id BIGINT REFERENCES drivers(id);
CREATE INDEX drivers_available_idx ON drivers(id) WHERE is_active AND status = 'AVAILABLE';

CREATE UNIQUE INDEX orders_one_active_driver_idx ON orders(driver_id)
    WHERE driver_id IS NOT NULL AND status IN ('CONFIRMED','PREPARING','READY','OUT_FOR_DELIVERY');
COMMIT;

BEGIN;
ALTER TABLE drivers ADD COLUMN base_latitude DOUBLE PRECISION,
                    ADD COLUMN base_longitude DOUBLE PRECISION;
UPDATE drivers SET base_latitude=latitude,base_longitude=longitude;
ALTER TABLE drivers ALTER COLUMN base_latitude SET NOT NULL,
ALTER COLUMN base_longitude SET NOT NULL,
                    ADD CONSTRAINT drivers_base_latitude_valid CHECK (base_latitude BETWEEN -90 AND 90),
                    ADD CONSTRAINT drivers_base_longitude_valid CHECK (base_longitude BETWEEN -180 AND 180);
CREATE TABLE delivery_settings (
                                   id SMALLINT PRIMARY KEY CHECK (id=1),
                                   assignment_strategy VARCHAR(20) NOT NULL CHECK (assignment_strategy IN ('NEAREST','FASTEST'))
);
INSERT INTO delivery_settings(id,assignment_strategy) VALUES (1,'NEAREST');
CREATE INDEX orders_waiting_delivery_idx ON orders(created_at,id) WHERE status='READY' AND driver_id IS NULL;
COMMIT;

BEGIN;
CREATE TABLE notifications (
                               id BIGSERIAL PRIMARY KEY,
                               recipient_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
                               type VARCHAR(60) NOT NULL,
                               title VARCHAR(255) NOT NULL,
                               message TEXT NOT NULL,
                               related_order_id BIGINT REFERENCES orders(id) ON DELETE SET NULL,
                               created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
                               read_at TIMESTAMPTZ,
                               event_key VARCHAR(160) NOT NULL,
                               UNIQUE (recipient_user_id,event_key),
                               CHECK (length(btrim(type)) > 0),
                               CHECK (length(btrim(title)) > 0),
                               CHECK (length(btrim(message)) > 0),
                               CHECK (read_at IS NULL OR read_at >= created_at)
);
CREATE INDEX notifications_recipient_history_idx ON notifications(recipient_user_id,created_at DESC,id DESC);
CREATE INDEX notifications_recipient_unread_idx ON notifications(recipient_user_id) WHERE read_at IS NULL;
COMMIT;

BEGIN;
ALTER TABLE orders ADD COLUMN food_subtotal NUMERIC,
                   ADD COLUMN delivery_fee NUMERIC,
                   ADD COLUMN delivery_distance_km DOUBLE PRECISION;
UPDATE orders SET food_subtotal=total_amount, delivery_fee=0;
ALTER TABLE orders ALTER COLUMN food_subtotal SET NOT NULL,
ALTER COLUMN delivery_fee SET NOT NULL,
                   ADD CONSTRAINT orders_food_subtotal_valid CHECK (food_subtotal >= 0 AND food_subtotal <> 'NaN'::numeric),
                   ADD CONSTRAINT orders_delivery_fee_valid CHECK (delivery_fee >= 0 AND delivery_fee <> 'NaN'::numeric),
                   ADD CONSTRAINT orders_delivery_total_valid CHECK (total_amount = food_subtotal + delivery_fee),
                   ADD CONSTRAINT orders_delivery_distance_valid CHECK (
                       delivery_distance_km IS NULL OR
                       (delivery_distance_km >= 0 AND delivery_distance_km < 'Infinity'::double precision));
COMMIT;


BEGIN;
CREATE TABLE pricing_settings (
    id INTEGER PRIMARY KEY CHECK(id=1),
    base_fee NUMERIC(12,2) NOT NULL CHECK(base_fee>=0 AND base_fee<='1000000'),
    rate_per_km NUMERIC(12,2) NOT NULL CHECK(rate_per_km>=0 AND rate_per_km<='1000000'),
    peak_enabled BOOLEAN NOT NULL,
    peak_start TIME NOT NULL,
    peak_end TIME NOT NULL CHECK(peak_end<>peak_start),
    peak_multiplier NUMERIC(4,2) NOT NULL CHECK(peak_multiplier BETWEEN 1 AND 10),
    express_enabled BOOLEAN NOT NULL,
    express_surcharge NUMERIC(12,2) NOT NULL CHECK(express_surcharge>=0 AND express_surcharge<='1000000'),
    free_delivery_enabled BOOLEAN NOT NULL,
    free_delivery_threshold NUMERIC(12,2) NOT NULL CHECK(free_delivery_threshold>0 AND free_delivery_threshold<='1000000'),
    version BIGINT NOT NULL DEFAULT 0 CHECK(version>=0)
);
INSERT INTO pricing_settings VALUES(1,2.00,0.50,true,'18:00','21:00',1.25,true,3.00,true,80.00,0);
CREATE TABLE promotions (
    id BIGSERIAL PRIMARY KEY,
    restaurant_id BIGINT NOT NULL REFERENCES restaurants(id),
    code VARCHAR(24) NOT NULL UNIQUE CHECK(code ~ '^[A-Z0-9]{3,24}$'),
    percentage NUMERIC(5,2) NOT NULL CHECK(percentage>0 AND percentage<=100),
    minimum_subtotal NUMERIC(12,2) NOT NULL CHECK(minimum_subtotal>=0 AND minimum_subtotal<='1000000'),
    maximum_discount NUMERIC(12,2) CHECK(maximum_discount>0 AND maximum_discount<='1000000'),
    expires_on DATE NOT NULL,
    active BOOLEAN NOT NULL DEFAULT true,
    version BIGINT NOT NULL DEFAULT 0 CHECK(version>=0)
);
CREATE INDEX promotions_restaurant_idx ON promotions(restaurant_id,id DESC);
ALTER TABLE orders
    ADD COLUMN delivery_type VARCHAR(8) NOT NULL DEFAULT 'STANDARD' CHECK(delivery_type IN ('STANDARD','EXPRESS')),
    ADD COLUMN food_discount NUMERIC(12,2) NOT NULL DEFAULT 0 CHECK(food_discount>=0 AND food_discount<=food_subtotal),
    ADD COLUMN free_delivery_saving NUMERIC(12,2) NOT NULL DEFAULT 0 CHECK(free_delivery_saving>=0 AND free_delivery_saving<=delivery_fee),
    ADD COLUMN peak_surcharge NUMERIC(12,2) NOT NULL DEFAULT 0 CHECK(peak_surcharge>=0 AND peak_surcharge<'Infinity'::numeric),
    ADD COLUMN express_surcharge NUMERIC(12,2) NOT NULL DEFAULT 0 CHECK(express_surcharge>=0 AND express_surcharge<'Infinity'::numeric),
    ADD COLUMN promo_code VARCHAR(24),
    ADD COLUMN ready_at TIMESTAMPTZ;
ALTER TABLE orders DROP CONSTRAINT orders_delivery_total_valid;
ALTER TABLE orders ADD CONSTRAINT orders_delivery_total_valid
    CHECK(total_amount=food_subtotal-food_discount+delivery_fee-free_delivery_saving+peak_surcharge+express_surcharge),
    ADD CONSTRAINT orders_express_charge_valid CHECK(delivery_type='EXPRESS' OR express_surcharge=0);

UPDATE orders SET ready_at=created_at WHERE status IN ('READY','OUT_FOR_DELIVERY','DELIVERED');
CREATE INDEX orders_dispatch_priority_idx ON orders(delivery_type,ready_at,id) WHERE status='READY' AND driver_id IS NULL;
COMMIT;


BEGIN;
ALTER TABLE orders
    ADD COLUMN order_type VARCHAR(12),
    ADD COLUMN scheduled_for TIMESTAMPTZ,
    ADD COLUMN preparation_release_at TIMESTAMPTZ,
    ADD COLUMN assigned_trip_distance_km DOUBLE PRECISION;
UPDATE orders SET order_type=delivery_type;
ALTER TABLE orders ALTER COLUMN order_type SET NOT NULL;
ALTER TABLE orders ADD CONSTRAINT orders_type_valid CHECK(order_type IN ('STANDARD','EXPRESS','SCHEDULED')),
    ADD CONSTRAINT orders_type_delivery_consistent CHECK((order_type='EXPRESS' AND delivery_type='EXPRESS') OR (order_type IN ('STANDARD','SCHEDULED') AND delivery_type='STANDARD')),
    ADD CONSTRAINT orders_schedule_valid CHECK(
        (order_type='SCHEDULED' AND scheduled_for IS NOT NULL AND preparation_release_at IS NOT NULL AND preparation_release_at<scheduled_for
            AND scheduled_for>'-Infinity'::timestamptz AND scheduled_for<'Infinity'::timestamptz
            AND preparation_release_at>'-Infinity'::timestamptz AND preparation_release_at<'Infinity'::timestamptz)
        OR (order_type<>'SCHEDULED' AND scheduled_for IS NULL AND preparation_release_at IS NULL)),
    ADD CONSTRAINT orders_assigned_trip_valid CHECK(assigned_trip_distance_km IS NULL OR (assigned_trip_distance_km>=0 AND assigned_trip_distance_km<'Infinity'::double precision));
CREATE INDEX orders_scheduled_release_idx ON orders(preparation_release_at,id) WHERE order_type='SCHEDULED' AND status='PENDING';
ALTER TABLE drivers ADD COLUMN remaining_range_km DOUBLE PRECISION;
ALTER TABLE drivers ADD CONSTRAINT drivers_range_valid CHECK(remaining_range_km IS NULL OR
    (vehicle_type='ELECTRIC_VEHICLE' AND remaining_range_km>=0 AND remaining_range_km<'Infinity'::double precision));
UPDATE drivers SET status='OFFLINE',version=version+1,updated_at=CURRENT_TIMESTAMP WHERE vehicle_type='ELECTRIC_VEHICLE' AND status='AVAILABLE';
CREATE TABLE fulfillment_settings(
    id SMALLINT PRIMARY KEY CHECK(id=1),
    preparation_lead_minutes INTEGER NOT NULL CHECK(preparation_lead_minutes BETWEEN 1 AND 1440),
    version BIGINT NOT NULL DEFAULT 0 CHECK(version>=0)
);
INSERT INTO fulfillment_settings VALUES(1,30,0);
CREATE TABLE driver_type_rules(
    vehicle_type VARCHAR(30) PRIMARY KEY CHECK(vehicle_type IN ('BICYCLE','MOTORCYCLE','CAR','ELECTRIC_VEHICLE')),
    max_delivery_km DOUBLE PRECISION CHECK(max_delivery_km IS NULL OR (max_delivery_km>0 AND max_delivery_km<'Infinity'::double precision)),
    max_trip_km DOUBLE PRECISION CHECK(max_trip_km IS NULL OR (max_trip_km>0 AND max_trip_km<'Infinity'::double precision)),
    max_item_units INTEGER NOT NULL CHECK(max_item_units>0),
    version BIGINT NOT NULL DEFAULT 0 CHECK(version>=0)
);
INSERT INTO driver_type_rules VALUES
    ('BICYCLE',4,6,8,0),('MOTORCYCLE',12,18,20,0),('CAR',NULL,NULL,50,0),('ELECTRIC_VEHICLE',NULL,NULL,35,0);
COMMIT;


BEGIN;
ALTER TABLE fulfillment_settings ADD COLUMN confirmation_lead_minutes INTEGER;
UPDATE fulfillment_settings SET confirmation_lead_minutes=GREATEST(120,preparation_lead_minutes+30);
ALTER TABLE fulfillment_settings ALTER COLUMN confirmation_lead_minutes SET NOT NULL;
ALTER TABLE fulfillment_settings ADD CONSTRAINT fulfillment_confirmation_lead_valid
    CHECK(confirmation_lead_minutes>preparation_lead_minutes AND confirmation_lead_minutes<=10080);
ALTER TABLE orders ADD COLUMN confirmation_open_at TIMESTAMPTZ;
UPDATE orders SET confirmation_open_at=preparation_release_at-INTERVAL '90 minutes' WHERE order_type='SCHEDULED';
ALTER TABLE orders ADD CONSTRAINT orders_confirmation_window_valid CHECK(
    (order_type='SCHEDULED' AND confirmation_open_at IS NOT NULL AND confirmation_open_at<preparation_release_at
        AND confirmation_open_at>'-Infinity'::timestamptz AND confirmation_open_at<'Infinity'::timestamptz)
    OR (order_type<>'SCHEDULED' AND confirmation_open_at IS NULL));
CREATE INDEX orders_confirmation_open_idx ON orders(confirmation_open_at,id) WHERE order_type='SCHEDULED' AND status='PENDING';
ALTER TABLE driver_type_rules ADD CONSTRAINT driver_required_distance_limit
    CHECK(vehicle_type NOT IN ('BICYCLE','MOTORCYCLE') OR max_delivery_km IS NOT NULL);
COMMIT;

BEGIN;
CREATE TABLE payments (
    id BIGSERIAL PRIMARY KEY,
    order_id BIGINT NOT NULL UNIQUE REFERENCES orders(id),
    method VARCHAR(20) NOT NULL CHECK(method='CASH'),
    status VARCHAR(20) NOT NULL CHECK(status IN ('UNPAID','PAID','CANCELLED')),
    amount_due NUMERIC(12,2) NOT NULL CHECK(amount_due>=0 AND amount_due<=9999999999.99),
    cash_received NUMERIC(12,2),
    change_given NUMERIC(12,2),
    collected_by_user_id BIGINT REFERENCES users(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    paid_at TIMESTAMPTZ,
    CONSTRAINT payments_collection_valid CHECK (
        (status='PAID' AND cash_received IS NOT NULL AND change_given IS NOT NULL AND collected_by_user_id IS NOT NULL AND paid_at IS NOT NULL
            AND cash_received>=amount_due AND cash_received<=9999999999.99 AND change_given>=0
            AND change_given=cash_received-amount_due AND paid_at>=created_at
            AND paid_at>'-Infinity'::timestamptz AND paid_at<'Infinity'::timestamptz)
        OR (status IN ('UNPAID','CANCELLED') AND cash_received IS NULL AND change_given IS NULL AND collected_by_user_id IS NULL AND paid_at IS NULL)
    )
);
INSERT INTO payments(order_id,method,status,amount_due)
    SELECT id,'CASH',CASE WHEN status='CANCELLED' THEN 'CANCELLED' ELSE 'UNPAID' END,total_amount
    FROM orders WHERE status<>'DELIVERED';
COMMIT;
