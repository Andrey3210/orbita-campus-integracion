package pe.orbitacampus;
/** Entidad persistida mediante Spring JDBC; no se expone directamente como contrato de entrada. */
public record Estudiante(Long id, String codigo, String nombre, String correo, String carrera) {}
