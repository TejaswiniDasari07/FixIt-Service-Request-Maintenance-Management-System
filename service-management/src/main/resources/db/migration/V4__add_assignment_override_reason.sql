-- Phase 7: Store optional admin override reason when assigning an unavailable technician.
-- Strictly additive migration: existing rows remain untouched.

ALTER TABLE `service_requests`
  ADD COLUMN `assignment_override_reason` varchar(500) DEFAULT NULL;
