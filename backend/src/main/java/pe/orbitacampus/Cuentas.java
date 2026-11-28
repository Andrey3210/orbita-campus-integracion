package pe.orbitacampus;
import java.security.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;
@RestController @RequestMapping("/api/auth")
public class Cuentas {
  private final JdbcTemplate db; private final PasswordEncoder encoder; private final HttpSessionSecurityContextRepository repo;
  private final JavaMailSender mail; private final String frontend,remitente;
  private final String hashInexistente;
  private final Bloqueos bloqueos;
  private record Intentos(long vence,int total) {}
  private final Map<String,Intentos> intentos=new ConcurrentHashMap<>();
  public Cuentas(JdbcTemplate db,PasswordEncoder encoder,HttpSessionSecurityContextRepository repo,JavaMailSender mail,Bloqueos bloqueos,@Value("${app.frontend}") String frontend,@Value("${app.mail-from}") String remitente) {
    this.db=db; this.encoder=encoder; this.repo=repo; this.mail=mail; this.bloqueos=bloqueos; this.frontend=frontend; this.remitente=remitente; hashInexistente=encoder.encode(UUID.randomUUID().toString());
  }
  public record Datos(@NotBlank @Size(max=150) String correo,@NotBlank @Size(max=72) String clave) {}
  public record Registro(@NotBlank @Size(min=2,max=100) String nombre,@NotBlank @Size(max=150) String correo,@NotBlank @Size(max=72) String clave,@NotBlank @Pattern(regexp="[A-Za-z0-9-]{4,12}") String codigo,@NotBlank @Size(max=100) String carrera) {}
  public record Correo(@NotBlank @Size(max=150) String correo) {}
  public record Enlace(@NotBlank @Pattern(regexp="[A-Za-z0-9_-]{43}") String token,@NotBlank @Size(max=72) String clave) {}
  public record Cambio(@NotBlank @Size(max=72) String anterior,@NotBlank @Size(max=72) String clave) {}
  @GetMapping("/csrf") public Map<String,String> csrf(CsrfToken token) { return Map.of("token",token.getToken(),"headerName",token.getHeaderName()); }
  void limitar(HttpServletRequest req) {
    long ahora=System.currentTimeMillis(); intentos.entrySet().removeIf(e->e.getValue().vence()<ahora);
    var ventana=intentos.compute(req.getRemoteAddr()+req.getRequestURI(),(k,v)->v==null?new Intentos(ahora+60000,1):new Intentos(v.vence(),v.total()+1));
    if(ventana.total()>20) throw new ResponseStatusException(TOO_MANY_REQUESTS,"Demasiados intentos. Espera un minuto.");
  }
  @PostMapping("/login") public Map<String,Object> login(@Valid @RequestBody Datos datos,HttpServletRequest req,HttpServletResponse res) {
    limitar(req); String correo=Validaciones.correo(datos.correo()); Validaciones.clave(datos.clave(),false);
    bloqueos.comprobar(correo);
    var filas=db.queryForList("SELECT * FROM usuarios WHERE correo=?",correo);
    var u=filas.isEmpty()?null:filas.get(0);
    boolean coincide=encoder.matches(datos.clave(),u==null?hashInexistente:(String)u.get("clave"));
    if(u==null || !coincide) bloqueos.fallar(correo);
    if(!Boolean.TRUE.equals(u.get("verificado"))) throw new ResponseStatusException(FORBIDDEN,"Verifica tu correo institucional antes de iniciar sesión.");
    return abrirSesion(correo,req,res);
  }
  Map<String,Object> abrirSesion(String correo,HttpServletRequest req,HttpServletResponse res) {
    bloqueos.comprobar(correo);
    var filas=db.queryForList("UPDATE usuarios SET version=version+1 WHERE correo=? AND verificado=true RETURNING rol,version",correo);
    if(filas.isEmpty()) throw new ResponseStatusException(UNAUTHORIZED,"Cuenta no disponible.");
    var u=filas.get(0); bloqueos.limpiar(correo);
    if(req.getSession(false)!=null) req.changeSessionId();
    var auth=new UsernamePasswordAuthenticationToken(correo,null,List.of(new SimpleGrantedAuthority("ROLE_"+u.get("rol"))));
    auth.setDetails(((Number)u.get("version")).intValue());
    new org.springframework.security.web.csrf.CsrfAuthenticationStrategy(new org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository()).onAuthentication(auth,req,res);
    var context=SecurityContextHolder.createEmptyContext(); context.setAuthentication(auth); SecurityContextHolder.setContext(context); repo.saveContext(context,req,res);
    return perfil(auth);
  }
  @GetMapping("/me") public Map<String,Object> perfil(Authentication auth) {
    return db.queryForMap("SELECT u.id,u.correo,u.rol,COALESCE(e.nombre,d.nombre,'Administración') AS nombre FROM usuarios u LEFT JOIN estudiantes e ON e.id=u.estudiante_id LEFT JOIN docentes d ON d.id=u.docente_id WHERE u.correo=?",auth.getName());
  }
  @GetMapping("/ping") public Map<String,Object> ping(HttpServletRequest req) { return Map.of("inactividadSegundos",req.getSession().getMaxInactiveInterval()); }
  @PostMapping("/registro") @Transactional public Map<String,String> registrar(@Valid @RequestBody Registro r,HttpServletRequest req) {
    limitar(req); String correo=Validaciones.correo(r.correo()); Validaciones.clave(r.clave(),true);
    if(db.queryForObject("SELECT COUNT(*) FROM usuarios WHERE correo=?",Long.class,correo)>0) return aviso();
    var fichas=db.queryForList("SELECT id,codigo FROM estudiantes WHERE correo=?",correo);
    long estudiante;
    if(fichas.isEmpty()) estudiante=db.queryForObject("INSERT INTO estudiantes(codigo,nombre,correo,carrera) VALUES (?,?,?,?) RETURNING id",Long.class,r.codigo().trim(),r.nombre().trim(),correo,r.carrera().trim());
    else {
      var ficha=fichas.get(0);
      if(!ficha.get("codigo").equals(r.codigo().trim())) throw new ResponseStatusException(CONFLICT,"El código y correo no coinciden con la ficha institucional.");
      estudiante=((Number)ficha.get("id")).longValue();
    }
    long id=db.queryForObject("INSERT INTO usuarios(correo,clave,rol,estudiante_id) VALUES (?,?,'ESTUDIANTE',?) RETURNING id",Long.class,correo,encoder.encode(r.clave()),estudiante);
    enviar(id,correo,"verificar"); return aviso();
  }
  @PostMapping({"/reenviar","/recuperar"}) @Transactional public Map<String,String> solicitar(@Valid @RequestBody Correo c,HttpServletRequest req) {
    limitar(req); String correo=Validaciones.correo(c.correo()); boolean recuperar=req.getRequestURI().endsWith("recuperar");
    var filas=db.queryForList("SELECT id,verificado FROM usuarios WHERE correo=?",correo);
    if(!filas.isEmpty() && Boolean.TRUE.equals(filas.get(0).get("verificado"))==recuperar) enviar(((Number)filas.get(0).get("id")).longValue(),correo,recuperar?"restablecer":"verificar");
    return aviso();
  }
  void enviar(long id,String correo,String tipo) {
    byte[] bytes=new byte[32]; new SecureRandom().nextBytes(bytes); String token=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    db.update("DELETE FROM tokens_cuenta WHERE usuario_id=? AND tipo=?",id,tipo);
    db.update("INSERT INTO tokens_cuenta(hash,usuario_id,tipo,vence) VALUES (?,?,?,?)",hash(token),id,tipo,java.sql.Timestamp.from(Instant.now().plusSeconds(1800)));
    var msg=new SimpleMailMessage(); msg.setFrom(remitente); msg.setTo(correo); msg.setSubject("Órbita Campus · "+tipo);
    msg.setText("Abre este enlace de un solo uso, válido durante 30 minutos:\n"+frontend+"/#acceso?"+tipo+"="+token+"\nSi no lo solicitaste, ignora este mensaje.");
    try { mail.send(msg); } catch(org.springframework.mail.MailException e) { throw new ResponseStatusException(SERVICE_UNAVAILABLE,"No se pudo enviar el correo. Revisa la configuración SMTP."); }
  }
  static String hash(String token) { try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8))); } catch(NoSuchAlgorithmException e) { throw new IllegalStateException(e); } }
  @PostMapping({"/verificar","/restablecer"}) @Transactional public Map<String,String> consumir(@Valid @RequestBody Enlace enlace,HttpServletRequest req) {
    limitar(req); boolean restablecer=req.getRequestURI().endsWith("restablecer"); Validaciones.clave(enlace.clave(),restablecer);
    var filas=db.queryForList("SELECT t.usuario_id,u.clave FROM tokens_cuenta t JOIN usuarios u ON u.id=t.usuario_id WHERE t.hash=? AND t.tipo=? AND t.vence>CURRENT_TIMESTAMP FOR UPDATE OF t",hash(enlace.token()),restablecer?"restablecer":"verificar");
    if(filas.isEmpty()) throw new ResponseStatusException(BAD_REQUEST,"El enlace es inválido o ha vencido. Solicita otro.");
    var u=filas.get(0); if(!restablecer && !encoder.matches(enlace.clave(),(String)u.get("clave"))) throw new ResponseStatusException(BAD_REQUEST,"La contraseña no coincide con la elegida al registrarte.");
    if(restablecer) db.update("UPDATE usuarios SET clave=?,version=version+1 WHERE id=?",encoder.encode(enlace.clave()),u.get("usuario_id"));
    else db.update("UPDATE usuarios SET verificado=true WHERE id=?",u.get("usuario_id"));
    db.update("DELETE FROM tokens_cuenta WHERE usuario_id=?",u.get("usuario_id"));
    return Map.of("mensaje",restablecer?"Contraseña actualizada. Inicia sesión de nuevo.":"Correo verificado. Ya puedes iniciar sesión.");
  }
  @PostMapping("/clave") @Transactional public Map<String,String> cambiar(@Valid @RequestBody Cambio c,Authentication a,HttpServletRequest req) {
    limitar(req); Validaciones.clave(c.anterior(),false); Validaciones.clave(c.clave(),true);
    String anterior=db.queryForObject("SELECT clave FROM usuarios WHERE correo=?",String.class,a.getName());
    if(!encoder.matches(c.anterior(),anterior)) throw new ResponseStatusException(BAD_REQUEST,"La contraseña actual es incorrecta.");
    db.update("UPDATE usuarios SET clave=?,version=version+1 WHERE correo=?",encoder.encode(c.clave()),a.getName()); req.getSession().invalidate(); SecurityContextHolder.clearContext();
    return Map.of("mensaje","Contraseña actualizada. Tus sesiones fueron invalidadas.");
  }
  static Map<String,String> aviso() { return Map.of("mensaje","Si corresponde, recibirás un enlace en tu correo institucional. Revisa también la carpeta de correo no deseado."); }
}
