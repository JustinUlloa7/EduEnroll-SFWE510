-- Runs once when the course-db container initializes its data directory
-- (via docker-entrypoint-initdb.d). POSTGRES_DB creates "course_dev";
-- this script additionally creates "course_prod" so the same container
-- can serve both profiles in Phase 1.
CREATE DATABASE course_prod;
