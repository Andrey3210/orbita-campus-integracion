package pe.orbitacampus;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.security.core.AuthenticationException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
@RestControllerAdvice
public class Errores {
  @ExceptionHandler(MethodArgumentNotValidException.class) ResponseEntity<?> validacion(MethodArgumentNotValidException e) { return ResponseEntity.badRequest().body(Map.of("mensaje","Revisa los campos del formulario.","campos",e.getBindingResult().getFieldErrors().stream().map(x->x.getField()+": "+x.getDefaultMessage()).toList())); }
  @ExceptionHandler(DataIntegrityViolationException.class) ResponseEntity<?> integridad() { return ResponseEntity.status(409).body(Map.of("mensaje","El código o correo ya existe, o hay registros relacionados que impiden la operación.")); }
  @ExceptionHandler(AuthenticationException.class) ResponseEntity<?> acceso() { return ResponseEntity.status(401).body(Map.of("mensaje","Correo o contraseña incorrectos.")); }
  @ExceptionHandler(ResponseStatusException.class) ResponseEntity<?> estado(ResponseStatusException e) { return ResponseEntity.status(e.getStatusCode()).body(Map.of("mensaje",e.getReason()==null?"Solicitud inválida":e.getReason())); }
}
