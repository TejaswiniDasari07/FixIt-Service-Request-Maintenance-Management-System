-- Phase 6: AI classification, priority suggestion, structured context, and admin review audit fields.
-- Strictly additive migration: existing service_requests rows remain completely intact.

ALTER TABLE `service_requests`
  ADD COLUMN `location_type` varchar(100) DEFAULT NULL,
  ADD COLUMN `people_affected` int DEFAULT NULL,
  ADD COLUMN `safety_concern` bit(1) NOT NULL DEFAULT b'0',
  ADD COLUMN `essential_service_interrupted` bit(1) NOT NULL DEFAULT b'0',
  ADD COLUMN `recurring_issue` bit(1) NOT NULL DEFAULT b'0',
  ADD COLUMN `category` varchar(100) DEFAULT NULL,
  ADD COLUMN `predicted_category` varchar(100) DEFAULT NULL,
  ADD COLUMN `category_confidence` double DEFAULT NULL,
  ADD COLUMN `category_model_name` varchar(150) DEFAULT NULL,
  ADD COLUMN `category_source` varchar(64) DEFAULT NULL,
  ADD COLUMN `suggested_priority` varchar(32) DEFAULT NULL,
  ADD COLUMN `priority_confidence` double DEFAULT NULL,
  ADD COLUMN `priority_model_name` varchar(150) DEFAULT NULL,
  ADD COLUMN `priority_source` varchar(64) DEFAULT NULL,
  ADD COLUMN `ai_reason` varchar(2000) DEFAULT NULL,
  ADD COLUMN `ai_emergency_guidance` varchar(1000) DEFAULT NULL,
  ADD COLUMN `ai_safety_escalated` bit(1) NOT NULL DEFAULT b'0',
  ADD COLUMN `ai_requires_admin_review` bit(1) NOT NULL DEFAULT b'0',
  ADD COLUMN `ai_available` bit(1) NOT NULL DEFAULT b'0',
  ADD COLUMN `ai_error_message` varchar(500) DEFAULT NULL,
  ADD COLUMN `ai_overridden` bit(1) NOT NULL DEFAULT b'0',
  ADD COLUMN `ai_reviewed_by_user_id` bigint DEFAULT NULL,
  ADD COLUMN `ai_reviewed_at` datetime(6) DEFAULT NULL,
  ADD KEY `FK_service_requests_ai_reviewed_by` (`ai_reviewed_by_user_id`),
  ADD CONSTRAINT `FK_service_requests_ai_reviewed_by` FOREIGN KEY (`ai_reviewed_by_user_id`) REFERENCES `users` (`id`) ON DELETE SET NULL;
