package pe.orbitacampus;
import java.util.*;
import java.nio.charset.StandardCharsets;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import com.yubico.webauthn.*;
import com.yubico.webauthn.data.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.*;
/** WebAuthn: verificación criptográfica de desafío, origen, RP, firma y verificación de usuario. */
@RestController @RequestMapping("/api/biometria")
public class Biometria implements CredentialRepository {
  private final JdbcTemplate db; private final Cuentas cuentas; private final Bloqueos bloqueos; private final PasswordEncoder encoder; private final RelyingParty rp;
  record Pendiente(Object opciones,long vence,String correo) {}
  public Biometria(JdbcTemplate db,Cuentas cuentas,Bloqueos bloqueos,PasswordEncoder encoder,@Value("${app.rp-id}") String rpId,@Value("${app.webauthn-origins}") String origenes) {
    this.db=db; this.cuentas=cuentas; this.bloqueos=bloqueos; this.encoder=encoder;
    rp=RelyingParty.builder().identity(RelyingPartyIdentity.builder().id(rpId).name("Órbita Campus").build()).credentialRepository(this).origins(new HashSet<>(Arrays.asList(origenes.split(",")))).preferredPubkeyParams(List.of(PublicKeyCredentialParameters.ES256,PublicKeyCredentialParameters.RS256)).build();
  }
  static ByteArray bytes(String s) { try { return ByteArray.fromBase64Url(s); } catch(Exception e) { throw new IllegalStateException("Credencial almacenada inválida",e); } }
  @Override public Set<PublicKeyCredentialDescriptor> getCredentialIdsForUsername(String username) {
    var result=new HashSet<PublicKeyCredentialDescriptor>();
    db.queryForList("SELECT c.id FROM credenciales c JOIN usuarios u ON u.id=c.usuario_id WHERE u.correo=?",username).forEach(r->result.add(PublicKeyCredentialDescriptor.builder().id(bytes((String)r.get("id"))).build())); return result;
  }
  @Override public Optional<ByteArray> getUserHandleForUsername(String username) {
    return db.queryForList("SELECT c.handle FROM credenciales c JOIN usuarios u ON u.id=c.usuario_id WHERE u.correo=? LIMIT 1",username).stream().map(r->bytes((String)r.get("handle"))).findFirst();
  }
  @Override public Optional<String> getUsernameForUserHandle(ByteArray handle) {
    return db.queryForList("SELECT u.correo FROM credenciales c JOIN usuarios u ON u.id=c.usuario_id WHERE c.handle=? LIMIT 1",handle.getBase64Url()).stream().map(r->(String)r.get("correo")).findFirst();
  }
  RegisteredCredential credencial(Map<String,Object> r) { return RegisteredCredential.builder().credentialId(bytes((String)r.get("id"))).userHandle(bytes((String)r.get("handle"))).publicKeyCose(bytes((String)r.get("clave_publica"))).signatureCount(((Number)r.get("contador")).longValue()).build(); }
  @Override public Optional<RegisteredCredential> lookup(ByteArray credentialId,ByteArray userHandle) { return db.queryForList("SELECT * FROM credenciales WHERE id=? AND handle=?",credentialId.getBase64Url(),userHandle.getBase64Url()).stream().map(this::credencial).findFirst(); }
  @Override public Set<RegisteredCredential> lookupAll(ByteArray credentialId) { var resultado=new HashSet<RegisteredCredential>(); db.queryForList("SELECT * FROM credenciales WHERE id=?",credentialId.getBase64Url()).forEach(r->resultado.add(credencial(r))); return resultado; }
  @PostMapping(value="/registro/opciones",produces="application/json") public String registrar(@Valid @RequestBody Cuentas.Datos datos,Authentication a,HttpServletRequest req) throws Exception {
    cuentas.limitar(req); String correo=Validaciones.correo(datos.correo()); Validaciones.clave(datos.clave(),false); bloqueos.comprobar(correo);
    String hash=db.queryForObject("SELECT clave FROM usuarios WHERE correo=?",String.class,a.getName());
    if(!correo.equals(a.getName()) || !encoder.matches(datos.clave(),hash)) bloqueos.fallar(a.getName());
    var handle=getUserHandleForUsername(a.getName()).orElseGet(()->{ byte[] b=new byte[32]; new java.security.SecureRandom().nextBytes(b); return new ByteArray(b); });
    var opciones=rp.startRegistration(StartRegistrationOptions.builder().user(UserIdentity.builder().name(a.getName()).displayName(a.getName()).id(handle).build())
      .authenticatorSelection(AuthenticatorSelectionCriteria.builder().authenticatorAttachment(AuthenticatorAttachment.PLATFORM).residentKey(ResidentKeyRequirement.PREFERRED).userVerification(UserVerificationRequirement.REQUIRED).build()).timeout(120000).build());
    req.getSession().setAttribute("webauthn",new Pendiente(opciones,System.currentTimeMillis()+120000,a.getName())); return opciones.toCredentialsCreateJson();
  }
  @PostMapping("/registro/verificar") public Map<String,String> guardar(@RequestBody String json,Authentication a,HttpServletRequest req) {
    var pendiente=consumir(req); if(!pendiente.correo().equals(a.getName()) || !(pendiente.opciones() instanceof PublicKeyCredentialCreationOptions opciones)) throw invalido();
    try {
      var result=rp.finishRegistration(FinishRegistrationOptions.builder().request(opciones).response(PublicKeyCredential.parseRegistrationResponseJson(json)).build());
      long id=db.queryForObject("SELECT id FROM usuarios WHERE correo=?",Long.class,a.getName());
      db.update("INSERT INTO credenciales(id,usuario_id,handle,clave_publica,contador) VALUES (?,?,?,?,?)",result.getKeyId().getId().getBase64Url(),id,opciones.getUser().getId().getBase64Url(),result.getPublicKeyCose().getBase64Url(),result.getSignatureCount());
      bloqueos.limpiar(a.getName()); return Map.of("mensaje","Acceso biométrico registrado en este dispositivo.");
    } catch(Exception e) { throw invalido(); }
  }
  @PostMapping(value="/login/opciones",produces="application/json") public String opciones(@Valid @RequestBody Cuentas.Correo c,HttpServletRequest req) throws Exception {
    cuentas.limitar(req); String correo=Validaciones.correo(c.correo()); bloqueos.comprobar(correo);
    var opciones=rp.startAssertion(StartAssertionOptions.builder().username(correo).userVerification(UserVerificationRequirement.REQUIRED).timeout(120000).build());
    req.getSession().setAttribute("webauthn",new Pendiente(opciones,System.currentTimeMillis()+120000,correo)); return opciones.toCredentialsGetJson();
  }
  @PostMapping("/login/verificar") @Transactional(noRollbackFor=ResponseStatusException.class) public Map<String,Object> entrar(@RequestBody String json,HttpServletRequest req,HttpServletResponse res) {
    cuentas.limitar(req); var pendiente=consumir(req); bloqueos.comprobar(pendiente.correo());
    if(!(pendiente.opciones() instanceof AssertionRequest opciones)) throw invalido();
    AssertionResult resultado;
    try {
      resultado=rp.finishAssertion(FinishAssertionOptions.builder().request(opciones).response(PublicKeyCredential.parseAssertionResponseJson(json)).build());
      if(!resultado.isSuccess() || !resultado.getUsername().equals(pendiente.correo())) { bloqueos.fallar(pendiente.correo()); throw invalido(); }
    } catch(ResponseStatusException e) { throw e; } catch(Exception e) { bloqueos.fallar(pendiente.correo()); throw invalido(); }
    // Bloqueo de fila para actualizar el contador de firma de forma atómica.
    var anterior=db.queryForMap("SELECT contador FROM credenciales WHERE id=? FOR UPDATE",resultado.getCredentialId().getBase64Url());
    long contador=((Number)anterior.get("contador")).longValue();
    if((contador>0 || resultado.getSignatureCount()>0) && resultado.getSignatureCount()<=contador) { bloqueos.fallar(pendiente.correo()); throw invalido(); }
    db.update("UPDATE credenciales SET contador=? WHERE id=?",resultado.getSignatureCount(),resultado.getCredentialId().getBase64Url());
    return cuentas.abrirSesion(resultado.getUsername(),req,res);
  }
  @GetMapping public List<Map<String,Object>> listar(Authentication a) { return db.queryForList("SELECT c.id,c.creada FROM credenciales c JOIN usuarios u ON u.id=c.usuario_id WHERE u.correo=?",a.getName()); }
  @DeleteMapping("/{id}") public Map<String,String> eliminar(@PathVariable String id,Authentication a) {
    db.update("DELETE FROM credenciales WHERE id=? AND usuario_id=(SELECT id FROM usuarios WHERE correo=?)",id,a.getName()); return Map.of("mensaje","Credencial eliminada.");
  }
  Pendiente consumir(HttpServletRequest req) {
    var session=req.getSession(false); if(session==null) throw invalido(); Object valor=session.getAttribute("webauthn"); session.removeAttribute("webauthn");
    if(!(valor instanceof Pendiente p) || p.vence()<System.currentTimeMillis()) throw invalido(); return p;
  }
  static ResponseStatusException invalido() { return new ResponseStatusException(BAD_REQUEST,"No se pudo verificar la credencial. Inicia otra vez el acceso biométrico."); }
}
