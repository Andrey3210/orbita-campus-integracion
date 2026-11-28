package pe.orbitacampus;
import java.math.BigDecimal;
import java.util.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;
@RestController @RequestMapping("/api")
public class Academico {
  private final JdbcTemplate db; private final PasswordEncoder encoder;
  public Academico(JdbcTemplate db,PasswordEncoder encoder) { this.db=db; this.encoder=encoder; }
  public record Docente(@NotBlank @Size(max=100) String nombre,@NotBlank @Size(max=150) String correo,@Size(max=72) String clave) {}
  public record Curso(@NotBlank @Pattern(regexp="[A-Za-z0-9-]{4,12}") String codigo,@NotBlank @Size(max=100) String nombre,@NotNull @Positive Long docenteId) {}
  public record Matricula(@NotNull @Positive Long estudianteId) {}
  public record Nota(@NotNull @DecimalMin("0.00") @DecimalMax("20.00") @Digits(integer=2,fraction=2) BigDecimal nota) {}
  @GetMapping("/docentes") public List<Map<String,Object>> docentes() { return db.queryForList("SELECT id,nombre,correo FROM docentes ORDER BY id DESC"); }
  @PostMapping("/docentes") @ResponseStatus(CREATED) @Transactional public Map<String,Object> crearDocente(@Valid @RequestBody Docente d) {
    String correo=Validaciones.correo(d.correo()); Validaciones.clave(d.clave(),true);
    long id=db.queryForObject("INSERT INTO docentes(nombre,correo) VALUES (?,?) RETURNING id",Long.class,d.nombre().trim(),correo);
    // El administrador aprovisiona cuentas verificadas para docentes de la institución.
    db.update("INSERT INTO usuarios(correo,clave,rol,docente_id,verificado) VALUES (?,?,'DOCENTE',?,true)",correo,encoder.encode(d.clave()),id);
    return db.queryForMap("SELECT id,nombre,correo FROM docentes WHERE id=?",id);
  }
  @PutMapping("/docentes/{id}") @Transactional public Map<String,Object> editarDocente(@PathVariable long id,@Valid @RequestBody Docente d) {
    String correo=Validaciones.correo(d.correo()); existe(db.update("UPDATE docentes SET nombre=?,correo=? WHERE id=?",d.nombre().trim(),correo,id));
    db.update("UPDATE usuarios SET correo=?,version=version+1 WHERE docente_id=?",correo,id);
    if(d.clave()!=null && !d.clave().isEmpty()) { Validaciones.clave(d.clave(),true); db.update("UPDATE usuarios SET clave=? WHERE docente_id=?",encoder.encode(d.clave()),id); }
    return db.queryForMap("SELECT id,nombre,correo FROM docentes WHERE id=?",id);
  }
  @DeleteMapping("/docentes/{id}") @ResponseStatus(NO_CONTENT) public void eliminarDocente(@PathVariable long id) { existe(db.update("DELETE FROM docentes WHERE id=?",id)); }
  @GetMapping("/cursos") public List<Map<String,Object>> cursos() { return db.queryForList("SELECT c.id,c.codigo,c.nombre,c.docente_id AS \"docenteId\",d.nombre AS docente FROM cursos c JOIN docentes d ON d.id=c.docente_id ORDER BY c.id DESC"); }
  @PostMapping("/cursos") @ResponseStatus(CREATED) public Map<String,Object> crearCurso(@Valid @RequestBody Curso c) {
    long id=db.queryForObject("INSERT INTO cursos(codigo,nombre,docente_id) VALUES (?,?,?) RETURNING id",Long.class,c.codigo().trim(),c.nombre().trim(),c.docenteId()); return Map.of("id",id);
  }
  @PutMapping("/cursos/{id}") public Map<String,Object> editarCurso(@PathVariable long id,@Valid @RequestBody Curso c) { existe(db.update("UPDATE cursos SET codigo=?,nombre=?,docente_id=? WHERE id=?",c.codigo().trim(),c.nombre().trim(),c.docenteId(),id)); return Map.of("id",id); }
  @DeleteMapping("/cursos/{id}") @ResponseStatus(NO_CONTENT) public void eliminarCurso(@PathVariable long id) { existe(db.update("DELETE FROM cursos WHERE id=?",id)); }
  @PostMapping("/cursos/{id}/matriculas") @ResponseStatus(CREATED) public Map<String,Object> matricular(@PathVariable long id,@Valid @RequestBody Matricula m) {
    return Map.of("id",db.queryForObject("INSERT INTO matriculas(curso_id,estudiante_id) VALUES (?,?) RETURNING id",Long.class,id,m.estudianteId()));
  }
  @DeleteMapping("/cursos/{curso}/matriculas/{id}") @ResponseStatus(NO_CONTENT) public void desmatricular(@PathVariable long curso,@PathVariable long id) { existe(db.update("DELETE FROM matriculas WHERE curso_id=? AND id=?",curso,id)); }
  @GetMapping("/academico/cursos") public List<Map<String,Object>> misCursos(Authentication a) {
    var u=usuario(a); String select="SELECT DISTINCT c.id,c.codigo,c.nombre,d.nombre AS docente FROM cursos c JOIN docentes d ON d.id=c.docente_id ";
    if(u.get("rol").equals("ADMINISTRADOR")) return db.queryForList(select+"ORDER BY c.id");
    if(u.get("rol").equals("DOCENTE")) return db.queryForList(select+"WHERE c.docente_id=? ORDER BY c.id",u.get("docente_id"));
    return db.queryForList(select+"JOIN matriculas m ON m.curso_id=c.id WHERE m.estudiante_id=? ORDER BY c.id",u.get("estudiante_id"));
  }
  @GetMapping("/academico/cursos/{id}/notas") public List<Map<String,Object>> notas(@PathVariable long id,Authentication a) {
    var u=usuario(a); autorizarCurso(id,u);
    String sql="SELECT m.id,e.codigo,e.nombre,m.nota FROM matriculas m JOIN estudiantes e ON e.id=m.estudiante_id WHERE m.curso_id=?";
    if(u.get("rol").equals("ESTUDIANTE")) return db.queryForList(sql+" AND m.estudiante_id=? ORDER BY e.nombre",id,u.get("estudiante_id"));
    return db.queryForList(sql+" ORDER BY e.nombre",id);
  }
  @PutMapping("/academico/cursos/{curso}/notas/{id}") public Map<String,String> calificar(@PathVariable long curso,@PathVariable long id,@Valid @RequestBody Nota n,Authentication a) {
    var u=usuario(a); if(!u.get("rol").equals("DOCENTE")) throw new ResponseStatusException(FORBIDDEN,"Solo el docente del curso puede registrar calificaciones.");
    autorizarCurso(curso,u); existe(db.update("UPDATE matriculas SET nota=? WHERE id=? AND curso_id=?",n.nota(),id,curso)); return Map.of("mensaje","Calificación guardada.");
  }
  Map<String,Object> usuario(Authentication a) { return db.queryForMap("SELECT * FROM usuarios WHERE correo=?",a.getName()); }
  void autorizarCurso(long id,Map<String,Object> u) {
    boolean permitido=u.get("rol").equals("ADMINISTRADOR") || (u.get("rol").equals("DOCENTE")
      ? db.queryForObject("SELECT COUNT(*) FROM cursos WHERE id=? AND docente_id=?",Long.class,id,u.get("docente_id"))>0
      : db.queryForObject("SELECT COUNT(*) FROM matriculas WHERE curso_id=? AND estudiante_id=?",Long.class,id,u.get("estudiante_id"))>0);
    if(!permitido) throw new ResponseStatusException(FORBIDDEN,"No tienes acceso a este curso.");
  }
  static void existe(int cantidad) { if(cantidad==0) throw new ResponseStatusException(NOT_FOUND,"Registro no encontrado."); }
}
