-- Strictly additive migration: expand technicians table with role title, skills description, and experience years.
-- Existing technician rows remain completely intact.

ALTER TABLE `technicians`
  ADD COLUMN `role_title` varchar(120) DEFAULT NULL,
  ADD COLUMN `skills` varchar(500) DEFAULT NULL,
  ADD COLUMN `experience_years` int NOT NULL DEFAULT 0;
