# Respuestas de evaluación

## Práctica 1: integración React, Java y PostgreSQL

1. **¿Qué función cumple fetch()?** Inicia solicitudes HTTP desde React hacia la API. Retorna una promesa con `Response`; se comprueba `ok`/`status` y se transforma el cuerpo con `json()`. En este proyecto `services/api.js` centraliza errores, `credentials: 'include'`, cabeceras y CSRF.
2. **GET y POST.** GET consulta recursos sin solicitar cambios; debe ser seguro e idempotente. POST envía una operación que puede crear un recurso o cambiar estado y no tiene garantizada la idempotencia. Aquí GET lista estudiantes y POST registra uno.
3. **JSON.stringify().** Serializa objetos de JavaScript a texto JSON para el cuerpo HTTP. No cifra datos ni convierte automáticamente una petición en segura.
4. **¿Por qué React no se conecta directamente a PostgreSQL?** El navegador expondría credenciales y permitiría eludir permisos y reglas de negocio. La API valida la identidad, el rol y la entrada, ejecuta SQL parametrizado y devuelve solo los datos autorizados.
5. **CORS.** Es el mecanismo del navegador que controla el acceso de scripts a respuestas de otro origen. Se configura para el origen concreto de React y las cookies. No sustituye autenticación, autorización ni CSRF.
6. **Carpeta services.** Evita repetir URLs, cabeceras, cookies y tratamiento de errores. Permite cambiar la API y probar el transporte en un lugar sin mezclarlo con el diseño de componentes.

## Práctica 2: estado de React

1. **Estado.** Son los datos que cambian durante la interacción y determinan la interfaz: lista de estudiantes, búsqueda, campos, carga, errores y sesión. Al actualizarlo React calcula la vista correspondiente.
2. **Props y state.** Las props son entradas recibidas de un componente padre y no deben mutarse. El state pertenece al componente y se actualiza con sus funciones. `Gestor` recibe `tipo`; `Academico` recibe `sesion`.
3. **useState.** Declara un valor persistente entre renderizados y su actualizador. Aquí almacena los estudiantes recibidos, los campos del formulario, la búsqueda y los estados de carga/error/éxito.
4. **Elevar el estado.** Trasladarlo al ancestro común de componentes que necesitan coordinarlo y pasar valores/acciones por props. `Aplicacion` mantiene la sesión y la comparte con el cronómetro, el área académica y Mi cuenta.
5. **Context API y Redux Toolkit.** Context distribuye valores por el árbol sin encadenar props; no aporta por sí solo un modelo de actualizaciones ni cacheo. Redux Toolkit organiza un almacén externo con slices, reducers y herramientas para lógica compartida compleja; RTK Query añade gestión de datos remotos. No hace falta incorporar Redux en esta aplicación pequeña.
6. **useReducer.** Conviene cuando varias acciones siguen reglas comunes. `operaciones` coordina agregar, editar, eliminar y recargar; tras una operación HTTP exitosa aumenta la revisión y el efecto vuelve a consultar la lista. Un fallo conserva el formulario y no marca éxito.
7. **Estado de cliente y servidor.** El primero incluye búsqueda, campo editado y confirmación de borrado; es local a la interfaz. El segundo incluye estudiantes, matrículas y notas; PostgreSQL es su fuente de verdad y puede cambiar por otras solicitudes. Después de guardar se vuelve a cargar desde la API.

## Práctica 3: autenticación y sesiones

1. **HTTP sin estado.** Cada solicitud es independiente. La continuidad se construye mediante mecanismos como una cookie con identificador de sesión y un contexto autenticado en el servidor.
2. **Cookie y sesión.** La cookie es un dato que almacena y envía el navegador bajo reglas de dominio, ruta y seguridad. La sesión contiene información mantenida en el servidor. Aquí `JSESSIONID` es opaco; el contexto autenticado permanece en el servidor.
3. **localStorage y sessionStorage.** Ambos almacenan texto accesible a JavaScript del mismo origen. localStorage persiste entre aperturas y se comparte por origen; sessionStorage dura la sesión de la pestaña. Son vulnerables a lectura por XSS. Aquí ninguno guarda credenciales ni tokens; localStorage solo comparte el instante de actividad para sincronizar el cronómetro entre pestañas.
4. **JWT.** Es un formato de token con declaraciones verificables mediante firma o MAC; puede servir como credencial de API. Firmado no significa cifrado. Esta adaptación utiliza sesiones HTTP para cumplir la práctica, en lugar de los JWT del proyecto base.
5. **OAuth 2.0 y OpenID Connect.** OAuth 2.0 delega autorización para acceder a recursos mediante tokens. OpenID Connect añade una capa de identidad sobre OAuth 2.0, con ID Token y semántica de autenticación del usuario.
6. **Secuestro de sesión.** Un atacante obtiene o reutiliza una credencial de sesión válida. HTTPS, HttpOnly, Secure, rotación al autenticar, CSRF, expiración, una sola sesión y revocación reducen el riesgo. HttpOnly no elimina todos los daños de XSS.
7. **Invalidar al cerrar sesión.** Impide reutilizar la sesión anterior para acceder a recursos. Borrar una variable de React solo ocultaría la interfaz; el backend debe invalidar la sesión y expirar la cookie.

## Reglas adicionales solicitadas

- **Biometría:** el navegador se comunica con Windows Hello o un autenticador de plataforma. La API exige verificación de usuario y comprueba la firma con una clave pública. La aplicación no accede a muestras biométricas y no puede determinar si Windows usó huella, rostro o PIN.
- **Seis fallos:** se contabilizan las verificaciones fallidas del servidor por correo, con bloqueo de 10 minutos desde el sexto fallo. Cancelar el diálogo nativo sin enviar una respuesta no es una contraseña incorrecta. Existe además un límite por IP/ruta de 20 solicitudes por minuto.
- **Sesión única:** cada acceso correcto incrementa la versión de sesión de la cuenta. La versión anterior deja de ser válida en el servidor aunque otra pestaña todavía muestre una pantalla antigua.
- **Inactividad:** el servidor expira la sesión a los 600 segundos sin solicitudes y React muestra el tiempo restante desde la última interacción; al agotarse solicita cierre de sesión. La actividad visible se comparte entre pestañas del mismo origen.

## Referencias técnicas

- [Proyecto base de Andrey](https://github.com/Andrey3210/orbita-campus).
- [Spring Security: persistencia y gestión de sesión](https://docs.spring.io/spring-security/reference/servlet/authentication/session-management.html).
- [Spring Security: CSRF](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html).
- [Yubico WebAuthn Server: registro y autenticación](https://developers.yubico.com/java-webauthn-server/).
