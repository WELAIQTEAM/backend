CREATE TABLE users (
    id VARCHAR(255) PRIMARY KEY,
    gender VARCHAR(6) NOT NULL CHECK (gender IN ('male', 'female')),
    weight_kg INTEGER NOT NULL CHECK (weight_kg BETWEEN 20 AND 400),
    max_push_ups INTEGER CHECK (max_push_ups BETWEEN 0 AND 1000),
    bench_press_kg INTEGER CHECK (bench_press_kg BETWEEN 0 AND 1000),
    squat_kg INTEGER CHECK (squat_kg BETWEEN 0 AND 1000)
);
