-- Baseline schema matching the existing MySQL service_management database.
-- Existing databases are baselined at version 1 via spring.flyway.baseline-on-migrate=true
-- and spring.flyway.baseline-version=1 so no existing tables or rows are modified.
-- Fresh databases execute this migration to reproduce the exact starting schema.

CREATE TABLE IF NOT EXISTS `technicians` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `availability` varchar(255) DEFAULT NULL,
  `created_at` datetime(6) DEFAULT NULL,
  `email` varchar(255) DEFAULT NULL,
  `name` varchar(255) DEFAULT NULL,
  `phone` varchar(255) DEFAULT NULL,
  `specialization` varchar(255) DEFAULT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK9miamdt1dkijdehwsr5kc4mgp` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE IF NOT EXISTS `service_requests` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `created_at` datetime(6) DEFAULT NULL,
  `description` varchar(1000) NOT NULL,
  `location` varchar(255) DEFAULT NULL,
  `priority` varchar(255) DEFAULT NULL,
  `status` varchar(255) DEFAULT NULL,
  `title` varchar(255) NOT NULL,
  `technician_id` bigint DEFAULT NULL,
  PRIMARY KEY (`id`),
  KEY `FKfvk2566g4ba3533q8h6ktxifb` (`technician_id`),
  CONSTRAINT `FKfvk2566g4ba3533q8h6ktxifb` FOREIGN KEY (`technician_id`) REFERENCES `technicians` (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
