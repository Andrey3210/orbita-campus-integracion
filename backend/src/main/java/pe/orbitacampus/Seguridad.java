package pe.orbitacampus;
import java.io.IOException;
import java.util.*;
import jakarta.servlet.*;
import jakarta.servlet.http.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.*;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.*;
import org.springframework.security.web.access.intercept.AuthorizationFilter;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.web.cors.*;
import org.springframework.web.filter.OncePerRequestFilter;
@Configuration
public class Seguridad {
  @Bean PasswordEncoder encoder() { return new BCryptPasswordEncoder(12); }
  @Bean HttpSessionSecurityContextRepository contextos() { return new HttpSessionSecurityContextRepository(); }
  @Bean SecurityFilterChain filtros(HttpSecurity http,JdbcTemplate db,HttpSessionSecurityContextRepository repo,@Value("${app.origins}") String origins) throws Exception {
    var cors=new CorsConfiguration(); cors.setAllowedOrigins(Arrays.asList(origins.split(","))); cors.setAllowCredentials(true);
    cors.setAllowedMethods(List.of("GET","POST","PUT","DELETE","OPTIONS")); cors.setAllowedHeaders(List.of("Content-Type","X-CSRF-TOKEN"));
    var source=new UrlBasedCorsConfigurationSource(); source.registerCorsConfiguration("/**",cors);
    return http.cors(c->c.configurationSource(source))
      .securityContext(c->c.securityContextRepository(repo))
      .authorizeHttpRequests(a->a.requestMatchers("/api/auth/csrf","/api/auth/login","/api/auth/registro","/api/auth/verificar","/api/auth/reenviar","/api/auth/recuperar","/api/auth/restablecer","/error").permitAll()
        .requestMatchers("/api/biometria/login/**").permitAll()
        .requestMatchers("/api/estudiantes/**","/api/docentes/**","/api/cursos/**").hasRole("ADMINISTRADOR")
        .requestMatchers("/api/academico/**").hasAnyRole("ADMINISTRADOR","DOCENTE","ESTUDIANTE")
        .anyRequest().authenticated())
      .exceptionHandling(e->e.authenticationEntryPoint((req,res,ex)->json(res,401,"Tu sesión expiró o no has iniciado sesión."))
        .accessDeniedHandler((req,res,ex)->json(res,403,"Acceso no autorizado o token CSRF inválido. Recarga e inténtalo de nuevo.")))
      .logout(l->l.logoutUrl("/api/auth/salir").invalidateHttpSession(true).clearAuthentication(true).deleteCookies("JSESSIONID").logoutSuccessHandler((req,res,a)->res.setStatus(204)))
      .addFilterBefore(new OncePerRequestFilter() {
        protected void doFilterInternal(HttpServletRequest req,HttpServletResponse res,FilterChain chain) throws ServletException,IOException {
          var auth=SecurityContextHolder.getContext().getAuthentication();
          if(auth!=null && auth.getDetails() instanceof Integer version) {
            var actual=db.queryForList("SELECT version FROM usuarios WHERE correo=? AND verificado=true",auth.getName());
            if(actual.isEmpty() || ((Number)actual.get(0).get("version")).intValue()!=version) {
              var session=req.getSession(false); if(session!=null) session.invalidate(); SecurityContextHolder.clearContext();
              json(res,401,"Tu sesión fue invalidada. Vuelve a iniciar sesión."); return;
            }
          }
          chain.doFilter(req,res);
        }
      },AuthorizationFilter.class).build();
  }
  static void json(HttpServletResponse res,int status,String mensaje) throws IOException { res.setStatus(status); res.setContentType("application/json;charset=UTF-8"); res.getWriter().write("{\"mensaje\":\""+mensaje+"\"}"); }
}
