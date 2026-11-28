# Órbita Campus · Integración académica

Proyecto para la actividad **8.2 — Integración Frontend y Backend** de Taller de construcción de software web. Implementa las tres prácticas del PDF: CRUD de estudiantes, estado de React y autenticación con sesiones y roles.

Basado en [Andrey3210/orbita-campus](https://github.com/Andrey3210/orbita-campus), commit `a78a22e15b0f3048a64e50da4418fe9360cc6f2e`. Se conservaron el formulario de acceso, los flujos de cuenta, los estilos, las transiciones y las imágenes referenciales del proyecto de Andrey. La adaptación cambia MySQL/JWT por PostgreSQL/sesión HTTP para cumplir la consigna, y desarrolla el dominio académico de estudiantes, docentes, cursos, matrículas y notas.

## Funcionalidades

- Inicio de sesión institucional, registro, confirmación del correo, reenvío, recuperación y cambio de contraseña.
- Correo `@unmsm.edu.pe` validado en frontend y backend. Contraseñas nuevas: mínimo 12 caracteres, una letra y un número, máximo 72 bytes; BCrypt con coste 12.
- **6 intentos incorrectos**: el sexto bloquea la cuenta durante **10 minutos**. El bloqueo persiste en PostgreSQL y también afecta el acceso con passkey. Un acceso correcto reinicia el contador si la cuenta no está bloqueada.
- **Una sola sesión válida por cuenta**: un nuevo acceso invalida la anterior, que recibe HTTP 401 en su siguiente solicitud. Cambiar/restablecer la contraseña revoca las sesiones existentes.
- **10 minutos de inactividad**, con cuenta regresiva arriba. La actividad de teclado, clic, desplazamiento o toque reinicia el contador. Las pestañas del mismo usuario comparten el instante de actividad; una consulta automática no se considera actividad.
- Acceso biométrico mediante **WebAuthn / Windows Hello**. Primero se registra desde Mi cuenta, confirmando la contraseña. El servidor verifica desafío de un solo uso de 2 minutos, origen, RP ID, firma y verificación de usuario mediante Yubico WebAuthn Server. Solo almacena clave pública e identificadores, nunca huellas o rostros. Windows puede ofrecer un PIN como alternativa: WebAuthn no permite exigir un tipo biométrico concreto.
- CRUD de estudiantes, docentes y cursos; búsqueda por nombre sin distinguir tildes; contador; matrícula; registro de calificaciones de 0 a 20 por el docente responsable; consulta del estudiante limitada a sus cursos y sus notas.
- Cookies HttpOnly, Secure en producción, protección CSRF, CORS con orígenes explícitos, validación de entradas, SQL parametrizado, restricciones de integridad y mensajes HTTP de error.

## Ejecutar en local

Requiere Docker Compose, Node 24 y npm. Alternativamente, Java 17, Maven 3.9 y PostgreSQL 18 para ejecutar sin contenedores.

```powershell
Copy-Item .env.example .env
# Cambia DB_PASSWORD en .env
docker compose up --build -d
cd frontend
npm ci
npm run dev
```

Abre `http://localhost:5173`. El proxy de Vite conecta `/api` a `http://127.0.0.1:8080`. El buzón de desarrollo está en `http://localhost:8025`: captura los enlaces de registro y recuperación sin enviar correos reales. Para WebAuthn usa **localhost**, no `127.0.0.1`, y un navegador actual con los métodos JSON de WebAuthn.

El perfil **demo** escucha por defecto en la interfaz local. Docker lo sobrescribe dentro del contenedor y publica su puerto solo en `127.0.0.1`. Este perfil admite HTTP local y crea, únicamente en una base sin usuarios, estas cuentas ficticias:

| Rol | Correo | Contraseña local |
| --- | --- | --- |
| Administrador | admin@unmsm.edu.pe | OrbitaAdmin2026! |
| Docente | docente@unmsm.edu.pe | OrbitaDocente2026! |
| Estudiante | estudiante@unmsm.edu.pe | OrbitaEstudiante2026! |

Estas claves pertenecen a datos de desarrollo; **no activar el perfil demo en una instancia pública**. Crear un estudiante desde administración crea su ficha. El estudiante puede registrar su cuenta con ese mismo correo y código; la cuenta queda vinculada a la ficha y exige verificar el buzón. Si no existe una ficha para ese correo, el registro crea una nueva. El registro no modifica los datos de una ficha existente.

Sin Docker, crea una base vacía y configura antes de arrancar Java:

```powershell
$env:DB_URL='jdbc:postgresql://localhost:5432/orbita'
$env:DB_USER='orbita'
$env:DB_PASSWORD='tu-clave-local'
$env:SPRING_PROFILES_ACTIVE='demo'
mvn -f backend/pom.xml spring-boot:run
```

En esta modalidad configura también un SMTP local o real para los flujos de correo.

## Pruebas

```powershell
# Usa una base PostgreSQL vacía, exclusiva para pruebas: las pruebas limpian sus tablas.
$env:TEST_DB_URL='jdbc:postgresql://localhost:5432/orbitatest'
$env:TEST_DB_USER='orbita'
$env:TEST_DB_PASSWORD='tu-clave-de-pruebas'
mvn -f backend/pom.xml verify
cd frontend
npm ci
npm test
npm run build
```

El workflow verifica Java y React con PostgreSQL real y publica Pages después de superar los checks. [Plan y evidencias](docs/pruebas.md), [respuestas de evaluación](docs/evaluacion.md), [contrato de la API](docs/api.md) y [colección Postman](docs/Orbita-Campus.postman_collection.json).

La colección también se puede ejecutar con `npx newman@6.2.1 run docs/Orbita-Campus.postman_collection.json`. La prueba de espera completa de inactividad se ejecuta con `python docs/verificar_inactividad.py` contra la instalación demo local y tarda algo más de 10 minutos.

## Publicar frontend y API

GitHub Pages aloja React. Java y PostgreSQL se despliegan aparte. En GitHub, Settings → Pages → Source: GitHub Actions. Define la variable de repositorio `VITE_API_URL` con el origen HTTPS del backend, sin `/api`, y ejecuta el workflow. No introduzcas contraseñas en variables `VITE_`: quedan visibles en el bundle.

Railway puede construir `backend/Dockerfile` usando la raíz de servicio `/backend` y `backend/railway.toml`. El backend necesita estas variables:

| Variable | Valor / propósito |
| --- | --- |
| DB_URL | URL JDBC de PostgreSQL, usando red privada y SSL si el proveedor lo exige |
| DB_USER / DB_PASSWORD | Credenciales de PostgreSQL |
| APP_ORIGINS | `https://andrey3210.github.io` (origen, sin ruta) |
| FRONTEND_URL | `https://andrey3210.github.io/orbita-campus-integracion` |
| RP_ID | `andrey3210.github.io` |
| WEBAUTHN_ORIGINS | `https://andrey3210.github.io` |
| COOKIE_SECURE | `true` |
| COOKIE_SAME_SITE | `none` para Pages y una API de otro sitio; preferir dominios del mismo sitio para no depender de cookies de terceros |
| SMTP_HOST / SMTP_PORT | Servidor de correo autorizado |
| SMTP_USER / SMTP_PASSWORD | Credenciales SMTP |
| SMTP_AUTH / SMTP_TLS | `true` según el proveedor |
| MAIL_FROM | Remitente autorizado |
| BREVO_API_KEY | Alternativa de correo HTTPS conservada del proyecto base; al configurarla se utiliza Brevo en lugar de SMTP |
| BOOTSTRAP_ADMIN_EMAIL / BOOTSTRAP_ADMIN_PASSWORD | Cuenta institucional y clave inicial fuerte, solo para aprovisionar la primera administración; retirar después |

No activar `demo` en producción. La aplicación escucha en `PORT` y el chequeo de disponibilidad puede usar `GET /api/auth/csrf`. La sesión está en memoria del servidor: un reinicio cierra las sesiones; para varias réplicas hace falta un almacén compartido de Spring Session o afinidad de sesión. El contador de versión y los bloqueos sí persisten en PostgreSQL.

Al cambiar el origen del frontend hay que registrar nuevamente la passkey: las credenciales WebAuthn están vinculadas al RP ID. Si el navegador bloquea cookies de terceros entre Pages y la API, utiliza dominios del mismo sitio; no cambies a tokens en localStorage como solución.
