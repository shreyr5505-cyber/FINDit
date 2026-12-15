-- FINDit database initialization
-- MySQL 8+
-- Run before starting the Spring Boot services.
-- Hibernate/JPA creates and updates tables automatically.

CREATE DATABASE IF NOT EXISTS hostelfinder
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

CREATE DATABASE IF NOT EXISTS findit_booking
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;
