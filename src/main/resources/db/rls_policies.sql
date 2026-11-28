-- ============================================================================
-- TXOPA — POLÍTICAS DE ROW LEVEL SECURITY (RLS) E LEAST PRIVILEGE NA BASE DE DADOS
-- Compatível com MySQL 8.0+ (Views com SQL SECURITY DEFINER + Triggers RLS)
-- ============================================================================

-- 1. Criar utilizador da aplicação com privilégios mínimos (em vez de usar 'root')
-- CREATE USER IF NOT EXISTS 'donations_app'@'%' IDENTIFIED BY 'STRONG_PASSWORD_HERE';
-- GRANT SELECT, INSERT, UPDATE, DELETE ON donations.* TO 'donations_app'@'%';
-- FLUSH PRIVILEGES;

-- 2. Views de Row-Level Security baseadas nas variáveis de sessão @app_user_id e @app_user_role
CREATE OR REPLACE VIEW v_rls_creators AS
SELECT c.*
FROM creators c
WHERE @app_user_role IN ('ROLE_SUPER_ADMIN', 'ROLE_ADMIN', 'ROLE_FINANCE', 'ROLE_COMPLIANCE', 'ROLE_SUPPORT')
   OR c.user_id = UNHEX(REPLACE(@app_user_id, '-', ''))
   OR c.status = 'VERIFIED';

CREATE OR REPLACE VIEW v_rls_campaigns AS
SELECT camp.*
FROM campaigns camp
JOIN creators c ON c.id = camp.creator_id
WHERE @app_user_role IN ('ROLE_SUPER_ADMIN', 'ROLE_ADMIN', 'ROLE_FINANCE', 'ROLE_COMPLIANCE', 'ROLE_SUPPORT')
   OR c.user_id = UNHEX(REPLACE(@app_user_id, '-', ''))
   OR camp.status = 'ACTIVE';

CREATE OR REPLACE VIEW v_rls_payouts AS
SELECT p.*
FROM payouts p
JOIN creators c ON c.id = p.creator_id
WHERE @app_user_role IN ('ROLE_SUPER_ADMIN', 'ROLE_ADMIN', 'ROLE_FINANCE')
   OR c.user_id = UNHEX(REPLACE(@app_user_id, '-', ''));

CREATE OR REPLACE VIEW v_rls_verification_requests AS
SELECT vr.*
FROM verification_requests vr
JOIN creators c ON c.id = vr.creator_id
WHERE @app_user_role IN ('ROLE_SUPER_ADMIN', 'ROLE_ADMIN', 'ROLE_COMPLIANCE')
   OR c.user_id = UNHEX(REPLACE(@app_user_id, '-', ''));
