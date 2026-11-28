# Validación y recorrido de demostración

## Verificaciones ejecutadas el 28 de noviembre de 2026

- **Backend:** 11 pruebas JUnit de integración, sin fallos ni errores, utilizando PostgreSQL 18 en una base aislada. Las pruebas reconstruyen sus datos de demostración antes de cada caso.
- **Frontend:** 3 pruebas de validación institucional, normalización del buscador y coordinación de operaciones con reducer; las tres pasaron.
- **Construcción:** Maven generó el JAR ejecutable y Vite construyó los archivos de producción.
- **React en Chrome:** inicio administrativo; registro de `Andrés Evidencia`; búsqueda `andres`; cambio de carrera; confirmación y eliminación; comprobación del contador y del resultado vacío; cierre de sesión confirmado. Los datos de esa prueba se retiraron de la base local.
- **Colección Postman ejecutada con Newman 6.2.1:** 17 solicitudes HTTP (incluida la obtención de CSRF), 12 aserciones, 0 fallos. Incluye GET, alta, edición, eliminación, validación de correo externo y cierre de sesión contra el servidor Java local.
- **WebAuthn:** una prueba de software genera una clave EC P-256 real, registra una credencial con attestation `none`, firma un desafío de acceso y comprueba la sesión resultante, la invalidación de la anterior, la actualización del contador y el rechazo de la repetición del desafío. Otros casos rechazan respuestas falsas y altas sin sesión.

La prueba criptográfica usa un autenticador de software dentro de JUnit. **No se ha completado una verificación de huella/rostro con el hardware personal del usuario.** Ese último paso requiere su interacción en Windows Hello. El envío SMTP está simulado en JUnit: se comprueban los enlaces capturados y su consumo, sin enviar correo real a la universidad. La colección se ejecutó con Newman, el runner de colecciones Postman; no se ejecutó desde la interfaz gráfica de Postman.

El timeout de producción se fija en 10 minutos en `application.properties`. `GET /api/auth/ping` devolvió 600 segundos del contenedor real; la cookie fue HttpOnly y el contador superior se observó decrementando y reiniciándose con la interacción. **Se ejecutó la espera completa de 605 segundos sin solicitudes y el servidor rechazó la sesión con HTTP 401.** La comprobación biométrica física sigue pendiente de la interacción personal con Windows Hello.

La API HTTPS de Railway también pasó una verificación con cuenta administradora: cookie Secure/HttpOnly/SameSite=None, origen CORS de Pages, timeout de 600 segundos, invalidación de sesión anterior y CRUD completo con limpieza de los datos temporales.

## Casos automatizados del backend

| Caso | Resultado esperado |
| --- | --- |
| CRUD de estudiantes | POST 201, consulta/edición 200, DELETE 204, luego 404; cambios comprobados por SQL |
| Validación | Correo externo y campos inválidos: 400; duplicados: 409 |
| Seis intentos | Primeros cinco: 401; sexto: 423; clave correcta durante bloqueo: 423; acceso permitido después del vencimiento |
| Sesión única | Acceso nuevo: 200; sesión anterior: 401; logout invalida sesión |
| Roles y notas | Estudiante no administra ni modifica notas; docente modifica únicamente las de su curso; rango 0–20 |
| Docentes/cursos/matrículas | Alta, matrícula, permisos y restricciones referenciales |
| Flujos de cuenta | Registro no permite acceso antes de verificar; token de un solo uso; recuperación revoca la sesión anterior; hash BCrypt |
| Ficha existente | El registro crea la cuenta vinculada a la ficha administrativa, sin duplicar ni modificar sus datos |
| CSRF/CORS | Escritura sin CSRF: 403; origen ajeno rechazado; origen permitido con credenciales |
| WebAuthn inválido | Alta sin sesión y respuestas falsas rechazadas; desafío consumido no reutilizable |
| WebAuthn firmado | Registro, firma válida, nueva sesión y contador correctos; repetición rechazada |

## Problemas encontrados y solución

1. **Diferencia con el proyecto base:** usaba MySQL y JWT. Se adaptó la persistencia a PostgreSQL y la autenticación a sesiones HTTP, manteniendo el acceso institucional y los flujos de cuenta.
2. **Origen de desarrollo distinto:** el navegador rechazaba las solicitudes desde el puerto de prueba 5185. Se configuraron los orígenes explícitos de ese entorno. En la configuración distribuida el origen local es `http://localhost:5173`; en producción debe ser el origen HTTPS de Pages.
3. **IPv4 e IPv6 en localhost:** otro servicio local respondía en el puerto habitual. Se usó un puerto aislado para comprobar esta aplicación sin modificar el servicio existente.
4. **JAR bloqueado en Windows:** un proceso de prueba mantenía abierto el archivo durante el empaquetado. Se detuvo ese proceso y Maven volvió a empaquetar correctamente.
5. **Cookies y CSRF después del timeout:** cada mutación obtiene un token CSRF válido antes de enviarse; no se reintentan automáticamente operaciones de escritura.
6. **Biometría real frente a simulación de interfaz:** no se acepta un booleano del cliente como prueba de identidad. WebAuthn verifica criptográficamente origen, RP ID, desafío, firma y verificación de usuario.
7. **Dependencias opcionales en CI:** el lockfile generado con npm 11.6 no incluía dos paquetes opcionales que exigía npm 11.19 en Linux. Se regeneró desde una carpeta limpia con la versión del runner, conservando `npm ci` como instalación reproducible.

## Recorrido manual

1. Arrancar la instalación local del README e ingresar como administrador demo.
2. Importar `Orbita-Campus.postman_collection.json` en Postman. Revisar `baseUrl` y ejecutar la colección sobre la base local. La colección crea y elimina solamente su propio estudiante de prueba. Verificar en SQL:

```sql
SELECT id,codigo,nombre,correo,carrera FROM estudiantes ORDER BY id;
SELECT u.correo,u.rol,u.verificado,u.version FROM usuarios u;
SELECT correo,intentos,vence FROM fallos_acceso;
SELECT c.codigo,e.nombre,m.nota FROM matriculas m
JOIN cursos c ON c.id=m.curso_id JOIN estudiantes e ON e.id=m.estudiante_id;
```

3. Desde React, registrar un estudiante, buscarlo por nombre, editarlo y eliminarlo. Comprobar PostgreSQL después de cada operación. Usar datos ficticios.
4. Salir e ingresar como docente; abrir Mis cursos y registrar una nota entre 0 y 20. Ingresar como estudiante y comprobar que solo consulta sus notas.
5. Intentar acceder a `#estudiantes` con el rol estudiante: debe aparecer acceso no autorizado. Solicitar el endpoint directamente también debe dar 403.
6. Introducir seis veces una clave incorrecta en una cuenta demo. Verificar el bloqueo incluso con la clave correcta. Esperar 10 minutos. Una sesión de navegador nueva no evita el bloqueo de cuenta.
7. Abrir dos perfiles distintos de navegador e ingresar con la misma cuenta. El segundo acceso invalida al primero; al interactuar o consultar de nuevo, el primero debe recibir 401.
8. Sin pulsar, escribir, desplazar ni tocar durante 10 minutos, observar la cuenta regresiva y el retorno al acceso. Repetir interactuando antes del vencimiento para comprobar que reinicia.
9. En Mi cuenta, confirmar la contraseña y activar biometría. Completar personalmente el diálogo de Windows Hello. Cerrar sesión e ingresar con el correo y el botón biométrico. Cancelar el diálogo no debe iniciar sesión.
10. Registrar otra cuenta y abrir Mailpit local (`http://localhost:8025`) para verificar el correo y la recuperación. No se enviarán correos reales con la configuración local de Compose.

## Entrega y despliegue

El estado real del despliegue debe comprobarse en GitHub Actions y en la URL publicada. Un workflow creado o una página de login cargada no prueban por sí solos que Java, la base y el correo estén conectados. No se ha enviado esta actividad a Classroom desde esta sesión.
