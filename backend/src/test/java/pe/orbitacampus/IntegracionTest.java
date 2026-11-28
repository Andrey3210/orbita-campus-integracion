package pe.orbitacampus;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Pattern;
import com.fasterxml.jackson.databind.*;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.mockito.Mockito.*;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
@SpringBootTest(properties={"spring.datasource.url=${TEST_DB_URL:jdbc:postgresql://127.0.0.1:55432/orbitatest}","spring.datasource.username=${TEST_DB_USER:orbita}","spring.datasource.password=${TEST_DB_PASSWORD:}"})
@AutoConfigureMockMvc @ActiveProfiles("demo")
class IntegracionTest {
  @Autowired MockMvc mvc; @Autowired ObjectMapper json; @Autowired JdbcTemplate db; @Autowired DatosDemo demo;
  @MockitoBean JavaMailSender mail;
  static AtomicInteger ips=new AtomicInteger(1);
  @BeforeEach void preparar() { db.update("TRUNCATE estudiantes,docentes,usuarios,cursos,matriculas,tokens_cuenta,credenciales,fallos_acceso RESTART IDENTITY CASCADE"); demo.run(); reset(mail); }
  class Navegador {
    MockHttpSession sesion; String csrf; final String ip="127.0.1."+ips.incrementAndGet();
    MvcResult ejecutar(MockHttpServletRequestBuilder b) throws Exception { if(sesion!=null&&!sesion.isInvalid()) b.session(sesion); var r=mvc.perform(b.with(req->{req.setRemoteAddr(ip);return req;})).andReturn(); if(r.getRequest().getSession(false)!=null) sesion=(MockHttpSession)r.getRequest().getSession(false); return r; }
    void token() throws Exception { var r=ejecutar(get("/api/auth/csrf")); assertEquals(200,r.getResponse().getStatus()); csrf=json.readTree(r.getResponse().getContentAsString()).get("token").asText(); }
    MvcResult enviar(String method,String ruta,Object datos) throws Exception { token(); var b=switch(method){case "PUT"->put(ruta);case "DELETE"->delete(ruta);default->post(ruta);}; b.header("X-CSRF-TOKEN",csrf); if(datos!=null)b.contentType("application/json").content(json.writeValueAsString(datos)); return ejecutar(b); }
    MvcResult login(String correo,String clave) throws Exception { return enviar("POST","/api/auth/login",Map.of("correo",correo,"clave",clave)); }
  }
  Navegador admin() throws Exception { var n=new Navegador(); assertEquals(200,n.login("admin@unmsm.edu.pe","OrbitaAdmin2026!").getResponse().getStatus());return n; }
  Map<String,Object> estudiante(String correo) { return Map.of("codigo","20269999","nombre","Andrés Prueba","correo",correo,"carrera","Sistemas"); }
  @Test void crudPersistidoEnPostgresql() throws Exception {
    var n=admin(); var r=n.enviar("POST","/api/estudiantes",estudiante("prueba@unmsm.edu.pe")); assertEquals(201,r.getResponse().getStatus());
    long id=json.readTree(r.getResponse().getContentAsString()).get("id").asLong(); assertEquals("Andrés Prueba",db.queryForObject("SELECT nombre FROM estudiantes WHERE id=?",String.class,id));
    assertEquals(200,n.ejecutar(get("/api/estudiantes/"+id)).getResponse().getStatus());
    var cambio=new HashMap<>(estudiante("prueba@unmsm.edu.pe")); cambio.put("nombre","Nombre Editado");
    assertEquals(200,n.enviar("PUT","/api/estudiantes/"+id,cambio).getResponse().getStatus()); assertEquals("Nombre Editado",db.queryForObject("SELECT nombre FROM estudiantes WHERE id=?",String.class,id));
    assertEquals(204,n.enviar("DELETE","/api/estudiantes/"+id,null).getResponse().getStatus()); assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM estudiantes WHERE id=?",Integer.class,id));
    assertEquals(404,n.ejecutar(get("/api/estudiantes/"+id)).getResponse().getStatus());
  }
  @Test void validacionesYDuplicados() throws Exception { var n=admin(); assertEquals(400,n.enviar("POST","/api/estudiantes",estudiante("externo@gmail.com")).getResponse().getStatus()); assertEquals(201,n.enviar("POST","/api/estudiantes",estudiante("prueba@unmsm.edu.pe")).getResponse().getStatus()); assertEquals(409,n.enviar("POST","/api/estudiantes",estudiante("prueba@unmsm.edu.pe")).getResponse().getStatus()); assertEquals(400,n.enviar("POST","/api/estudiantes",Map.of()).getResponse().getStatus()); }
  @Test void seisIntentosBloqueanInclusoConClaveCorrecta() throws Exception {
    var n=new Navegador(); for(int i=1;i<=6;i++) assertEquals(i<6?401:423,n.login("admin@unmsm.edu.pe","incorrecta").getResponse().getStatus());
    assertEquals(423,new Navegador().login("admin@unmsm.edu.pe","OrbitaAdmin2026!").getResponse().getStatus());
    assertEquals(6,db.queryForObject("SELECT intentos FROM fallos_acceso WHERE correo='admin@unmsm.edu.pe'",Integer.class));
    db.update("UPDATE fallos_acceso SET vence=CURRENT_TIMESTAMP-INTERVAL '1 second'"); assertEquals(200,n.login("admin@unmsm.edu.pe","OrbitaAdmin2026!").getResponse().getStatus());
  }
  @Test void unaSolaSesionYRotacionId() throws Exception { var anterior=admin(); String id=anterior.sesion.getId(); var actual=admin(); assertEquals(401,anterior.ejecutar(get("/api/auth/me")).getResponse().getStatus()); assertEquals(200,actual.ejecutar(get("/api/auth/me")).getResponse().getStatus()); assertNotEquals(id,actual.sesion.getId()); actual.enviar("POST","/api/auth/salir",null); assertTrue(actual.sesion.isInvalid()); }
  @Test void permisosYCalificaciones() throws Exception {
    assertEquals(401,new Navegador().ejecutar(get("/api/estudiantes")).getResponse().getStatus());
    var estudiante=new Navegador(); assertEquals(200,estudiante.login("estudiante@unmsm.edu.pe","OrbitaEstudiante2026!").getResponse().getStatus());
    assertEquals(403,estudiante.ejecutar(get("/api/estudiantes")).getResponse().getStatus()); assertEquals(403,estudiante.enviar("PUT","/api/academico/cursos/1/notas/1",Map.of("nota",18)).getResponse().getStatus());
    var docente=new Navegador(); docente.login("docente@unmsm.edu.pe","OrbitaDocente2026!"); assertEquals(200,docente.enviar("PUT","/api/academico/cursos/1/notas/1",Map.of("nota",18.5)).getResponse().getStatus());
    assertEquals(400,docente.enviar("PUT","/api/academico/cursos/1/notas/1",Map.of("nota",21)).getResponse().getStatus());
    assertEquals(403,docente.ejecutar(get("/api/academico/cursos/999/notas")).getResponse().getStatus());
    assertTrue(estudiante.ejecutar(get("/api/academico/cursos/1/notas")).getResponse().getContentAsString().contains("18.50"));
  }
  @Test void administracionDocentesCursosMatriculas() throws Exception {
    var n=admin(); var r=n.enviar("POST","/api/docentes",Map.of("nombre","Docente Dos","correo","docente.dos@unmsm.edu.pe","clave","DocenteClave2026!")); assertEquals(201,r.getResponse().getStatus());
    long docente=json.readTree(r.getResponse().getContentAsString()).get("id").asLong(); var c=n.enviar("POST","/api/cursos",Map.of("codigo","SW0002","nombre","Curso de prueba","docenteId",docente));assertEquals(201,c.getResponse().getStatus());
    long curso=json.readTree(c.getResponse().getContentAsString()).get("id").asLong(); assertEquals(201,n.enviar("POST","/api/cursos/"+curso+"/matriculas",Map.of("estudianteId",1)).getResponse().getStatus());
    var otro=new Navegador();otro.login("docente.dos@unmsm.edu.pe","DocenteClave2026!");assertEquals(403,otro.ejecutar(get("/api/academico/cursos/1/notas")).getResponse().getStatus());
    assertEquals(409,n.enviar("DELETE","/api/docentes/"+docente,null).getResponse().getStatus());assertEquals(204,n.enviar("DELETE","/api/cursos/"+curso,null).getResponse().getStatus());assertEquals(204,n.enviar("DELETE","/api/docentes/"+docente,null).getResponse().getStatus());
  }
  String ultimoToken(String tipo) { var captura=ArgumentCaptor.forClass(SimpleMailMessage.class);verify(mail,atLeastOnce()).send(captura.capture());var texto=captura.getValue().getText();var matcher=Pattern.compile(tipo+"=([A-Za-z0-9_-]{43})").matcher(texto);assertTrue(matcher.find());return matcher.group(1); }
  @Test void registroVerificacionRecuperacionYRevocacion() throws Exception {
    var n=new Navegador();var datos=new HashMap<>(estudiante("nuevo@unmsm.edu.pe"));datos.put("clave","EstudianteNuevo2026!");
    assertEquals(200,n.enviar("POST","/api/auth/registro",datos).getResponse().getStatus());String verificar=ultimoToken("verificar");
    assertEquals(403,n.login("nuevo@unmsm.edu.pe","EstudianteNuevo2026!").getResponse().getStatus());
    assertEquals(200,n.enviar("POST","/api/auth/verificar",Map.of("token",verificar,"clave","EstudianteNuevo2026!")).getResponse().getStatus());
    assertEquals(400,n.enviar("POST","/api/auth/verificar",Map.of("token",verificar,"clave","EstudianteNuevo2026!")).getResponse().getStatus());
    assertEquals(200,n.login("nuevo@unmsm.edu.pe","EstudianteNuevo2026!").getResponse().getStatus());
    var recuperar=new Navegador();assertEquals(200,recuperar.enviar("POST","/api/auth/recuperar",Map.of("correo","nuevo@unmsm.edu.pe")).getResponse().getStatus());String token=ultimoToken("restablecer");
    assertEquals(200,recuperar.enviar("POST","/api/auth/restablecer",Map.of("token",token,"clave","ClaveRestablecida2026!")).getResponse().getStatus());
    assertEquals(401,n.ejecutar(get("/api/auth/me")).getResponse().getStatus());assertEquals(200,recuperar.login("nuevo@unmsm.edu.pe","ClaveRestablecida2026!").getResponse().getStatus());
    assertTrue(db.queryForObject("SELECT clave FROM usuarios WHERE correo='nuevo@unmsm.edu.pe'",String.class).startsWith("$2"));
  }
  @Test void registroVinculaFichaExistenteSinDuplicarla() throws Exception {
    var a=admin();assertEquals(201,a.enviar("POST","/api/estudiantes",estudiante("ficha@unmsm.edu.pe")).getResponse().getStatus());
    var n=new Navegador();var datos=new HashMap<>(estudiante("ficha@unmsm.edu.pe"));datos.put("clave","EstudianteFicha2026!");datos.put("nombre","No cambia ficha");
    assertEquals(200,n.enviar("POST","/api/auth/registro",datos).getResponse().getStatus());
    assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM estudiantes WHERE correo='ficha@unmsm.edu.pe'",Integer.class));
    assertEquals("Andrés Prueba",db.queryForObject("SELECT nombre FROM estudiantes WHERE correo='ficha@unmsm.edu.pe'",String.class));
    String token=ultimoToken("verificar");assertEquals(200,n.enviar("POST","/api/auth/verificar",Map.of("token",token,"clave","EstudianteFicha2026!")).getResponse().getStatus());
    assertEquals(200,n.login("ficha@unmsm.edu.pe","EstudianteFicha2026!").getResponse().getStatus());
  }
  @Test void csrfYCors() throws Exception { var n=admin();assertEquals(403,n.ejecutar(post("/api/estudiantes").contentType("application/json").content(json.writeValueAsString(estudiante("csrf@unmsm.edu.pe")))).getResponse().getStatus());
    assertEquals(403,n.ejecutar(post("/api/estudiantes").header("X-CSRF-TOKEN",n.csrf).contentType("application/json").content(json.writeValueAsString(estudiante("csrf@unmsm.edu.pe")))).getResponse().getStatus());
    mvc.perform(options("/api/estudiantes").header("Origin","https://ajeno.example").header("Access-Control-Request-Method","GET")).andExpect(status().isForbidden());
    mvc.perform(options("/api/estudiantes").header("Origin","http://localhost:5173").header("Access-Control-Request-Method","GET")).andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Credentials","true")); }
  @Test void webauthnExigeUsuarioVerificadoYDesafioNoReutilizable() throws Exception {
    var anonimo=new Navegador();assertEquals(401,anonimo.enviar("POST","/api/biometria/registro/opciones",Map.of("correo","admin@unmsm.edu.pe","clave","OrbitaAdmin2026!")).getResponse().getStatus());
    var n=admin();var r=n.enviar("POST","/api/biometria/registro/opciones",Map.of("correo","admin@unmsm.edu.pe","clave","OrbitaAdmin2026!"));assertEquals(200,r.getResponse().getStatus());var opciones=json.readTree(r.getResponse().getContentAsString()).get("publicKey");assertEquals("required",opciones.get("authenticatorSelection").get("userVerification").asText());assertEquals("platform",opciones.get("authenticatorSelection").get("authenticatorAttachment").asText());
    assertEquals(400,n.enviar("POST","/api/biometria/registro/verificar",Map.of("id","falsa")).getResponse().getStatus());assertEquals(400,n.enviar("POST","/api/biometria/registro/verificar",Map.of("id","falsa")).getResponse().getStatus());assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM credenciales",Integer.class));
    var b=new Navegador();assertEquals(200,b.enviar("POST","/api/biometria/login/opciones",Map.of("correo","admin@unmsm.edu.pe")).getResponse().getStatus());assertEquals(401,b.enviar("POST","/api/biometria/login/verificar",Map.of("id","falsa")).getResponse().getStatus());assertEquals(401,b.ejecutar(get("/api/auth/me")).getResponse().getStatus());
  }
  byte[] sha(byte[] datos) throws Exception {return java.security.MessageDigest.getInstance("SHA-256").digest(datos);}
  String b64(byte[] datos) {return Base64.getUrlEncoder().withoutPadding().encodeToString(datos);}
  byte[] cliente(String tipo,String desafio) throws Exception {return json.writeValueAsBytes(Map.of("type",tipo,"challenge",desafio,"origin","http://localhost:5173","crossOrigin",false));}
  @Test void webauthnRegistroYAccesoConFirmaCriptograficaReal() throws Exception {
    var n=admin();var r=n.enviar("POST","/api/biometria/registro/opciones",Map.of("correo","admin@unmsm.edu.pe","clave","OrbitaAdmin2026!"));
    var opciones=json.readTree(r.getResponse().getContentAsString()).get("publicKey");String handle=opciones.get("user").get("id").asText();
    var gen=java.security.KeyPairGenerator.getInstance("EC");gen.initialize(new java.security.spec.ECGenParameterSpec("secp256r1"));var par=gen.generateKeyPair();
    var publica=(java.security.interfaces.ECPublicKey)par.getPublic();byte[] x=coord(publica.getW().getAffineX()),y=coord(publica.getW().getAffineY());
    var cbor=new ObjectMapper(new com.fasterxml.jackson.dataformat.cbor.CBORFactory());
    byte[] cose=cbor.writeValueAsBytes(Map.of(1,2,3,-7,-1,1,-2,x,-3,y));byte[] id=new byte[32];new java.security.SecureRandom().nextBytes(id);
    var buffer=java.nio.ByteBuffer.allocate(32+1+4+16+2+id.length+cose.length);buffer.put(sha("localhost".getBytes(java.nio.charset.StandardCharsets.UTF_8))).put((byte)0x45).putInt(0).put(new byte[16]).putShort((short)id.length).put(id).put(cose);
    byte[] client=cliente("webauthn.create",opciones.get("challenge").asText());byte[] attestation=cbor.writeValueAsBytes(Map.of("fmt","none","attStmt",Map.of(),"authData",buffer.array()));
    var respuesta=Map.of("id",b64(id),"rawId",b64(id),"type","public-key","clientExtensionResults",Map.of(),"response",Map.of("clientDataJSON",b64(client),"attestationObject",b64(attestation)));
    assertEquals(200,n.enviar("POST","/api/biometria/registro/verificar",respuesta).getResponse().getStatus());assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM credenciales",Integer.class));
    var nuevo=new Navegador();var inicio=nuevo.enviar("POST","/api/biometria/login/opciones",Map.of("correo","admin@unmsm.edu.pe"));var opt=json.readTree(inicio.getResponse().getContentAsString()).get("publicKey");
    byte[] clienteAcceso=cliente("webauthn.get",opt.get("challenge").asText());byte[] datos=java.nio.ByteBuffer.allocate(37).put(sha("localhost".getBytes(java.nio.charset.StandardCharsets.UTF_8))).put((byte)0x05).putInt(1).array();
    var firmador=java.security.Signature.getInstance("SHA256withECDSA");firmador.initSign(par.getPrivate());firmador.update(datos);firmador.update(sha(clienteAcceso));byte[] firma=firmador.sign();
    var acceso=Map.of("id",b64(id),"rawId",b64(id),"type","public-key","clientExtensionResults",Map.of(),"response",Map.of("clientDataJSON",b64(clienteAcceso),"authenticatorData",b64(datos),"signature",b64(firma),"userHandle",handle));
    var resultado=nuevo.enviar("POST","/api/biometria/login/verificar",acceso);assertEquals(200,resultado.getResponse().getStatus(),resultado.getResponse().getContentAsString());
    assertEquals(200,nuevo.ejecutar(get("/api/auth/me")).getResponse().getStatus());assertEquals(401,n.ejecutar(get("/api/auth/me")).getResponse().getStatus());
    assertEquals(1,db.queryForObject("SELECT contador FROM credenciales",Integer.class));
    assertEquals(400,nuevo.enviar("POST","/api/biometria/login/verificar",acceso).getResponse().getStatus());
  }
  byte[] coord(java.math.BigInteger numero) {byte[] raw=numero.toByteArray();byte[] fixed=new byte[32];int length=Math.min(raw.length,32);System.arraycopy(raw,raw.length-length,fixed,32-length,length);return fixed;}
}
