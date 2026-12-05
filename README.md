# DEVUT

Aplicación web DEVUT migrada a Spring Boot 3, Spring MVC, Thymeleaf, Spring Data JPA y Hibernate.

## Ejecución local

La configuración predeterminada utiliza H2 en memoria para que la interfaz pueda ejecutarse sin Azure SQL:

```bash
mvn spring-boot:run
```

Abrir `http://localhost:8080`. Acceso administrativo de prueba: `admin` / `123456`.

## Azure SQL

Completar las variables de `.env.example`, cargar el archivo de variables en el entorno y configurar las propiedades SQL Server. Las migraciones de esquema están deshabilitadas (`ddl-auto=none`). No se crean tablas ni datos automáticamente.

## Registro con verificación de correo

Los registros nuevos requieren confirmar un código de 6 dígitos antes de crear la cuenta. Se admiten direcciones válidas de Gmail, Outlook, Hotmail, instituciones y empresas. El código vence en 10 minutos, admite 5 intentos y se puede reenviar después de 60 segundos, hasta 5 envíos por correo y hora. Cada reenvío invalida el código anterior. Hay un límite adicional de 10 solicitudes de envío por IP y hora por instancia; para varias réplicas se necesita un límite compartido en el proxy/gateway. La dirección se obtiene del cliente conectado, no de cabeceras proporcionadas por el navegador.

Las solicitudes pendientes se guardan en la base de datos con contraseña y código protegidos con hashes BCrypt. Una tarea horaria elimina solicitudes que llevan más de 24 horas vencidas. Las cuentas existentes conservan su acceso; no se consideran verificadas retroactivamente. El correo no se puede cambiar desde el formulario de perfil: ese cambio necesita otro proceso de verificación.

### Configurar el envío real

1. Crear o usar una cuenta de un proveedor SMTP (por ejemplo, Brevo) y validar el remitente según sus instrucciones.
2. Copiar `.env.example` a `.env`, archivo excluido de Git.
3. Completar `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD` (clave SMTP del proveedor) y `MAIL_FROM` (remitente autorizado). Activar `MAIL_ENABLED=true` y reiniciar la app.
4. Mantener `MAIL_SMTP_AUTH=true` y `MAIL_STARTTLS=true` para SMTP externo con STARTTLS en el puerto 587.

La configuración inicial mantiene el envío desactivado. Sin SMTP configurado, el registro muestra un error de envío y no crea la cuenta. No se muestran códigos en la web ni se imprimen en los logs. Las pruebas automatizadas usan un remitente simulado y no envían mensajes externos.

Para desarrollo local con H2, las migraciones previas V3/V4 requieren una tabla `users` preexistente. Se puede arrancar con `SPRING_FLYWAY_ENABLED=false` para que Hibernate genere el esquema en memoria. No usar este ajuste como sustituto de las migraciones en una base de datos persistente. La nueva tabla de solicitudes está definida en V5.

La versión actual de Spring Boot no puede leer clases compiladas para Java 25. Este flujo se verificó compilando y ejecutando con Java 21. Para conservar una configuración local distinta del POM se puede usar `mvn -Djava.version=21 clean test` con JDK 21 y `mvn -Djava.version=21 spring-boot:run`.

La autenticación JWT incorporada en el commit `e26df01` requiere `JWT_SECRET` con al menos 32 bytes. La plantilla `.env.example` incluye ese ajuste. Mantén una clave estable en tu entorno para que los tokens no se invaliden en cada reinicio.

### Correos temporales

Se incluye una copia local de la lista pública de https://github.com/disposable-email-domains/disposable-email-domains (CC0), consultada el 2026-12-04, en `src/main/resources/email/disposable-domains.txt`. Su licencia está junto al archivo. Se bloquean los dominios listados y sus subdominios; Gmail, Outlook y los dominios corporativos no se restringen a una lista cerrada. Debe actualizarse periódicamente y revisarse cualquier falso positivo. Ninguna lista garantiza detectar todos los correos temporales. El código comprueba acceso al buzón, no identidad legal ni permanencia futura de la cuenta.
