package pe.orbitacampus;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
@Component @Profile("demo")
public class DatosDemo implements CommandLineRunner {
  private final JdbcTemplate db; private final PasswordEncoder encoder;
  public DatosDemo(JdbcTemplate db,PasswordEncoder encoder) { this.db=db; this.encoder=encoder; }
  @Transactional public void run(String... args) {
    if(db.queryForObject("SELECT COUNT(*) FROM usuarios",Long.class)>0) return;
    long estudiante=db.queryForObject("INSERT INTO estudiantes(codigo,nombre,correo,carrera) VALUES ('20260001','Lucía Mendoza','estudiante@unmsm.edu.pe','Ingeniería de Sistemas') RETURNING id",Long.class);
    long docente=db.queryForObject("INSERT INTO docentes(nombre,correo) VALUES ('Carlos Salazar','docente@unmsm.edu.pe') RETURNING id",Long.class);
    db.update("INSERT INTO usuarios(correo,clave,rol,verificado) VALUES (?,?,'ADMINISTRADOR',true)","admin@unmsm.edu.pe",encoder.encode("OrbitaAdmin2026!"));
    db.update("INSERT INTO usuarios(correo,clave,rol,docente_id,verificado) VALUES (?,?,'DOCENTE',?,true)","docente@unmsm.edu.pe",encoder.encode("OrbitaDocente2026!"),docente);
    db.update("INSERT INTO usuarios(correo,clave,rol,estudiante_id,verificado) VALUES (?,?,'ESTUDIANTE',?,true)","estudiante@unmsm.edu.pe",encoder.encode("OrbitaEstudiante2026!"),estudiante);
    long curso=db.queryForObject("INSERT INTO cursos(codigo,nombre,docente_id) VALUES ('SW0807','Taller de construcción de software web',?) RETURNING id",Long.class,docente);
    db.update("INSERT INTO matriculas(curso_id,estudiante_id,nota) VALUES (?,?,16)",curso,estudiante);
  }
}
