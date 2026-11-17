-- Script de referencia para PostgreSQL: Mesa de Ayuda (Help Desk)
-- Nota: Hibernate crea las tablas automáticamente con ddl-auto=update y DataInitializer
-- carga los datos iniciales si la base está vacía. Este script permite inicializar
-- manualmente la base de datos con usuarios y tiquetes de ejemplo.

CREATE TABLE IF NOT EXISTS roles (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(50) NOT NULL UNIQUE,
    descripcion VARCHAR(100) NOT NULL
);

CREATE TABLE IF NOT EXISTS role_permissions (
    role_id BIGINT NOT NULL REFERENCES roles(id) ON DELETE CASCADE,
    permission VARCHAR(40) NOT NULL,
    PRIMARY KEY (role_id, permission)
);

CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    username VARCHAR(50) NOT NULL UNIQUE,
    password VARCHAR(120) NOT NULL,
    identificacion VARCHAR(30) NOT NULL UNIQUE,
    email VARCHAR(120) NOT NULL UNIQUE,
    nombre_completo VARCHAR(120) NOT NULL,
    role_id BIGINT NOT NULL REFERENCES roles(id),
    last_login TIMESTAMP,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE IF NOT EXISTS tickets (
    id BIGSERIAL PRIMARY KEY,
    codigo VARCHAR(20) NOT NULL UNIQUE,
    solicitante VARCHAR(120) NOT NULL,
    asunto VARCHAR(180) NOT NULL,
    descripcion TEXT NOT NULL,
    prioridad VARCHAR(20) NOT NULL,
    estado VARCHAR(20) NOT NULL,
    agente_id BIGINT REFERENCES users(id),
    creado_por_id BIGINT REFERENCES users(id),
    ultimo_cambio_por VARCHAR(50),
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    fecha_actualizacion TIMESTAMP,
    fecha_cierre TIMESTAMP
);

CREATE TABLE IF NOT EXISTS ticket_comments (
    id BIGSERIAL PRIMARY KEY,
    ticket_id BIGINT NOT NULL REFERENCES tickets(id) ON DELETE CASCADE,
    autor_id BIGINT NOT NULL REFERENCES users(id),
    contenido TEXT NOT NULL,
    es_solucion BOOLEAN NOT NULL DEFAULT FALSE,
    fecha_creacion TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS audit_logs (
    id BIGSERIAL PRIMARY KEY,
    evento VARCHAR(50) NOT NULL,
    username VARCHAR(50),
    ip_address VARCHAR(45),
    detalle TEXT,
    timestamp TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Roles base
INSERT INTO roles (name, descripcion) VALUES
    ('ROLE_SUPERADMIN', 'Super Administrador'),
    ('ROLE_AUDITOR', 'Auditor'),
    ('ROLE_AGENTE_SOPORTE', 'Agente de Soporte')
ON CONFLICT (name) DO NOTHING;

-- Permisos asignados a roles
INSERT INTO role_permissions (role_id, permission)
SELECT id, perm FROM roles, (VALUES ('TICKET_CREATE'), ('TICKET_EDIT'), ('TICKET_DELETE'), ('VIEW_REPORTS')) AS p(perm)
WHERE name IN ('ROLE_SUPERADMIN', 'ROLE_AGENTE_SOPORTE')
ON CONFLICT DO NOTHING;

-- Usuarios de prueba (BCrypt costo 12)
INSERT INTO users (username, password, identificacion, email, nombre_completo, role_id, active)
SELECT 'superadmin', '$2a$12$SfarBzplzAXPnV87yqvcs.6HrcZpeZnH8zWHH3CfHLFHAfYLQS2vu', '1-0001-0001', 'admin@helpdesk.utn.ac.cr', 'Administrador General', r.id, TRUE
FROM roles r WHERE r.name = 'ROLE_SUPERADMIN'
ON CONFLICT (username) DO NOTHING;

INSERT INTO users (username, password, identificacion, email, nombre_completo, role_id, active)
SELECT 'auditor', '$2a$12$CXJeBxqx1lsnTvvxHjHPYeIj0mpi2bWxfB8mRuJxnconUtPHyy0hm', '1-0002-0002', 'auditor@helpdesk.utn.ac.cr', 'Auditor de Seguridad', r.id, TRUE
FROM roles r WHERE r.name = 'ROLE_AUDITOR'
ON CONFLICT (username) DO NOTHING;

INSERT INTO users (username, password, identificacion, email, nombre_completo, role_id, active)
SELECT 'agente1', '$2a$12$aSDOwxQO2vLr7HUn.dJkSOyWq29xq0YBGq2FgHpjU09Q0asdaz6Q2', '1-0003-0003', 'soporte@helpdesk.utn.ac.cr', 'Carlos Soporte Técnico', r.id, TRUE
FROM roles r WHERE r.name = 'ROLE_AGENTE_SOPORTE'
ON CONFLICT (username) DO NOTHING;

-- Tiquetes de ejemplo
INSERT INTO tickets (codigo, solicitante, asunto, descripcion, prioridad, estado, agente_id, creado_por_id, ultimo_cambio_por)
SELECT 'TCK-CRIT01', 'María López (Finanzas)', 'Falla crítica en servidor de base de datos contable',
       'El servicio PostgreSQL no responde a peticiones. Se sospecha saturación de conexiones.',
       'CRITICA', 'ABIERTO', NULL,
       (SELECT id FROM users WHERE username = 'superadmin'), 'superadmin'
ON CONFLICT (codigo) DO NOTHING;

INSERT INTO tickets (codigo, solicitante, asunto, descripcion, prioridad, estado, agente_id, creado_por_id, ultimo_cambio_por)
SELECT 'TCK-ALT002', 'Pedro Gómez (Recursos Humanos)', 'Error en sincronización de nómina y accesos biométricos',
       'El sistema biométrico no valida ingresos de personal nuevo.',
       'ALTA', 'EN_PROCESO',
       (SELECT id FROM users WHERE username = 'agente1'),
       (SELECT id FROM users WHERE username = 'agente1'), 'agente1'
ON CONFLICT (codigo) DO NOTHING;
