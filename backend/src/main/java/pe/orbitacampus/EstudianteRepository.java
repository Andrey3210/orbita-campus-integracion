package pe.orbitacampus;
import java.util.*;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;
@Repository
public class EstudianteRepository {
  private final JdbcTemplate db;
  private final RowMapper<Estudiante> mapper = (r,n) -> new Estudiante(r.getLong("id"),r.getString("codigo"),r.getString("nombre"),r.getString("correo"),r.getString("carrera"));
  public EstudianteRepository(JdbcTemplate db) { this.db=db; }
  public List<Estudiante> listar() { return db.query("SELECT * FROM estudiantes ORDER BY id DESC",mapper); }
  public Optional<Estudiante> buscar(long id) { return db.query("SELECT * FROM estudiantes WHERE id=?",mapper,id).stream().findFirst(); }
  public long crear(EstudianteDto.Entrada e) {
    return db.queryForObject("INSERT INTO estudiantes(codigo,nombre,correo,carrera) VALUES (?,?,?,?) RETURNING id",Long.class,e.codigo().trim(),e.nombre().trim(),e.correo().trim().toLowerCase(Locale.ROOT),e.carrera().trim());
  }
  public int editar(long id,EstudianteDto.Entrada e) { return db.update("UPDATE estudiantes SET codigo=?,nombre=?,correo=?,carrera=? WHERE id=?",e.codigo().trim(),e.nombre().trim(),e.correo().trim().toLowerCase(Locale.ROOT),e.carrera().trim(),id); }
  public int eliminar(long id) { return db.update("DELETE FROM estudiantes WHERE id=?",id); }
}
