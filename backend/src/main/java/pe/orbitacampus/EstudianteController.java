package pe.orbitacampus;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
@RestController @RequestMapping("/api/estudiantes")
public class EstudianteController {
  private final EstudianteService service;
  public EstudianteController(EstudianteService service) { this.service=service; }
  @GetMapping public List<EstudianteDto.Salida> listar() { return service.listar(); }
  @GetMapping("/{id}") public EstudianteDto.Salida buscar(@PathVariable long id) { return service.buscar(id); }
  @PostMapping public ResponseEntity<EstudianteDto.Salida> crear(@Valid @RequestBody EstudianteDto.Entrada e) { var salida=service.crear(e); return ResponseEntity.created(URI.create("/api/estudiantes/"+salida.id())).body(salida); }
  @PutMapping("/{id}") public EstudianteDto.Salida editar(@PathVariable long id,@Valid @RequestBody EstudianteDto.Entrada e) { return service.editar(id,e); }
  @DeleteMapping("/{id}") public ResponseEntity<Void> eliminar(@PathVariable long id) { service.eliminar(id); return ResponseEntity.noContent().build(); }
}
