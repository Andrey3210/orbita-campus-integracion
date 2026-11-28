package pe.orbitacampus;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import org.springframework.web.server.ResponseStatusException;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
public final class Validaciones {
  private Validaciones() {}
  public static String correo(String valor) {
    String c=valor==null?"":valor.trim().toLowerCase(Locale.ROOT);
    if(c.indexOf('@')>64 || !c.matches("[a-z0-9_+%\\-]+(?:\\.[a-z0-9_+%\\-]+)*@unmsm\\.edu\\.pe")) throw new ResponseStatusException(BAD_REQUEST,"Usa un correo institucional válido de la UNMSM.");
    return c;
  }
  public static void clave(String c,boolean nueva) {
    if(c==null || c.isBlank() || c.getBytes(StandardCharsets.UTF_8).length>72) throw new ResponseStatusException(BAD_REQUEST,"La contraseña es obligatoria y admite hasta 72 bytes.");
    if(nueva && (c.length()<12 || !c.matches("(?s).*\\p{L}.*") || !c.matches("(?s).*\\p{Nd}.*"))) throw new ResponseStatusException(BAD_REQUEST,"Usa al menos 12 caracteres, una letra y un número.");
  }
}
