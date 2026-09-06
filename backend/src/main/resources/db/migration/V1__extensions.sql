-- =============================================================================
-- SECTION 0 — Extensions
-- =============================================================================
-- pgcrypto  : gen_random_uuid() for public_id columns
-- citext    : case-insensitive email comparison without scattering LOWER() calls
-- =============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;
CREATE EXTENSION IF NOT EXISTS citext;
