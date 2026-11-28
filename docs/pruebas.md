# Pruebas del sistema

## Resultados del 28 de noviembre de 2026

Las pruebas se realizaron para comprobar la integración de React, Spring Boot y PostgreSQL, el manejo de estado y el control de acceso de los usuarios.

| Prueba | Resultado |
| --- | --- |
| Backend (JUnit) | 11 pruebas de integración sin fallos ni errores, con PostgreSQL 18 en una base de datos exclusiva para pruebas. Los datos de demostración se preparan nuevamente antes de cada caso. |
| Frontend | 3 pruebas aprobadas: validación del correo institucional, búsqueda por nombre y manejo de operaciones con el reducer. |
| Compilación | Maven generó el archivo JAR y Vite generó los archivos de producción. |
| React en Chrome | Se comprobó el inicio de sesión como administrador, el registro de Andrés Evidencia, la búsqueda por andres, el cambio de carrera, la eliminación con confirmación, el contador, la lista vacía y el cierre de sesión. Los datos de prueba se eliminaron de la base local. |
| Colección Postman con Newman 6.2.1 | 17 solicitudes HTTP y 12 comprobaciones sin fallos. Se probó la obtención del token CSRF, las consultas, el registro, la edición, la eliminación, la validación de un correo externo y el cierre de sesión. |
| WebAuthn | Se utilizó un autenticador de software con una clave EC P-256 para comprobar el registro de una credencial (attestation none), la firma del desafío, la creación de sesión, la invalidación de la sesión anterior, el contador de firmas y el rechazo de desafíos repetidos, respuestas falsas y registros sin sesión. |

La colección de Postman se ejecutó mediante Newman, una herramienta que permite correr sus solicitudes desde la terminal. En esta ejecución no se utilizó la interfaz gráfica de Postman.

Las pruebas de WebAuthn se realizaron con un autenticador de software dentro de JUnit. La verificación de huella o rostro mediante Windows Hello queda pendiente de una prueba con el dispositivo del usuario. También se simuló el envío de correos en JUnit para comprobar los enlaces de registro y recuperación sin enviar mensajes reales a la universidad.

Para comprobar la expiración de sesión se utilizó la configuración de 10 minutos de `application.properties`. La ruta `GET /api/auth/ping` devolvió 600 segundos y se verificó la opción HttpOnly de la cookie. El contador de la pantalla disminuyó y se reinició al interactuar con la aplicación. Después de esperar 605 segundos sin realizar solicitudes, el servidor respondió con HTTP 401, lo que confirmó que la sesión había vencido.

También se realizaron pruebas sobre la API publicada en Railway mediante HTTPS. Con una cuenta administradora se verificaron las opciones Secure, HttpOnly y SameSite=None de la cookie, el origen permitido de GitHub Pages, la expiración de 600 segundos, la invalidación de sesiones anteriores y las operaciones CRUD. Al finalizar se retiraron los registros temporales.

## Pruebas automatizadas del backend

| Caso | Resultado esperado |
| --- | --- |
| CRUD de estudiantes | El registro devuelve 201, la consulta y edición 200, y la eliminación 204. Al consultar el registro eliminado se obtiene 404. Los cambios se comprueban con SQL. |
| Validación | Un correo externo o datos inválidos devuelven 400. Los registros duplicados devuelven 409. |
| Seis intentos incorrectos | Los primeros cinco intentos devuelven 401. El sexto y cualquier intento durante el bloqueo devuelven 423, incluso con la contraseña correcta. Se permite ingresar después del vencimiento. |
| Sesión única | Un nuevo acceso devuelve 200 y la sesión anterior recibe 401. El cierre de sesión invalida la sesión actual. |
| Roles y notas | El estudiante no puede administrar registros ni modificar notas. El docente solo puede calificar sus cursos, con notas de 0 a 20. |
| Docentes, cursos y matrículas | Se comprueba el registro, la matrícula, los permisos y las restricciones entre tablas relacionadas. |
| Registro y recuperación de cuenta | Se exige verificar el correo antes de ingresar. El enlace se utiliza una sola vez. Recuperar la contraseña invalida la sesión anterior y se guarda la contraseña mediante BCrypt. |
| Ficha existente | La cuenta se vincula con la ficha registrada sin duplicarla ni cambiar sus datos. |
| CSRF y CORS | Las solicitudes de escritura sin token CSRF devuelven 403. Se rechazan los orígenes no autorizados y se aceptan los permitidos con credenciales. |
| WebAuthn inválido | Se rechaza el registro sin sesión, las respuestas falsas y la reutilización de un desafío. |
| WebAuthn con firma válida | Se comprueba el registro de la credencial, la firma, la nueva sesión y el contador. No se permite repetir el desafío. |

## Problemas encontrados y soluciones

| Problema | Solución aplicada |
| --- | --- |
| El proyecto anterior utilizaba MySQL y JWT. | Se cambió a PostgreSQL y sesiones HTTP para cumplir los requisitos de la práctica, manteniendo las funciones de acceso institucional. |
| El navegador rechazaba las solicitudes desde el puerto de prueba 5185. | Se configuraron los orígenes permitidos mediante CORS. En la versión local se utiliza `http://localhost:5173` y en producción el origen HTTPS de GitHub Pages. |
| Otro servicio respondía en el puerto habitual de localhost (IPv4 e IPv6). | Se utilizó un puerto separado para probar la aplicación sin afectar el otro servicio. |
| Windows mantenía abierto el archivo JAR e impedía compilarlo nuevamente. | Se detuvo el proceso de prueba que utilizaba el archivo y se volvió a ejecutar Maven. |
| El token CSRF podía dejar de ser válido al vencer la sesión. | Se obtiene un token antes de cada solicitud que modifica datos. No se repiten automáticamente las operaciones de escritura. |
| Se necesitaba comprobar el acceso biométrico en el servidor, no solo mostrar una confirmación en pantalla. | Se utilizó WebAuthn para verificar el origen, RP ID, desafío, firma e identidad del usuario. No se acepta un simple valor booleano como prueba. |
| El archivo de dependencias creado con npm 11.6 no incluía dos paquetes opcionales requeridos por npm 11.19 en Linux. | Se generó nuevamente el lockfile con la versión utilizada en GitHub Actions y se mantuvo `npm ci` para instalar las dependencias. |

## Pruebas manuales

Estos pasos permiten repetir las pruebas en un entorno local con datos ficticios.

1. Ejecutar el proyecto siguiendo las indicaciones del README e iniciar sesión como administrador de demostración.
2. Importar `Orbita-Campus.postman_collection.json` en Postman. Revisar la variable `baseUrl` y ejecutar la colección en la base local. La colección registra y elimina únicamente su propio estudiante de prueba. Para consultar los cambios en PostgreSQL se pueden utilizar las siguientes instrucciones SQL:

```sql
SELECT id,codigo,nombre,correo,carrera FROM estudiantes ORDER BY id;
SELECT u.correo,u.rol,u.verificado,u.version FROM usuarios u;
SELECT correo,intentos,vence FROM fallos_acceso;
SELECT c.codigo,e.nombre,m.nota FROM matriculas m
JOIN cursos c ON c.id=m.curso_id JOIN estudiantes e ON e.id=m.estudiante_id;
```

3. Registrar un estudiante desde React, buscarlo por nombre, editar sus datos y eliminarlo. Consultar PostgreSQL después de cada operación.
4. Iniciar sesión como docente, ingresar a Mis cursos y registrar una nota de 0 a 20. Luego iniciar sesión como estudiante y comprobar que solo puede consultar sus propias notas.
5. Con el rol estudiante, intentar abrir `#estudiantes`. Debe aparecer un mensaje de acceso no autorizado. Una consulta directa a ese endpoint debe devolver 403.
6. En una cuenta demo, realizar seis intentos incorrectos y comprobar que el acceso queda bloqueado durante 10 minutos, incluso con la contraseña correcta. Abrir otra sesión del navegador no elimina el bloqueo.
7. Utilizar dos perfiles del navegador para iniciar sesión con una misma cuenta. El segundo acceso debe invalidar el primero, que recibirá 401 al realizar otra solicitud.
8. Dejar la aplicación sin interacción durante 10 minutos. Comprobar el contador y el regreso a la pantalla de acceso. Repetir la prueba interactuando antes de que termine el contador para verificar que se reinicia.
9. En Mi cuenta, confirmar la contraseña y activar Windows Hello. Completar la verificación en el dispositivo, cerrar sesión y volver a ingresar con el correo y el botón biométrico. Cancelar la ventana no debe iniciar sesión.
10. Registrar una cuenta y utilizar el buzón local Mailpit (`http://localhost:8025`) para comprobar la confirmación de correo y la recuperación de contraseña. La configuración local de Compose no envía correos reales.

## Entrega y despliegue

Para comprobar la publicación del sistema se deben revisar las ejecuciones de GitHub Actions y la dirección de la aplicación. Además de cargar la pantalla de acceso, es necesario comprobar la comunicación con el backend, PostgreSQL y el servicio de correo.

En el registro original de estas pruebas no se había realizado la entrega en Classroom.
