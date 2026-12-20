-- Phase 8: Resolution timestamps for real MTTR calculation and AI classification logs.
-- Strictly additive migration: existing rows remain untouched (legacy resolved_at stays NULL).

ALTER TABLE `service_requests`
  ADD COLUMN `resolved_at` datetime(6) DEFAULT NULL;

CREATE TABLE IF NOT EXISTS `ai_classification_logs` (
  `id` bigint NOT NULL AUTO_INCREMENT,
  `request_id` bigint DEFAULT NULL,
  `predicted_category` varchar(100) DEFAULT NULL,
  `category_confidence` double DEFAULT NULL,
  `category_fallback_used` bit(1) NOT NULL DEFAULT b'0',
  `suggested_priority` varchar(32) DEFAULT NULL,
  `priority_confidence` double DEFAULT NULL,
  `safety_escalated` bit(1) NOT NULL DEFAULT b'0',
  `ai_available` bit(1) NOT NULL DEFAULT b'0',
  `requires_admin_review` bit(1) NOT NULL DEFAULT b'0',
  `created_at` datetime(6) NOT NULL,
  PRIMARY KEY (`id`),
  KEY `FK_ai_logs_request` (`request_id`),
  CONSTRAINT `FK_ai_logs_request` FOREIGN KEY (`request_id`) REFERENCES `service_requests` (`id`) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
