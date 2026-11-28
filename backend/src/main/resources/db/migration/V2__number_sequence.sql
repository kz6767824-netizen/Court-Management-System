-- Counter table for server-generated, per-year sequential numbers:
--   seq_prefix = 'CASE' -> CASE-2026-0001, 'HRG' -> HRG-2026-0001, 'CL' -> cause-list numbers.
-- Column names avoid SQL keywords (year, value, prefix) so they are safe on H2 and PostgreSQL.
-- The NumberGenerator service (added in a later step) increments last_number under a lock.
CREATE TABLE number_sequence (
  seq_prefix  VARCHAR(10) NOT NULL,
  seq_year    INT         NOT NULL,
  last_number INT         NOT NULL,
  PRIMARY KEY (seq_prefix, seq_year)
);
