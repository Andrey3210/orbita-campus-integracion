# Contrato de la API

La API permite que React consulte y envíe información al backend. Todas las rutas comienzan con `/api` y utilizan JSON, excepto cuando la respuesta no contiene datos. Las fechas incluyen la zona horaria. Los identificadores son números, salvo los de WebAuthn, que utilizan base64url.

## Transporte y seguridad

React utiliza `fetch()` con `credentials: 'include'` para incluir las cookies en las solicitudes. Antes de registrar, modificar o eliminar datos (POST, PUT o DELETE), obtiene un token mediante `GET /auth/csrf` y lo envía en la cabecera indicada por `headerName`. La cookie es HttpOnly y debe tener la opción Secure al utilizar HTTPS. El token CSRF se renueva al iniciar sesión. No se guardan JWT ni contraseñas en localStorage.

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

Cuando el frontend y backend se encuentran en diferentes orígenes, se utiliza la URL pública de la API y se autoriza el origen del frontend mediante CORS. React no se conecta directamente a PostgreSQL.

## Estudiantes (administrador)

| Método y ruta | Entrada / salida | Éxito |
| --- | --- | --- |
| GET `/estudiantes` | Lista de estudiantes (DTO de salida) | 200 |
| GET `/estudiantes/{id}` | Datos del estudiante consultado (DTO de salida) | 200 |
| POST `/estudiantes` | `{codigo,nombre,correo,carrera}`; devuelve los datos registrados con `id` y cabecera Location | 201 |
| PUT `/estudiantes/{id}` | Los mismos campos; devuelve los datos actualizados | 200 |
| DELETE `/estudiantes/{id}` | No requiere datos; elimina las matrículas y la cuenta vinculadas mediante claves foráneas | 204 |

El código debe tener entre 4 y 12 caracteres (letras ASCII, números o guiones). El nombre y la carrera son obligatorios y admiten hasta 100 caracteres. Se requiere un correo institucional de la UNMSM, con un máximo de 64 caracteres antes de la arroba. El código y el correo no pueden repetirse. El backend separa la entidad `Estudiante`, los DTO, Controller, Service y Repository. Para guardar y consultar los datos se utiliza Spring JDBC.

## Docentes y cursos (administrador)

| Método y ruta | Cuerpo / finalidad |
| --- | --- |
| GET `/docentes` | Lista `{id,nombre,correo}` |
| POST `/docentes` | `{nombre,correo,clave}` registra al docente y crea su cuenta institucional |
| PUT `/docentes/{id}` | `{nombre,correo,clave?}`; clave vacía conserva la actual |
| DELETE `/docentes/{id}` | Elimina al docente si no tiene cursos asignados; de lo contrario devuelve 409 |
| GET `/cursos` | Lista `{id,codigo,nombre,docenteId,docente}` |
| POST `/cursos` | `{codigo,nombre,docenteId}` |
| PUT `/cursos/{id}` | Mismos campos |
| DELETE `/cursos/{id}` | Elimina curso y matrículas relacionadas |
| POST `/cursos/{id}/matriculas` | `{estudianteId}`; no permite matricular dos veces al mismo estudiante en un curso |
| DELETE `/cursos/{curso}/matriculas/{id}` | Retira una matrícula del curso indicado |

POST devuelve 201; PUT, 200; DELETE, 204. Las contraseñas nuevas respetan las reglas del README y se guardan con BCrypt. Al modificar un docente se invalidan sus sesiones anteriores.

## Área académica

| Ruta | Administrador | Docente | Estudiante |
| --- | --- | --- | --- |
| GET `/academico/cursos` | Todos | Sus cursos asignados | Cursos en los que está matriculado |
| GET `/academico/cursos/{id}/notas` | Matrículas del curso | Matrículas de su curso | Solo su propia matrícula |
| PUT `/academico/cursos/{curso}/notas/{id}` | No permitido | Registra notas de su curso | No permitido |

Para registrar una calificación se envía, por ejemplo, `{nota:18.5}`. La nota debe estar entre 0 y 20 y puede tener hasta dos decimales. El backend comprueba que el docente esté a cargo del curso. Si no hay calificación registrada, se devuelve `null`.

## Cuentas

| Ruta | Entrada / comportamiento |
| --- | --- |
| GET `/auth/csrf` | Pública; devuelve `{token,headerName}` y prepara la cookie |
| POST `/auth/login` | `{correo,clave}`; comprueba la cuenta, el bloqueo y la contraseña; renueva el identificador y CSRF, crea una nueva versión de sesión y devuelve `{id,correo,rol,nombre}` |
| GET `/auth/me` | Devuelve perfil de la sesión actual |
| GET `/auth/ping` | Devuelve `{inactividadSegundos:600}` de la sesión real |
| POST `/auth/salir` | Invalida la sesión y hace que la cookie JSESSIONID expire; 204 |
| POST `/auth/registro` | `{nombre,codigo,carrera,correo,clave}`; siempre rol estudiante; envía enlace y no inicia sesión |
| POST `/auth/reenviar` | `{correo}`; muestra un mensaje general y envía el enlace si corresponde |
| POST `/auth/verificar` | `{token,clave}`; comprueba la contraseña del registro y utiliza el enlace una sola vez |
| POST `/auth/recuperar` | `{correo}`; muestra un mensaje general y envía el enlace si corresponde |
| POST `/auth/restablecer` | `{token,clave}`; utiliza el enlace, actualiza el hash de la contraseña e invalida las sesiones |
| POST `/auth/clave` | Sesión autenticada; `{anterior,clave}`; actualiza el hash de la contraseña e invalida las sesiones |

Los enlaces de confirmación y recuperación duran 30 minutos. En PostgreSQL solo se guarda su hash SHA-256. Al solicitar otro enlace del mismo tipo, el anterior queda sin efecto. Si el estudiante ya tiene una ficha, el registro vincula su cuenta únicamente cuando coinciden el correo y el código, sin modificar la ficha. No puede iniciar sesión hasta confirmar su correo.

## WebAuthn

| Ruta | Finalidad |
| --- | --- |
| POST `/biometria/registro/opciones` | Sesión autenticada y `{correo,clave}` para confirmar la identidad; prepara el registro en el autenticador del dispositivo y exige verificar al usuario |
| POST `/biometria/registro/verificar` | Recibe la credencial creada por el navegador; verifica y almacena la clave pública |
| POST `/biometria/login/opciones` | Pública con CSRF y `{correo}`; genera opciones de autenticación |
| POST `/biometria/login/verificar` | Recibe respuesta firmada del autenticador; inicia una sesión única, igual que el acceso con contraseña |
| GET `/biometria` | Lista identificadores y fechas de credenciales de la cuenta actual |
| DELETE `/biometria/{id}` | Elimina únicamente una credencial propia |

El servidor guarda un desafío válido por 2 minutos que solo puede utilizarse una vez. El navegador envía el resultado de `navigator.credentials.create()` o `get()`. La biblioteca Yubico comprueba la firma, el RP ID, el origen y la información de verificación del usuario. También se guarda el contador de firmas. Si cambia el dominio, se debe registrar nuevamente el autenticador.

## Errores

| Estado | Significado |
| --- | --- |
| 400 | Datos inválidos, nota fuera de rango o desafío/enlace inválido |
| 401 | Credenciales incorrectas, sesión vencida o invalidada |
| 403 | Acceso sin permiso, correo sin verificar o solicitud rechazada por CSRF o CORS |
| 404 | Registro inexistente |
| 409 | Correo o código repetido, o registro relacionado que impide la operación |
| 423 | Cuenta bloqueada tras seis verificaciones incorrectas |
| 429 | Se superó el límite de solicitudes por IP y ruta |
| 503 | Fallo al enviar el correo |

La mayoría de los errores devuelven un objeto `{mensaje}`. Los errores de validación también pueden indicar los `campos` incorrectos. Si CORS rechaza una solicitud, la respuesta puede llegar como texto y el frontend muestra un mensaje general. No se muestran consultas SQL, detalles internos de errores ni contraseñas.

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

Una cuenta de administrador no necesita estar vinculada a una ficha de docente o estudiante. La tabla `fallos_acceso` registra los intentos incorrectos por correo, incluso si no existe la cuenta. El mensaje de acceso incorrecto es el mismo en ambos casos para proteger la información de los usuarios.
