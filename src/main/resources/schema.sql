DROP TABLE IF EXISTS booking;
DROP TABLE IF EXISTS travel_plan;
DROP TABLE IF EXISTS destination;

CREATE TABLE destination (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    city_code VARCHAR(32) NOT NULL,
    city_name VARCHAR(64) NOT NULL,
    country VARCHAR(64) NOT NULL,
    best_season VARCHAR(64),
    tags VARCHAR(255),
    base_daily_budget DECIMAL(10, 2) NOT NULL,
    popularity_score INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_destination_city_code (city_code),
    KEY idx_destination_popularity_score (popularity_score)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE travel_plan (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    destination_id BIGINT NOT NULL,
    title VARCHAR(128) NOT NULL,
    days INT NOT NULL,
    budget_level VARCHAR(32) NOT NULL,
    estimated_budget DECIMAL(10, 2) NOT NULL,
    itinerary_json TEXT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_plan_destination (destination_id),
    CONSTRAINT fk_plan_destination FOREIGN KEY (destination_id) REFERENCES destination(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE booking (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    plan_id BIGINT NOT NULL,
    contact_name VARCHAR(64) NOT NULL,
    contact_phone VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_booking_user_plan (user_id, plan_id),
    KEY idx_booking_plan (plan_id),
    KEY idx_booking_status (status),
    CONSTRAINT fk_booking_plan FOREIGN KEY (plan_id) REFERENCES travel_plan(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

