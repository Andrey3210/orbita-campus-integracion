package pe.orbitacampus;
import jakarta.validation.constraints.*;
public final class EstudianteDto {
  private EstudianteDto() {}
  public record Entrada(
    @NotBlank @Pattern(regexp="[A-Za-z0-9-]{4,12}") String codigo,
    @NotBlank @Size(max=100) String nombre,
    @NotBlank @Email @Size(max=150) String correo,
    @NotBlank @Size(max=100) String carrera) {}
  public record Salida(Long id, String codigo, String nombre, String correo, String carrera) {
    static Salida de(Estudiante e) { return new Salida(e.id(),e.codigo(),e.nombre(),e.correo(),e.carrera()); }
  }
}
