# Respuestas de evaluación

## Práctica 1: integración React, Java y PostgreSQL

1. **¿Qué función cumple fetch()?** Permite realizar solicitudes HTTP desde React hacia el backend y recibir una respuesta. En el archivo `services/api.js` se comprueba si la solicitud fue exitosa, se procesan los datos JSON y se manejan los errores. También se incluyen las cookies y el token CSRF cuando corresponde.
2. **¿Cuál es la diferencia entre una solicitud GET y una POST?** GET se utiliza para consultar información sin modificarla. POST permite enviar datos al servidor, por ejemplo, para crear un registro. En el proyecto, GET obtiene la lista de estudiantes y POST registra uno nuevo. Repetir un POST puede generar otro registro, mientras que repetir un GET no debería modificar los datos.
3. **¿Qué función cumple JSON.stringify()?** Convierte un objeto de JavaScript en texto con formato JSON para enviarlo al backend. Se utiliza al enviar los datos del formulario de estudiantes. Esta función no cifra la información.
4. **¿Por qué React no debe conectarse directamente a la base de datos?** Porque React se ejecuta en el navegador y se podrían exponer las credenciales de PostgreSQL. Spring Boot actúa como intermediario: verifica los permisos, valida los datos y realiza las consultas SQL de forma parametrizada.
5. **¿Qué es CORS y por qué es necesario configurarlo?** Es un mecanismo del navegador que controla el acceso a respuestas de otro origen. Como React y Spring Boot pueden ejecutarse en distintos puertos o dominios, se configura CORS para permitir el origen del frontend y el uso de cookies. Esto no reemplaza la autenticación ni la protección CSRF.
6. **¿Qué ventajas ofrece centralizar las llamadas a las API en una carpeta services?** Permite evitar código repetido y facilita el mantenimiento. En `services/api.js` se reúnen las direcciones, cabeceras, cookies y el manejo de errores, mientras que los componentes se encargan de mostrar la información.

## Práctica 2: estado de React

1. **¿Qué es el estado en una aplicación frontend y cuál es su importancia?** Es la información que puede cambiar mientras se utiliza la aplicación. Permite actualizar la interfaz sin recargar toda la página. En el proyecto se utiliza para los estudiantes, formularios, búsquedas, mensajes y sesiones.
2. **¿Qué diferencias existen entre props y state en React?** Las props permiten enviar información de un componente a otro y no deben modificarse directamente. El state contiene los datos que administra cada componente. Por ejemplo, `Gestor` recibe la propiedad `tipo` y `Academico` recibe `sesion`.
3. **¿Para qué se utiliza el Hook useState?** Permite guardar y actualizar información en un componente. Se utiliza para almacenar los estudiantes que devuelve la API, controlar los formularios, realizar búsquedas y mostrar mensajes de carga, éxito o error.
4. **¿Qué significa elevar el estado (Lifting State Up)?** Consiste en colocar el estado en un componente padre para compartirlo con sus componentes hijos mediante props. En el proyecto, `Aplicacion` administra la sesión y comparte esta información con otras partes del sistema, como el cronómetro, el área académica y Mi cuenta.
5. **¿Cuál es la diferencia entre Context API y Redux Toolkit?** Context API permite compartir información sin pasar props por cada nivel de componentes. Redux Toolkit ofrece una forma centralizada de organizar el estado y sus operaciones; también cuenta con RTK Query para manejar datos de una API. Para este proyecto no fue necesario utilizar Redux Toolkit.
6. **¿En qué situaciones resulta conveniente utilizar useReducer?** Cuando existen varias acciones que modifican el estado y se busca organizarlas en una sola función. En el proyecto, `operaciones` coordina las acciones de agregar, editar, eliminar y recargar. Si la solicitud HTTP es exitosa, cambia la revisión y se vuelve a consultar la lista. Si falla, se conserva el formulario y se muestra el error.
7. **¿Qué diferencia existe entre el estado de cliente y el estado de servidor?** El primero contiene datos propios de la interfaz, como la búsqueda o los campos de un formulario. El segundo corresponde a información que proviene del backend, como estudiantes, matrículas y notas. PostgreSQL conserva estos registros y React vuelve a consultarlos después de guardar los cambios.

## Práctica 3: autenticación y sesiones

1. **¿Por qué HTTP es considerado un protocolo sin estado?** Porque cada solicitud es independiente y el servidor no recuerda automáticamente las solicitudes anteriores. Las cookies y sesiones permiten mantener la identificación del usuario mientras utiliza el sistema.
2. **¿Qué diferencia existe entre una cookie y una sesión administrada por el servidor?** Una cookie es un dato almacenado en el navegador que se puede enviar al servidor. Una sesión conserva información del usuario en el backend. En este proyecto, la cookie `JSESSIONID` contiene un identificador que permite reconocer la sesión.
3. **¿Cuáles son las diferencias entre localStorage y sessionStorage?** Ambos almacenan información en el navegador. localStorage conserva los datos incluso después de cerrar el navegador, mientras que sessionStorage normalmente los elimina al cerrar la pestaña. No se recomienda guardar credenciales en ellos, ya que JavaScript puede acceder a sus datos. En el proyecto, localStorage solo comparte el momento de la última actividad entre pestañas.
4. **¿Qué es JWT y cuál es su utilidad en una API REST?** JWT (JSON Web Token) es un formato de token que puede contener datos como el identificador, rol y fecha de expiración del usuario. El servidor puede verificar su firma para controlar el acceso a recursos. Un token firmado no necesariamente está cifrado. Para esta práctica se utilizan sesiones HTTP en lugar de JWT.
5. **¿Cuál es la diferencia entre OAuth 2.0 y OpenID Connect?** OAuth 2.0 permite autorizar el acceso limitado a recursos de un servicio. OpenID Connect se basa en OAuth 2.0 y añade mecanismos para comprobar la identidad del usuario.
6. **¿Qué es un ataque de secuestro de sesión (Session Hijacking)?** Ocurre cuando alguien utiliza una credencial de sesión ajena para acceder sin autorización. Para reducir este riesgo se emplean HTTPS, cookies HttpOnly y Secure, renovación del identificador al iniciar sesión, protección CSRF, expiración y revocación de sesiones. HttpOnly ayuda a proteger la cookie, pero no elimina todos los riesgos de XSS.
7. **¿Por qué es importante invalidar una sesión cuando el usuario cierra sesión?** Porque regresar a la pantalla de acceso no es suficiente para proteger la cuenta. El backend debe invalidar la sesión y hacer que la cookie expire, de modo que el usuario tenga que autenticarse nuevamente.

## Funcionalidades adicionales

- **Biometría:** Windows Hello permite verificar al usuario. El servidor comprueba la firma mediante una clave pública, sin almacenar huellas ni imágenes del rostro. No puede distinguir si Windows utilizó huella, rostro o PIN.
- **Intentos incorrectos:** se bloquea la cuenta durante 10 minutos después del sexto intento fallido. Cancelar la ventana de Windows Hello sin enviar una respuesta no cuenta como contraseña incorrecta. También existe un límite de 20 solicitudes por minuto por IP y ruta.
- **Sesión única:** cada inicio de sesión correcto cambia la versión de la sesión. La sesión anterior deja de ser válida en el servidor.
- **Inactividad:** el servidor finaliza la sesión después de 600 segundos sin solicitudes. React muestra el tiempo restante desde la última interacción y solicita el cierre cuando termina el contador. La actividad se comparte entre pestañas del mismo origen.

## Referencias técnicas

- [Proyecto base de Andrey](https://github.com/Andrey3210/orbita-campus).
- [Spring Security: persistencia y gestión de sesión](https://docs.spring.io/spring-security/reference/servlet/authentication/session-management.html).
- [Spring Security: CSRF](https://docs.spring.io/spring-security/reference/servlet/exploits/csrf.html).
- [Yubico WebAuthn Server: registro y autenticación](https://developers.yubico.com/java-webauthn-server/).
