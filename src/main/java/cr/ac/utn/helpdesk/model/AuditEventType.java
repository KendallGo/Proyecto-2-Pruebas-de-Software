package cr.ac.utn.helpdesk.model;

public enum AuditEventType {
    LOGIN_OK("Inicio de sesión exitoso"),
    LOGIN_FAIL("Fallo en inicio de sesión"),
    ACCESS_DENIED_403("Acceso denegado (403)"),
    ROLE_PERMISSION_CHANGE("Cambio en usuario, rol o permisos"),
    TICKET_STATUS_CHANGE("Movimiento de tiquete");

    private final String descripcion;

    AuditEventType(String descripcion) {
        this.descripcion = descripcion;
    }

    public String getDescripcion() {
        return descripcion;
    }
}