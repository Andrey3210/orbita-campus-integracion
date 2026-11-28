package pe.orbitacampus;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.NOT_FOUND;
@Service
public class EstudianteService {
  private final EstudianteRepository repo;
  private final org.springframework.jdbc.core.JdbcTemplate db;
  public EstudianteService(EstudianteRepository repo,org.springframework.jdbc.core.JdbcTemplate db) { this.repo=repo; this.db=db; }
  public List<EstudianteDto.Salida> listar() { return repo.listar().stream().map(EstudianteDto.Salida::de).toList(); }
  public EstudianteDto.Salida buscar(long id) { return EstudianteDto.Salida.de(repo.buscar(id).orElseThrow(()->new ResponseStatusException(NOT_FOUND,"Estudiante no encontrado"))); }
  @Transactional public EstudianteDto.Salida crear(EstudianteDto.Entrada e) { Validaciones.correo(e.correo()); return buscar(repo.crear(e)); }
  @Transactional public EstudianteDto.Salida editar(long id,EstudianteDto.Entrada e) { String correo=Validaciones.correo(e.correo()); if(repo.editar(id,e)==0) throw new ResponseStatusException(NOT_FOUND,"Estudiante no encontrado"); db.update("UPDATE usuarios SET correo=?,version=version+1 WHERE estudiante_id=? AND correo<>?",correo,id,correo); return buscar(id); }
  public void eliminar(long id) { if(repo.eliminar(id)==0) throw new ResponseStatusException(NOT_FOUND,"Estudiante no encontrado"); }
}
