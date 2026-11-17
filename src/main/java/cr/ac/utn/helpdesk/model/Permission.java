package cr.ac.utn.helpdesk.model;

public enum Permission {
    TICKET_CREATE("Crear tiquetes"),
    TICKET_EDIT("Editar tiquetes"),
    TICKET_DELETE("Borrar tiquetes"),
    VIEW_REPORTS("Ver reportes");

    private final String descripcion;

    Permission(String descripcion) {
        this.descripcion = descripcion;
    }

    public String getDescripcion() {
        return descripcion;
    }
}
