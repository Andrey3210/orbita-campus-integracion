package pe.orbitacampus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
@Component @Profile("!demo")
public class AdministradorInicial implements CommandLineRunner {
  private final JdbcTemplate db; private final PasswordEncoder encoder; private final String correo,clave;
  public AdministradorInicial(JdbcTemplate db,PasswordEncoder encoder,@Value("${BOOTSTRAP_ADMIN_EMAIL:}") String correo,@Value("${BOOTSTRAP_ADMIN_PASSWORD:}") String clave) { this.db=db;this.encoder=encoder;this.correo=correo;this.clave=clave; }
  public void run(String... args) {
    if(correo.isBlank()&&clave.isBlank()) return;
    String institucional=Validaciones.correo(correo);Validaciones.clave(clave,true);
    if(db.queryForObject("SELECT COUNT(*) FROM usuarios WHERE rol='ADMINISTRADOR'",Long.class)==0) db.update("INSERT INTO usuarios(correo,clave,rol,verificado) VALUES (?,?,'ADMINISTRADOR',true)",institucional,encoder.encode(clave));
  }
}
