# Contrato de la API

Todas las rutas tienen prefijo `/api`. El cuerpo de entrada/salida es JSON, salvo las respuestas sin contenido. Las fechas se expresan con zona horaria. Los IDs son numéricos, excepto los identificadores WebAuthn codificados en base64url.

## Transporte y seguridad

React usa `fetch` con `credentials: 'include'`. Antes de cada POST/PUT/DELETE obtiene un token con `GET /auth/csrf` y envía el valor en la cabecera indicada por `headerName`. La cookie de sesión es HttpOnly y debe ser Secure por HTTPS. El token CSRF se renueva al autenticar. No hay JWT ni contraseñas en localStorage.

```javascript
const csrf = await fetch('/api/auth/csrf', {credentials:'include'}).then(r=>r.json());
const respuesta = await fetch('/api/estudiantes', {
  method:'POST', credentials:'include',
  headers:{'Content-Type':'application/json',[csrf.headerName]:csrf.token},
  body:JSON.stringify({codigo:'20260002',nombre:'Ana Prueba',correo:'ana.prueba@unmsm.edu.pe',carrera:'Sistemas'})
});
if (!respuesta.ok) throw new Error((await respuesta.json()).mensaje);
const estudiante = await respuesta.json();
```

En otro origen se utiliza la URL pública de la API y un origen CORS permitido. Nunca se conecta React directamente a PostgreSQL.

## Estudiantes (administrador)

| Método y ruta | Entrada / salida | Éxito |
| --- | --- | --- |
| GET `/estudiantes` | Lista de DTO de salida | 200 |
| GET `/estudiantes/{id}` | Un DTO de salida | 200 |
| POST `/estudiantes` | `{codigo,nombre,correo,carrera}`; devuelve DTO con `id` y cabecera Location | 201 |
| PUT `/estudiantes/{id}` | Mismos campos; devuelve DTO actualizado | 200 |
| DELETE `/estudiantes/{id}` | Sin cuerpo; elimina matrículas y cuenta vinculadas por FK | 204 |

Código: 4–12 letras ASCII, dígitos o guion. Nombre y carrera: obligatorios, máximo 100 caracteres. Correo: formato institucional UNMSM y local-part máximo 64 caracteres. Código y correo son únicos. La entidad `Estudiante`, los DTO, Controller, Service y Repository tienen responsabilidades separadas; la persistencia utiliza Spring JDBC.

## Docentes y cursos (administrador)

| Método y ruta | Cuerpo / finalidad |
| --- | --- |
| GET `/docentes` | Lista `{id,nombre,correo}` |
| POST `/docentes` | `{nombre,correo,clave}` crea docente y cuenta institucional aprovisionada |
| PUT `/docentes/{id}` | `{nombre,correo,clave?}`; clave vacía conserva la actual |
| DELETE `/docentes/{id}` | Retira docente sin cursos asignados; con cursos devuelve 409 |
| GET `/cursos` | Lista `{id,codigo,nombre,docenteId,docente}` |
| POST `/cursos` | `{codigo,nombre,docenteId}` |
| PUT `/cursos/{id}` | Mismos campos |
| DELETE `/cursos/{id}` | Elimina curso y matrículas relacionadas |
| POST `/cursos/{id}/matriculas` | `{estudianteId}`; la pareja curso/estudiante es única |
| DELETE `/cursos/{curso}/matriculas/{id}` | Retira una matrícula del curso indicado |

POST devuelve 201; PUT, 200; DELETE, 204. Las contraseñas nuevas respetan las reglas del README y se guardan con BCrypt. Modificar un docente revoca sus sesiones anteriores.

## Área académica

| Ruta | Administrador | Docente | Estudiante |
| --- | --- | --- | --- |
| GET `/academico/cursos` | Todos | Sus cursos asignados | Cursos en los que está matriculado |
| GET `/academico/cursos/{id}/notas` | Matrículas del curso | Matrículas de su curso | Solo su propia matrícula |
| PUT `/academico/cursos/{curso}/notas/{id}` | Denegado | Permite calificar su curso | Denegado |

La escritura recibe `{nota:18.5}`. La nota debe estar entre 0 y 20 y tener hasta dos decimales. No basta con conocer un ID: el servidor comprueba que el docente sea responsable del curso. Una nota ausente se representa con `null`.

## Cuentas

| Ruta | Entrada / comportamiento |
| --- | --- |
| GET `/auth/csrf` | Pública; devuelve `{token,headerName}` y prepara la cookie |
| POST `/auth/login` | `{correo,clave}`; verifica cuenta, bloqueo y contraseña; rota ID y CSRF, crea nueva versión de sesión y devuelve `{id,correo,rol,nombre}` |
| GET `/auth/me` | Devuelve perfil de la sesión actual |
| GET `/auth/ping` | Devuelve `{inactividadSegundos:600}` de la sesión real |
| POST `/auth/salir` | Invalida la sesión y expira JSESSIONID; 204 |
| POST `/auth/registro` | `{nombre,codigo,carrera,correo,clave}`; siempre rol estudiante; envía enlace y no inicia sesión |
| POST `/auth/reenviar` | `{correo}`; respuesta genérica; envía enlace si procede |
| POST `/auth/verificar` | `{token,clave}`; exige la clave elegida al registrar; consume el enlace |
| POST `/auth/recuperar` | `{correo}`; respuesta genérica; envía enlace si procede |
| POST `/auth/restablecer` | `{token,clave}`; consume enlace, cambia hash y revoca sesiones |
| POST `/auth/clave` | Sesión autenticada; `{anterior,clave}`; cambia hash y revoca sesiones |

Los enlaces vencen en 30 minutos y solo sus hashes SHA-256 se almacenan en PostgreSQL. Un reenvío reemplaza el enlace anterior del mismo tipo. El registro vincula una ficha existente únicamente si coinciden correo y código; no altera la ficha administrativa. La cuenta permanece inactiva para login hasta verificar el buzón.

## WebAuthn

| Ruta | Finalidad |
| --- | --- |
| POST `/biometria/registro/opciones` | Sesión autenticada y `{correo,clave}` para reautenticar; genera opciones de creación para autenticador de plataforma con verificación de usuario obligatoria |
| POST `/biometria/registro/verificar` | Recibe la credencial creada por el navegador; verifica y almacena la clave pública |
| POST `/biometria/login/opciones` | Pública con CSRF y `{correo}`; genera opciones de autenticación |
| POST `/biometria/login/verificar` | Recibe respuesta firmada del autenticador; abre la misma clase de sesión única que el login con contraseña |
| GET `/biometria` | Lista identificadores y fechas de credenciales de la cuenta actual |
| DELETE `/biometria/{id}` | Elimina únicamente una credencial propia |

El desafío se guarda en la sesión del servidor, vence en 2 minutos y se consume una sola vez. El cliente envía el resultado real de `navigator.credentials.create()` o `get()`. La biblioteca Yubico valida firma, RP ID, origen y bits de verificación; el servidor también conserva el contador de firmas. Cambiar de dominio requiere volver a registrar el autenticador.

## Errores

| Estado | Significado |
| --- | --- |
| 400 | Datos inválidos, nota fuera de rango o desafío/enlace inválido |
| 401 | Credenciales incorrectas, sesión vencida o invalidada |
| 403 | Rol/curso no permitido, correo no verificado, CSRF o CORS no permitido |
| 404 | Registro inexistente |
| 409 | Correo/código duplicado o restricción referencial |
| 423 | Cuenta bloqueada tras seis verificaciones incorrectas |
| 429 | Límite adicional de solicitudes por IP/ruta |
| 503 | Fallo al enviar el correo |

La mayoría de errores de aplicación devuelven `{mensaje}` y los de validación pueden incluir `campos`. Un origen CORS rechazado puede producir una respuesta de texto del filtro; el frontend muestra un mensaje genérico en ese caso. No se exponen SQL, trazas ni contraseñas.

## Modelo de datos

```mermaid
erDiagram
  ESTUDIANTES ||--o| USUARIOS : cuenta
  DOCENTES ||--o| USUARIOS : cuenta
  DOCENTES ||--o{ CURSOS : imparte
  ESTUDIANTES ||--o{ MATRICULAS : cursa
  CURSOS ||--o{ MATRICULAS : incluye
  USUARIOS ||--o{ TOKENS_CUENTA : verifica
  USUARIOS ||--o{ CREDENCIALES : autentica
```

Los administradores pueden no tener una ficha docente/estudiante. `fallos_acceso` conserva intentos por correo, incluso para cuentas inexistentes, y el mismo mensaje de credenciales incorrectas evita distinguirlas en el login.
