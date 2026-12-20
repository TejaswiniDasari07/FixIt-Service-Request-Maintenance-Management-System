-- Phase 3: Authentication, Role-Based Access Control, and Maintenance Notes.
-- Strictly additive migration: existing technicians and service_requests rows remain untouched.

CREATE TABLE IF NOT EXISTS `users` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `full_name` varchar(255) NOT NULL,
  `email` varchar(255) NOT NULL,
  `password` varchar(255) NOT NULL,
  `phone` varchar(30) DEFAULT NULL,
  `role` varchar(32) NOT NULL,
  `enabled` bit(1) NOT NULL DEFAULT b'1',
  `created_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  UNIQUE KEY `UK_users_email` (`email`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

ALTER TABLE `technicians`
  ADD COLUMN `user_id` bigint DEFAULT NULL,
  ADD UNIQUE KEY `UK_technicians_user_id` (`user_id`),
  ADD CONSTRAINT `FK_technicians_user` FOREIGN KEY (`user_id`) REFERENCES `users` (`id`) ON DELETE SET NULL;

ALTER TABLE `service_requests`
  ADD COLUMN `created_by_user_id` bigint DEFAULT NULL,
  ADD COLUMN `maintenance_notes` varchar(2000) DEFAULT NULL,
  ADD COLUMN `updated_at` datetime(6) DEFAULT NULL,
  ADD KEY `FK_service_requests_created_by` (`created_by_user_id`),
  ADD CONSTRAINT `FK_service_requests_created_by` FOREIGN KEY (`created_by_user_id`) REFERENCES `users` (`id`) ON DELETE SET NULL;
