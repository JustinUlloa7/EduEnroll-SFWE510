-- Runs once when the enrollment-db container initializes its data directory
-- (via docker-entrypoint-initdb.d). POSTGRES_DB creates "enrollment_dev";
-- this script additionally creates "enrollment_prod" so the same container
-- can serve both profiles in Phase 1.
CREATE DATABASE enrollment_prod;
