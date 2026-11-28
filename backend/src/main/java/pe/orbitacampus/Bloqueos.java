package pe.orbitacampus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;
@Service
public class Bloqueos {
  private final JdbcTemplate db;
  public Bloqueos(JdbcTemplate db) { this.db=db; }
  public void comprobar(String correo) {
    if(db.queryForObject("SELECT COUNT(*) FROM fallos_acceso WHERE correo=? AND intentos>=6 AND vence>CURRENT_TIMESTAMP",Long.class,correo)>0) throw new ResponseStatusException(LOCKED,"Cuenta bloqueada tras 6 intentos incorrectos. Espera 10 minutos.");
  }
  public void fallar(String correo) {
    int total=db.queryForObject("INSERT INTO fallos_acceso(correo,intentos,vence) VALUES (?,1,CURRENT_TIMESTAMP+INTERVAL '10 minutes') ON CONFLICT(correo) DO UPDATE SET intentos=CASE WHEN fallos_acceso.vence<=CURRENT_TIMESTAMP THEN 1 ELSE LEAST(fallos_acceso.intentos+1,6) END, vence=CASE WHEN fallos_acceso.vence<=CURRENT_TIMESTAMP OR fallos_acceso.intentos=5 THEN CURRENT_TIMESTAMP+INTERVAL '10 minutes' ELSE fallos_acceso.vence END RETURNING intentos",Integer.class,correo);
    if(total>=6) throw new ResponseStatusException(LOCKED,"Cuenta bloqueada tras 6 intentos incorrectos. Espera 10 minutos.");
    throw new ResponseStatusException(UNAUTHORIZED,"Datos de acceso incorrectos. Intentos restantes: "+(6-total)+".");
  }
  public void limpiar(String correo) { db.update("DELETE FROM fallos_acceso WHERE correo=?",correo); }
}
