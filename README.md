# Mesa de Ayuda TI (Help Desk)

Aplicación web para la gestión de tiquetes de soporte técnico desarrollada para el Proyecto 2 de ISW-622 (Pruebas de Software - UTN).

## Tecnologías

- Java 17 y Spring Boot 3.5.16
- Spring Security 6 (BCrypt con costo 12, RBAC con permisos por rol, protección CSRF, timeout de sesión de 60 segundos y encabezados de seguridad HTTP)
- Spring Data JPA / Hibernate con consultas parametrizadas
- PostgreSQL 15 (y H2 en memoria para ejecución de pruebas automatizadas)
- Thymeleaf (escape automático contra XSS) y Bootstrap 5
- Docker y Docker Compose
- JUnit 5, MockMvc y Spring Security Test

## Variables de entorno

| Variable | Descripción | Valor por defecto |
| :--- | :--- | :--- |
| `SPRING_DATASOURCE_URL` | URL JDBC de PostgreSQL | `jdbc:postgresql://localhost:5432/helpdesk_db` |
| `SPRING_DATASOURCE_USERNAME` | Usuario de base de datos | `postgres` |
| `SPRING_DATASOURCE_PASSWORD` | Contraseña de base de datos | `postgres` |
| `COOKIE_SECURE` | Bandera `Secure` en cookie de sesión (usar `true` con HTTPS) | `false` |
| `FORWARD_HEADERS_STRATEGY` | Estrategia para encabezados de proxy (usar `native` detrás de proxy HTTPS) | `none` |

## Credenciales de prueba

Al iniciar por primera vez con la base vacía, la aplicación crea los roles y usuarios de prueba (también disponibles en `database/schema_and_seed.sql`):

| Usuario | Contraseña | Rol | Acceso |
| :--- | :--- | :--- | :--- |
| `superadmin` | `Admin123!` | Super Administrador | Administración de usuarios, roles, permisos, auditoría, reportes y tiquetes |
| `agente1` | `Agente123!` | Agente de Soporte | CRUD de tiquetes, asignación, comentarios, reporte de críticos y directorio de usuarios |
| `auditor` | `Auditor123!` | Auditor | Solo lectura de tiquetes y directorio de usuarios |

## Ejecución

### Con Docker Compose

```bash
docker compose up --build
```

Disponible en `http://localhost:8080`.

### Ejecución local

1. Iniciar PostgreSQL (por ejemplo, `docker compose up -d db` o una instancia local con la base `helpdesk_db`).
2. Ejecutar la aplicación:

```bash
mvn spring-boot:run
```

## Pruebas automatizadas

Para ejecutar la suite completa de pruebas de seguridad y reglas de negocio:

```bash
mvn test
```

Para generar el reporte HTML de Surefire en `target/site/surefire-report.html`:

```bash
mvn test surefire-report:report
```
