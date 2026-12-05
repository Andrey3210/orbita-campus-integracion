# Órbita Campus · Integración académica

Para el Proyecto Final de gestión de solicitudes universitarias, consulta [Órbita Campus y sus documentos de entrega](https://github.com/Andrey3210/orbita-campus/blob/main/docs/entrega-final.md).

Este proyecto corresponde a la actividad **8.2 — Integración Frontend y Backend** del curso Taller de Construcción de Software Web. En una misma aplicación se desarrollaron las tres prácticas: gestión de estudiantes, manejo de estado en React y autenticación de usuarios.

Se tomó como base el proyecto [Andrey3210/orbita-campus](https://github.com/Andrey3210/orbita-campus), commit `a78a22e15b0f3048a64e50da4418fe9360cc6f2e`. Se conservaron las pantallas de acceso, las funciones de cuenta, los estilos, las transiciones y las imágenes. Para cumplir con la actividad, se reemplazó MySQL por PostgreSQL y JWT por sesiones HTTP. También se incorporó la gestión de estudiantes, docentes, cursos, matrículas y notas.

## Últimos avances

- Se documentó el despliegue de la API en Railway, la publicación del frontend en GitHub Pages y la configuración de Brevo para el correo.
- Las evidencias del 28 de noviembre registran 11 pruebas de integración de Java, 3 de React y 12 comprobaciones de Newman sin fallos. También quedó registrada la expiración real de sesión tras diez minutos de inactividad. La prueba con hardware personal de Windows Hello sigue pendiente.
- El PR #1 revisó la redacción de este README, el contrato de la API, las respuestas de evaluación y el plan de pruebas. Sus ediciones ya están incorporadas en esta rama.

[Registro de uso de IA](docs/registro-ia.md)

## Funcionalidades

- Registro e inicio de sesión con correo institucional, confirmación de correo y recuperación o cambio de contraseña.
- Validación del correo `@unmsm.edu.pe` en el frontend y backend. Las contraseñas nuevas deben tener al menos 12 caracteres, una letra y un número, con un máximo de 72 bytes. Se protegen con BCrypt (coste 12).
- Después de **6 intentos incorrectos**, la cuenta se bloquea durante **10 minutos**. El bloqueo se guarda en PostgreSQL y también se aplica al acceso con passkey. Un inicio correcto reinicia el contador si la cuenta no está bloqueada.
- Solo se permite una sesión válida por cuenta. Al iniciar otra sesión, la anterior recibe el código HTTP 401 en su siguiente solicitud. Cambiar o recuperar la contraseña también invalida las sesiones anteriores.
- La sesión vence después de **10 minutos de inactividad**. La pantalla muestra el tiempo restante; escribir, hacer clic, desplazarse o tocar la pantalla reinicia el contador. Las pestañas comparten la última actividad y las consultas automáticas no cuentan como interacción.
- Acceso mediante WebAuthn y Windows Hello. Se activa desde Mi cuenta, confirmando la contraseña. El servidor utiliza Yubico WebAuthn Server para verificar el desafío de un solo uso (válido por 2 minutos), el origen, el RP ID, la firma y la verificación del usuario. Solo guarda la clave pública y los identificadores, no huellas ni imágenes del rostro. Windows también puede ofrecer un PIN.
- Registro, consulta, edición y eliminación (CRUD) de estudiantes, docentes y cursos. Se incluye búsqueda por nombre sin distinguir tildes, contador de registros y matrícula. El docente responsable registra notas de 0 a 20 y el estudiante consulta únicamente sus cursos y notas.
- Para proteger la información se utilizan cookies HttpOnly y Secure en producción, protección CSRF, configuración CORS con orígenes permitidos, validación de datos, consultas SQL parametrizadas y restricciones de integridad. Los errores se comunican mediante respuestas HTTP.

## Ejecutar en local

Para ejecutar el proyecto se necesita Docker Compose, Node 24 y npm. Si no se utiliza Docker, se requiere Java 17, Maven 3.9 y PostgreSQL 18.

```powershell
Copy-Item .env.example .env
# cambiar la clave DB_PASSWORD en .env
docker compose up --build -d
cd frontend
npm ci
npm run dev
```

Abre `http://localhost:5173`. El proxy de Vite conecta `/api` a `http://127.0.0.1:8080`. El buzón de desarrollo está en `http://localhost:8025`: captura los enlaces de registro y recuperación sin enviar correos reales. Para WebAuthn usa **localhost**, no `127.0.0.1`, y un navegador actual con los métodos JSON de WebAuthn.

El perfil **demo** está pensado para realizar pruebas en la computadora. Docker permite acceder al servidor desde `127.0.0.1`. Este perfil admite HTTP local y crea las siguientes cuentas ficticias solo cuando la base de datos no tiene usuarios:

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
# usar una base vacia solo para pruebas
$env:TEST_DB_URL='jdbc:postgresql://localhost:5432/orbitatest'
$env:TEST_DB_USER='orbita'
$env:TEST_DB_PASSWORD='tu-clave-de-pruebas'
mvn -f backend/pom.xml verify
cd frontend
npm ci
npm test
npm run build
```

GitHub Actions ejecuta las pruebas de Java y React con PostgreSQL. Si las pruebas pasan, publica el frontend en GitHub Pages. [Plan y evidencias](docs/pruebas.md), [respuestas de evaluación](docs/evaluacion.md), [contrato de la API](docs/api.md) y [colección Postman](docs/Orbita-Campus.postman_collection.json).

La colección también se puede ejecutar con `npx newman@6.2.1 run docs/Orbita-Campus.postman_collection.json`. La prueba de espera completa de inactividad se ejecuta con `python docs/verificar_inactividad.py` contra la instalación demo local y tarda algo más de 10 minutos.

## Publicar frontend y API

GitHub Pages aloja React. Java y PostgreSQL se despliegan aparte. En GitHub, Settings → Pages → Source: GitHub Actions. Define la variable de repositorio `VITE_API_URL` con el origen HTTPS del backend, sin `/api`, y ejecuta el workflow. No se deben guardar contraseñas en variables `VITE_`, porque pueden verse en los archivos del frontend.

Railway puede construir `backend/Dockerfile` usando la raíz de servicio `/backend` y `backend/railway.toml`. El backend necesita estas variables:

| Variable | Valor / propósito |
| --- | --- |
| DB_URL | URL JDBC de PostgreSQL, usando red privada y SSL si el proveedor lo exige |
| DB_USER / DB_PASSWORD | Credenciales de PostgreSQL |
| APP_ORIGINS | `https://andrey3210.github.io` (dirección del sitio, sin la ruta del proyecto) |
| FRONTEND_URL | `https://andrey3210.github.io/orbita-campus-integracion` |
| RP_ID | `andrey3210.github.io` |
| WEBAUTHN_ORIGINS | `https://andrey3210.github.io` |
| COOKIE_SECURE | `true` |
| COOKIE_SAME_SITE | `none` para Pages y una API de otro sitio; se recomienda usar dominios del mismo sitio para evitar depender de cookies de terceros |
| SMTP_HOST / SMTP_PORT | Servidor de correo autorizado |
| SMTP_USER / SMTP_PASSWORD | Credenciales SMTP |
| SMTP_AUTH / SMTP_TLS | `true` según el proveedor |
| MAIL_FROM | Remitente autorizado |
| BREVO_API_KEY | Alternativa de correo HTTPS conservada del proyecto base; al configurarla se utiliza Brevo en lugar de SMTP |
| BOOTSTRAP_ADMIN_EMAIL / BOOTSTRAP_ADMIN_PASSWORD | Cuenta institucional y clave inicial fuerte, Solo para crear la primera cuenta administradora; retirar después |

No activar `demo` en producción. La aplicación escucha en `PORT` y el chequeo de disponibilidad puede usar `GET /api/auth/csrf`. Las sesiones se guardan en la memoria del servidor, por lo que se cierran al reiniciarlo. Si se utilizan varias instancias del backend, se necesita un almacén compartido de Spring Session o mantener cada sesión en la misma instancia. El contador de versión y los bloqueos sí persisten en PostgreSQL.

Al cambiar el origen del frontend hay que registrar nuevamente la passkey: las credenciales WebAuthn están vinculadas al RP ID. Si el navegador bloquea cookies de terceros entre Pages y la API, utiliza dominios del mismo sitio; no cambies a tokens en localStorage como solución.
