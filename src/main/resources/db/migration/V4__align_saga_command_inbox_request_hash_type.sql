-- Keep the physical PostgreSQL type aligned with the JPA String mapping.
-- CHAR(64) is reported by PostgreSQL as bpchar, while Hibernate expects VARCHAR(64).
ALTER TABLE saga_command_inbox
    ALTER COLUMN request_hash TYPE VARCHAR(64)
    USING rtrim(request_hash);
