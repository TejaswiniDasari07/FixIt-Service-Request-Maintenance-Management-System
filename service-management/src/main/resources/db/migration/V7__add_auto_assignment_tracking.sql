-- Strictly additive migration: persist automatic assignment metadata, timestamps,
-- manual-assignment flags, and emergency attention flags on service_requests.
-- Existing rows remain completely intact.

ALTER TABLE `service_requests`
  ADD COLUMN `assigned_at` datetime(6) DEFAULT NULL,
  ADD COLUMN `auto_assigned` bit(1) NOT NULL DEFAULT b'0',
  ADD COLUMN `assignment_reason` varchar(1000) DEFAULT NULL,
  ADD COLUMN `assignment_score` double DEFAULT NULL,
  ADD COLUMN `needs_manual_assignment` bit(1) NOT NULL DEFAULT b'0',
  ADD COLUMN `emergency_attention_required` bit(1) NOT NULL DEFAULT b'0';
