package pe.orbitacampus;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
/** Conserva la opción Brevo por HTTPS del proyecto base, además de SMTP local. */
@Component
public class CorreoCuentas {
  private final JavaMailSender smtp; private final RestClient brevo;
  public CorreoCuentas(JavaMailSender smtp,@Value("${app.brevo-api-key}") String clave) {
    this.smtp=smtp;
    var fabrica=new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build());fabrica.setReadTimeout(Duration.ofSeconds(6));
    brevo=clave.isBlank()?null:RestClient.builder().baseUrl("https://api.brevo.com").requestFactory(fabrica).defaultHeader("api-key",clave).build();
  }
  void send(SimpleMailMessage msg) {
    if(brevo==null) {smtp.send(msg);return;}
    try {
      brevo.post().uri("/v3/smtp/email").contentType(MediaType.APPLICATION_JSON).body(Map.of("sender",Map.of("email",Objects.requireNonNull(msg.getFrom()),"name","Órbita Campus"),"to",List.of(Map.of("email",Objects.requireNonNull(msg.getTo())[0])),"subject",Objects.requireNonNull(msg.getSubject()),"textContent",Objects.requireNonNull(msg.getText()))).retrieve().toBodilessEntity();
    } catch(org.springframework.web.client.RestClientException error) {throw new org.springframework.mail.MailSendException("No se pudo enviar el correo por HTTPS.");}
  }
}
