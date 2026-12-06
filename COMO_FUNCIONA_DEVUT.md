# DEVUT — Cómo funciona el proyecto (estado actual)

> **Directorio de eventos DEVUT** · paquete `com.devut` · **Spring Boot 3.4.1** · **Java 21** · **Maven** · **Thymeleaf + JPA/Hibernate**
> Documento actualizado el **5 de diciembre de 2026** tras releer el código actual (`src/main`, `src/test`, `pom.xml`, `application.properties`, migraciones V2–V6, plantillas y `app.js`) y consultar **Neon PostgreSQL en solo lectura**.
> **No contiene secretos, contraseñas, hosts, datos personales ni hashes.** Las cifras de rendimiento son de una máquina local y no representan producción.

---

## 1. En una frase

**DEVUT es una aplicación web Spring Boot 3 con Thymeleaf y JPA/Hibernate** para publicar eventos, guardarlos, comentarlos y compartir experiencias con hasta 10 imágenes. Usa **sesión + JWT (HS256)**, **Spring Security con CSRF**, **registro con código de verificación por email**, **Cloudinary o disco local** para medios y **Flyway** sobre PostgreSQL/Neon. En local puede arrancar con H2.

**Estado verificado:** `mvn clean compile` **compila** con JDK 21 y el `pom` actual (`java.version=21`). `mvn test` ejecuta **28 tests y los 28 pasan**. La base Neon real tiene **6 migraciones aplicadas**, incluida **V6** (columnas en español).

También se hizo un **smoke test local con H2** (jar fuera del proyecto, sin Neon): login JWT, creación de 12 experiencias, paginación **10 + 2**, formulario de login con `_csrf` y acceso a `/admin` con sesión. La API `GET /api/experiences` devolvió **401 sin autenticación** (ver limitaciones).

---

## 2. Qué hace la aplicación

### Roles

| Rol | Qué puede hacer |
|---|---|
| **Visitante** | Ver páginas públicas, eventos, detalle, experiencias y registrarse. |
| **USER** | Iniciar sesión, editar nombre/apellido, guardar/quitar eventos, comentar y borrar sus comentarios, publicar y borrar sus experiencias, ver `/dashboard`. |
| **ADMIN** | Todo lo anterior y entrar a `/admin` (protegido con `ROLE_ADMIN`). La gestión de eventos del admin es hoy **solo visual**: `POST /admin/events` no guarda nada. |

El rol vive en `users.rol` (`USER`/`ADMIN`). No hay administrador hardcodeado: la cuenta se crea o actualiza con `AdminAccountInitializer` a partir de variables `ADMIN_*`.

### Recorridos reales

1. **Público:** `/` y `/login` → `/home` → `/events` → `/event/{id}` → `/experiencias`.
2. **Registro:** `/register` → se guarda una solicitud pendiente → llega un código de 6 dígitos → `/verify-email` → se crea el `User` → `/login`.
3. **Sesión:** `POST /login` guarda `userEmail`, `displayName` e `isAdmin` en `HttpSession`. La autorización real sale de la base de datos, no del flag de sesión.
4. **API JWT:** `POST /api/auth/login` devuelve un token Bearer. El filtro lo valida y comprueba que `uid` y `rol` sigan coincidiendo con la base.
5. **Experiencias:** `/experiencias` muestra las **10 más recientes**; el botón “Cargar más experiencias” pide páginas de 10 a `GET /api/experiences`. Publicar admite texto + hasta 10 imágenes.
6. **Eventos guardados:** `POST/DELETE /api/events/{id}/registration` guarda o quita un evento en `user_events`.
7. **Comentarios:** `POST/DELETE /api/events/{id}/comments` crea y borra comentarios propios.

---

## 3. Tecnologías y build

| Tecnología | Versión / uso |
|---|---|
| Java | **21** (`pom.xml`: `java.version=21`). |
| Spring Boot | **3.4.1** (Tomcat embebido, puerto 8080 por defecto). |
| Maven | Build y empaquetado. |
| `spring-boot-starter-web` | MVC, REST, Tomcat. |
| `spring-boot-starter-thymeleaf` | Vistas HTML; caché desactivada en desarrollo. |
| `spring-boot-starter-data-jpa` | Hibernate, repositorios, `@EntityGraph`, `@Transactional`. |
| `spring-boot-starter-security` | `SecurityFilterChain`, CSRF, roles. |
| `spring-security-crypto` | `BCryptPasswordEncoder`. |
| `spring-security-oauth2-jose` | JWT HS256 con Nimbus. |
| `spring-boot-starter-mail` | Envío del código de verificación. |
| `spring-boot-starter-validation` | `@Valid`, `@Email`, `@NotBlank`. |
| Flyway | `flyway-core` + `flyway-database-postgresql`; migraciones **V2–V6**. |
| `spring-dotenv` | Carga `.env` en desarrollo. |
| Cloudinary | `cloudinary-http44` 1.39.0. |
| H2 / PostgreSQL / SQL Server | H2 por defecto; PostgreSQL/Neon vía `DB_URL`; driver SQL Server incluido. |
| `spring-boot-starter-test` | JUnit 5, Mockito, MockMvc. |

### Build actual (verificado)

```powershell
mvn clean compile   # OK con Maven sobre JDK 21
mvn test            # 28 tests, 0 fallos
```

- El `pom` ya declara **Java 21**; el fallo anterior `release version 25 not supported` quedó resuelto.
- Ya **no** existe el `POST /register` duplicado ni la llamada a `authService.register(...)`: el registro está solo en `RegistrationController`.
- El jar se compiló y ejecutó con **JDK 21** en este entorno.

---

## 4. Seguridad: Spring Security + JWT + CSRF

### `SecurityConfig`

- `BCryptPasswordEncoder` como `PasswordEncoder`.
- `AuthenticationManager` desde `AuthenticationConfiguration`.
- `SeguridadFiltro` registrado en la cadena y desactivado como filtro de contenedor para no ejecutarse dos veces.
- `SecurityFilterChain` con CSRF, autorización, manejadores de 401/403, `formLogin` y `httpBasic` desactivados.

### CSRF

- Repositorio: `CookieCsrfTokenRepository.withHttpOnlyFalse()` (cookie `XSRF-TOKEN`).
- Se **ignora** CSRF en:
  - `POST /api/auth/login`
  - `POST /register`
  - `POST /verify-email`
  - `POST /verify-email/resend`
  - cualquier petición con cabecera `Authorization: Bearer ...`
- El resto de `POST`/`DELETE` sí requiere token: `/login`, `/profile`, `/api/experiences`, `/api/events/**`, `/admin/events`.
- En el frontend, `app.js` lee la cookie `XSRF-TOKEN` y envía `X-XSRF-TOKEN` en métodos no seguros. Los formularios Thymeleaf con `th:action` reciben el campo `_csrf` que añade Spring Security.
- `RegistrationController` usa además su **propio token de sesión** (`registrationCsrf`) validado con `MessageDigest.isEqual`.

### Autorización

| Ruta | Regla |
|---|---|
| `/`, `/login`, `/register`, `/verify-email`, `/verify-email/resend`, `/home`, `/events`, `/event/**`, `/experiencias`, `/api/auth/login`, estáticos | `permitAll` |
| `/admin`, `/admin/**` | `hasRole("ADMIN")` |
| `/dashboard`, `/profile`, `/api/**` | `authenticated` |
| Cualquier otra | `permitAll` |

- Sin autenticación: en `/api/**` devuelve **401 JSON**; fuera de `/api/**` redirige a `/login`.
- Sin permiso: en `/api/**` devuelve **403 JSON**; fuera de `/api/**` devuelve 403.
- `session.isAdmin` **no** concede `ROLE_ADMIN`. Un usuario normal con ese flag falsificado sigue sin poder entrar a `/admin` (hay test).

### `SeguridadFiltro`

- Si llega `Authorization: Bearer <token>`: valida el JWT, carga el usuario por `subject` (email), comprueba que `uid` y `rol` coincidan con la base y autentica.
- Si el token es inválido, limpia el `SecurityContext`.
- Si **no** hay cabecera Bearer, autentica desde la sesión (`userEmail`).
- No usa el flag `isAdmin` de sesión para construir autoridades.

### `JwtService`

- Secreto: `app.jwt.secret=${JWT_SECRET:}`. Debe tener **≥32 bytes** o la aplicación falla al arrancar.
- Expiración: `JWT_EXPIRATION_MINUTES`, por defecto **60 minutos**.
- Algoritmo **HS256**, emisor **`DevUT`**.
- Claims: `sub` (email), `rol`, `uid`, `iat`, `exp`.
- El login JWT (`POST /api/auth/login`) no crea sesión; el login web (`POST /login`) sí.

### Limitaciones de seguridad observables

- `GET /logout` cambia estado (invalida sesión) y no pasa por CSRF.
- No hay limitación de intentos de login; solo hay límite en registro.
- El límite de registro es **por instancia** (memoria), no compartido entre réplicas.

---

## 5. Registro con verificación de email

El registro **no crea el usuario directamente**. Crea una `PendingRegistration`, envía un código y solo crea el `User` cuando el código es correcto.

### Flujo

| Paso | Detalle |
|---|---|
| `GET /register` | Muestra el formulario y un token CSRF propio de registro. |
| `POST /register` | Valida CSRF, aplica `RegistrationRateLimiter`, valida datos y llama a `verification.begin(...)`. Guarda `registrationChallenge` y `registrationEmail` en sesión y redirige a `/verify-email`. |
| `GET /verify-email` | Exige que exista un challenge en sesión; muestra el email y el formulario del código. |
| `POST /verify-email` | Valida CSRF y el código; si es correcto invalida la sesión y redirige a `/login` con mensaje de éxito. |
| `POST /verify-email/resend` | Valida CSRF, aplica el limitador y reenvía un código nuevo; el anterior deja de servir. |

### `RegistrationVerificationService`

- `begin`: normaliza el email, valida nombre/apellidos/contraseña con `AuthService.validateRegistration`, bloquea la solicitud por email (`PESSIMISTIC_WRITE`), comprueba límites y envía.
- Límites por email: **1 minuto** entre envíos, ventana de **1 hora**, máximo **5 envíos**.
- Código: **6 dígitos** generados con `SecureRandom`; se guarda **BCrypt**, no en claro.
- Vigencia: **10 minutos**. Máximo **5 intentos**. Un reenvío invalida el código anterior.
- Si el envío de correo falla, la transacción hace rollback: no queda solicitud pendiente ni usuario.
- `verify`: bloquea por challenge, comprueba expiración, intentos, formato `[0-9]{6}` y BCrypt; después crea la cuenta y borra la solicitud.

### `EmailPolicy`

- Normaliza a minúsculas y sin espacios; límite de 254 caracteres; valida dominio, `@`, tamaño de la parte local y formato con `InternetAddress`.
- Rechaza correos temporales usando `email/disposable-domains.txt` y sus subdominios.
- No restringe a una lista cerrada: Gmail, Outlook, Hotmail, institucionales y empresas son válidos si cumplen el formato.

### `VerificationMailSender`

- Usa `JavaMailSender`, `app.mail.from` y `app.mail.enabled`.
- Si `MAIL_ENABLED=false`, falta `MAIL_FROM` o no hay `JavaMailSender`, lanza `IllegalStateException("Email delivery is not configured")` y **no envía**.
- Asunto: “Confirma tu correo en DEVUT”. El texto incluye el código, su vigencia de 10 minutos y que es de un solo uso.
- **En este entorno no hay variables `MAIL_*` en `.env` y `MAIL_ENABLED` vale `false` por defecto.** Por eso el registro web completo no se puede probar de extremo a extremo sin configurar SMTP. Los tests usan `@MockBean VerificationMailSender`.

### Otros componentes

- `RegistrationRateLimiter`: ventana de 1 hora, máximo **10 solicitudes por IP**, hasta 10 000 IPs en memoria. Es por instancia.
- `PendingRegistrationCleanup`: tarea horaria que borra solicitudes vencidas hace más de 24 horas.
- `PendingRegistration`: tabla `pending_registrations`, clave primaria `correo`, `desafio` único, hashes BCrypt, fechas `Instant`, contadores `envios`/`intentos`.

---

## 6. Autenticación, cuentas y perfil

### `AuthService`

- `authenticate`: valida usuario/contraseña, normaliza el email a minúsculas y compara con BCrypt. Devuelve si el rol es `ADMIN`, el nombre visible y un error legible.
- `afterPropertiesSet`: si encuentra contraseñas antiguas que no son BCrypt, las re-codifica.
- `validateRegistration`: nombres ≤255, contraseña UTF-8 ≤72 bytes, mínimo 8 caracteres con mayúscula, número y símbolo, contraseñas repetidas iguales, email válido y no duplicado.
- `createVerifiedAccount`: crea el usuario con rol `USER` y contraseña ya cifrada; solo se llama tras verificar el código.
- `updateProfile`: actualiza nombre y apellido, pero **no permite cambiar el email** desde el perfil. El email requiere otro flujo de verificación.
- No hay `emailVerified` persistido: las cuentas existentes no se consideran verificadas retroactivamente y el login no comprueba ese estado.

### `AdminAccountInitializer`

- Si **todas** las variables `ADMIN_*` están vacías, no hace nada.
- Si falta `ADMIN_FIRST_NAME`, `ADMIN_LAST_NAME` o `ADMIN_EMAIL`, lanza error.
- Si el usuario no existe y falta `ADMIN_INITIAL_PASSWORD`, lanza error.
- Si el usuario ya existe, actualiza nombre/apellidos/email y fuerza rol `ADMIN`, pero **preserva su contraseña**.
- En el `.env` actual hay `ADMIN_FIRST_NAME`, `ADMIN_LAST_NAME` y `ADMIN_EMAIL`, pero **no** `ADMIN_INITIAL_PASSWORD`. Como el administrador ya existe en Neon, el arranque funciona; en una base vacía habría que definir esa contraseña.

---

## 7. Base de datos, Flyway y Neon

### Configuración (`application.properties`)

```properties
spring.datasource.url=${DB_URL:jdbc:h2:mem:devut;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE}
spring.datasource.username=${DB_USERNAME:sa}
spring.datasource.password=${DB_PASSWORD:}
spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=true
spring.flyway.baseline-on-migrate=true
spring.flyway.baseline-version=1
spring.flyway.url=${DB_URL_UNPOOLED:${DB_URL:...H2...}}
spring.thymeleaf.cache=false
server.port=8080
spring.servlet.multipart.max-file-size=5MB
spring.servlet.multipart.max-request-size=51MB
app.media.upload-dir=${MEDIA_UPLOAD_DIR:uploads/experiences}
app.jwt.secret=${JWT_SECRET:}
app.jwt.expiration-minutes=${JWT_EXPIRATION_MINUTES:60}
app.mail.enabled=${MAIL_ENABLED:false}
```

- `DB_URL` es la conexión de la aplicación (en Neon, la pooled).
- `DB_URL_UNPOOLED` se usa para Flyway (conexión directa).
- `ddl-auto=update` convive con Flyway; Hibernate completa o ajusta el esquema.
- `show-sql=true` está activo por defecto. Es cómodo en desarrollo, pero **duplica la latencia de lectura** (ver sección 11).
- Para H2 local hay que desactivar Flyway (`SPRING_FLYWAY_ENABLED=false`), porque las migraciones V3/V4/V6 no pueden crear un esquema desde cero.

### `.env` actual (12 claves, sin valores)

`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`, `CLOUDINARY_URL`, `DB_URL_UNPOOLED`, `ADMIN_FIRST_NAME`, `ADMIN_LAST_NAME`, `ADMIN_EMAIL`, `JWT_SECRET`. `JWT_SECRET` tiene 64 caracteres. El código lee las tres claves individuales de Cloudinary; **`CLOUDINARY_URL` no se usa directamente**. **No hay `MEDIA_UPLOAD_DIR`, `MAIL_*`, `JWT_EXPIRATION_MINUTES` ni `ADMIN_INITIAL_PASSWORD`.**

### Migraciones (`src/main/resources/db/migration`)

| Versión | Contenido | Aplicada en Neon (UTC) |
|---|---|---|
| **V2** | Crea `experience_images` y su índice `idx_experience_images_experience_order (experiencia_id, orden)`. | 2026-12-04 08:49:01 |
| **V3** | Añade `users.is_admin` (booleano). | 2026-12-05 00:18:35 |
| **V4** | Crea `users.role`, rellena desde `is_admin`, aplica `NOT NULL`, `CHECK (role IN ('USER','ADMIN'))` y elimina `is_admin`. | 2026-12-05 00:38:19 |
| **V5** | Crea `pending_registrations`. | 2026-12-05 04:16:22 |
| **V6** | **Traduce las columnas al español** en `users`, `events`, `experiences`, `experience_images`, `event_comments`, `user_events` y `pending_registrations`. | **2026-12-05 23:10:18** |

**Limitación importante:** las migraciones **no arrancan una base vacía**. `V3` hace `ALTER TABLE users` cuando `users` aún no existe (la crea Hibernate), `V4` no es idempotente y `V6` supone que todas las tablas y columnas anteriores existen. En Neon el historial ya existía y por eso funciona. Para H2 local o una base nueva: usar `SPRING_FLYWAY_ENABLED=false` y dejar que Hibernate cree el esquema, o escribir una migración base real.

### Estado real de Neon (verificado en solo lectura)

Consulta directa con `psql` en modo `READ ONLY` el **5 dic 2026 a las 23:57 UTC** sobre la base `DevUT`. **No se ejecutó ninguna escritura.**

**`flyway_schema_history`: 6 registros, todos `success = t`.**

| # | Versión | Descripción | Aplicada (UTC) |
|---:|---:|---|---|
| 1 | 1 | `<< Flyway Baseline >>` | 2026-12-04 08:48:58 |
| 2 | 2 | create experience images | 2026-12-04 08:49:01 |
| 3 | 3 | add admin role to users | 2026-12-05 00:18:35 |
| 4 | 4 | replace is admin with role | 2026-12-05 00:38:19 |
| 5 | 5 | pending email verification | 2026-12-05 04:16:22 |
| 6 | **6** | **traducir columnas al espanol** | **2026-12-05 23:10:18** |

**Filas actuales:**

| Tabla | Filas |
|---|---:|
| `events` | 4 |
| `users` | 2 (1 `ADMIN`, 1 `USER`) |
| `experiences` | 1 |
| `experience_images` | 0 |
| `event_comments` | 0 |
| `user_events` | 0 |
| `pending_registrations` | 0 |
| `flyway_schema_history` | 6 |

**V6 está aplicada** y las columnas reales están en español. El esquema exacto, columna por columna, está en la sección 8.

---

## 8. Modelo de datos actual (snapshot exacto)

**7 entidades JPA · 8 tablas** en `public` (incluida `flyway_schema_history`). Tipos, longitudes y nulabilidad tomados de `information_schema` en Neon el 5 dic 2026. Todos los `id` son `bigint` con identidad (`GENERATED BY DEFAULT AS IDENTITY`).

### `users`

| Columna | Tipo | Nulo | Restricción |
|---|---|---|---|
| `id` | `bigint` | NO | PK `users_pkey` |
| `correo` | `varchar(255)` | NO | UK `uk6dotkott2kjsp8vw4d0m25fb7` |
| `nombre` | `varchar(255)` | NO | |
| `apellido` | `varchar(255)` | NO | |
| `contrasena` | `varchar(255)` | NO | |
| `rol` | `varchar(16)` | NO | CHECK `users_role_check` (`USER`/`ADMIN`) |

> La posición ordinal salta de `contrasena` (5) a `rol` (7): el hueco 6 es `is_admin`, eliminada por V4.

### `events`

| Columna | Tipo | Nulo |
|---|---|---|
| `id` | `bigint` | NO (PK) |
| `titulo` | `varchar(255)` | SÍ |
| `categoria` | `varchar(255)` | SÍ |
| `fecha` | `varchar(255)` | SÍ |
| `hora` | `varchar(255)` | SÍ |
| `lugar` | `varchar(255)` | SÍ |
| `descripcion` | `varchar(2000)` | SÍ |
| `acento` | `varchar(255)` | SÍ |
| `url_imagen` | `varchar(255)` | SÍ |

### `event_comments`

| Columna | Tipo | Nulo | Restricción |
|---|---|---|---|
| `id` | `bigint` | NO | PK `event_comments_pkey` |
| `autor` | `varchar(255)` | SÍ | |
| `contenido` | `varchar(2000)` | SÍ | |
| `creado_en` | `timestamp` (sin zona) | SÍ | |
| `evento_id` | `bigint` | SÍ | **sin FK** |
| `usuario_id` | `bigint` | SÍ | FK `fkpk2e2p2xoj94r43co8b06xato` → `users(id)` |

### `experiences`

| Columna | Tipo | Nulo | Restricción |
|---|---|---|---|
| `id` | `bigint` | NO | PK `experiences_pkey` |
| `autor` | `varchar(255)` | SÍ | |
| `contenido` | `varchar(4000)` | SÍ | |
| `creado_en` | `timestamp` (sin zona) | SÍ | |
| `url_imagen` | `varchar(255)` | SÍ | legado |
| `usuario_id` | `bigint` | SÍ | FK `fka4ya8v26d937nuq7jcddsb18e` → `users(id)` |
| `tipo_media` | `varchar(255)` | SÍ | |
| `clave_almacenamiento` | `varchar(255)` | SÍ | |

### `experience_images`

| Columna | Tipo | Nulo | Restricción |
|---|---|---|---|
| `id` | `bigint` | NO | PK `experience_images_pkey` |
| `url_imagen` | `text` | NO | |
| `tipo_media` | `varchar(255)` | SÍ | |
| `orden` | `integer` | NO | |
| `clave_almacenamiento` | `varchar(255)` | SÍ | |
| `experiencia_id` | `bigint` | NO | FK `fkqvbnucnylrs0uda3va4hsmcq6` → `experiences(id)` |

Índice: `idx_experience_images_experience_order (experiencia_id, orden)`.

### `user_events`

| Columna | Tipo | Nulo | Restricción |
|---|---|---|---|
| `id` | `bigint` | NO | PK `user_events_pkey` |
| `guardado_en` | `timestamp` (sin zona) | NO | |
| `evento_id` | `bigint` | NO | FK `fkqh8jukuil4jkihri1o262hik7` → `events(id)` |
| `usuario_id` | `bigint` | NO | FK `fkg3rv1yxrs56ohyn30rlt7vum7` → `users(id)` |

Restricción: **UNIQUE `uk80kr3p4p52i34u1mi2cc5lhcl` (`usuario_id`, `evento_id`)**.

### `pending_registrations`

| Columna | Tipo | Nulo | Restricción |
|---|---|---|---|
| `correo` | `varchar(254)` | NO | PK `pending_registrations_pkey` |
| `desafio` | `varchar(36)` | NO | UK `pending_registrations_challenge_key` |
| `nombre` | `varchar(255)` | NO | |
| `apellido` | `varchar(255)` | NO | |
| `hash_contrasena` | `varchar(60)` | NO | |
| `hash_codigo` | `varchar(60)` | NO | |
| `expira_en` | `timestamptz` | NO | |
| `enviado_en` | `timestamptz` | NO | |
| `inicio_ventana` | `timestamptz` | NO | |
| `envios` | `integer` | NO | |
| `intentos` | `integer` | NO | |

### Notas de discrepancias

- `experiences.url_imagen` es `varchar(255)` en la base **aunque la entidad declare `TEXT`**; Hibernate no la migró con `ddl-auto=update`. Las imágenes nuevas usan `experience_images.url_imagen` (`text NOT NULL`).
- `event_comments.evento_id` **no** tiene FK; `usuario_id` sí.
- `pending_registrations` usa `timestamp with time zone`; el resto de `creado_en`/`guardado_en` usa `timestamp without time zone`.
- Los nombres de restricciones no cambiaron con V6 (UK de `users.correo`: `uk6dotkott2kjsp8vw4d0m25fb7`; UK de `user_events`: `uk80kr3p4p52i34u1mi2cc5lhcl`).

---

## 9. Páginas y API

### `PageController` (MVC)

| Método y ruta | Qué hace |
|---|---|
| `GET /`, `GET /login` | Muestra `auth.html`. |
| `POST /login` | Autentica con `AuthService`, guarda sesión y redirige a `/admin` o `/home`. |
| `GET /home` | Inicio con eventos. |
| `GET /events` | Lista de eventos. |
| `GET /event/{id}` | Detalle + comentarios + si el usuario lo tiene guardado. |
| `GET /experiencias` | Primeras **10** experiencias + datos de paginación. |
| `GET /dashboard` | Perfil, experiencias propias y eventos guardados. |
| `POST /profile` | Actualiza nombre/apellido; no cambia email. |
| `POST /api/experiences` | Crea experiencia con texto y hasta 10 medios. |
| `DELETE /api/experiences/{id}` | Borra una experiencia propia. |
| `POST/DELETE /api/events/{id}/registration` | Guarda/quita un evento. |
| `POST/DELETE /api/events/{id}/comments` | Crea/borra comentarios propios. |
| `GET /logout` | Invalida la sesión. |
| `GET /admin` | Panel de administración (rol `ADMIN`). |
| `POST /admin/events` | **No-op**: redirige sin guardar. |

### `ExperienceController` (API JSON)

`GET /api/experiences?page=0&size=10`

- **Requiere autenticación** (está bajo `/api/**`), a diferencia de la página pública `/experiencias`.
- `page` por defecto 0; `size` por defecto 10; válido entre 1 y 30.
- Devuelve `content`, `currentPage`, `totalPages`, `totalElements` y `hasNext`.
- Cada elemento incluye `id`, `author`, `content`, `images` (`imageUrl`, `mediaType`), `createdAt` y `canDelete`.
- `size` fuera de rango o `page` negativo → **400**.

### `RegistrationController`

`GET/POST /register`, `GET/POST /verify-email`, `POST /verify-email/resend`.

### `AuthApiController`

`POST /api/auth/login` con JSON `{ "correo": "...", "password": "..." }`; devuelve `token`, `tipo`, `expiraEnSegundos`, `correo` y `rol`. Email inválido → 400; credenciales incorrectas → 401.

---

## 10. Experiencias, imágenes y frontend

### Creación

`POST /api/experiences` acepta:

- `content` (obligatorio, no vacío).
- `media` como lista de `MultipartFile` (opcional).

Reglas:

- Máximo **10 archivos** por publicación.
- Máximo **5 MB** por archivo; máximo de petición **51 MB**.
- Formatos permitidos: **JPG/JPEG, PNG, WEBP**.
- Se valida el **MIME declarado y los magic bytes**.
- Se guarda en **Cloudinary** si hay credenciales; si no, en disco (`uploads/experiences` o `MEDIA_UPLOAD_DIR`).
- Cada archivo se registra en `experience_images` con URL, tipo, clave de almacenamiento y posición.
- Si algo falla, se borran los archivos ya subidos y la transacción hace rollback.
- El borrado de una experiencia propia elimina también sus archivos.

### Paginación actual

- `/experiencias` renderiza en servidor solo la **primera página de 10**.
- El repositorio obtiene primero los **IDs** de la página y luego carga imágenes/autores solo de esos IDs (`findExperienceIds` + `findWithImagesAndAuthorByIdIn`), evitando traer todas las filas.
- El botón “Cargar más experiencias” pide `page=1,2,...` a la API y añade las tarjetas.
- **Limitación verificada:** `/experiencias` es público, pero `GET /api/experiences` exige autenticación. Un visitante anónimo ve las primeras 10 y el botón, pero al pulsarlo recibe **401**. Con sesión iniciada funciona (smoke test).
- La paginación es **por offset** (`page`/`size`). Si se publican elementos mientras se navega, puede haber duplicados u omisiones; no se ha medido ese caso.

### Galería

- Se muestran **5 imágenes** y un botón “Ver más (+N)”.
- Modal con navegación por teclado.
- `fragments.html` contiene `experienceGallery` y `experienceGalleryModal`.
- El formulario de publicación usa `multiple` y previsualización local.
- Aunque la plantilla tiene una rama para `video/`, la carga solo acepta imágenes: los videos no se aceptan.

---

## 11. Rendimiento y concurrencia (medido en local)

Los informes completos están en:

- **`EVALUACION_RENDIMIENTO_CONCURRENCIA.md`** — 25/50/100 usuarios, H2 y PostgreSQL 17.9 temporal, lectura/escritura, CPU/memoria.
- **`EVALUACION_DEVUT.md`** — evaluación funcional, recorridos y primera ronda de concurrencia.

> **Importante:** las mediciones se hicieron sobre una copia temporal **antes** de que el código actual incorporara la paginación de `/experiencias`. Las cifras de esa página describen el código anterior, no el actual. No se repitieron las cargas tras el cambio.

### Hallazgos principales

1. **Carrera en `EventRegistrationService.add` (sigue en el código).**
   - Hace “comprobar si existe” y luego “insertar”, sin capturar la violación de unicidad.
   - Con 100 peticiones simultáneas del **mismo usuario/evento**: **6–9 % HTTP 500** (`duplicate key ... uk80kr3p4p52i34u1mi2cc5lhcl`).
   - Con POST/DELETE alternados: **15,5–17,8 %** de 500.
   - También se reprodujo en **H2 (2 %)**: es lógica de aplicación, no un fallo de PostgreSQL.
   - La solución recomendada es `INSERT ... ON CONFLICT DO NOTHING` o capturar `DataIntegrityViolationException` y devolver idempotente; el `DELETE` también debería ser idempotente.

2. **Paginación.**
   - Antes: `/experiencias` pasaba de **350 req/s (135 ms)** con 0 publicaciones a **13 req/s (3.412 ms)** con 100, en modo dev; en jar, de **432 a 81 req/s**.
   - `/event/{id}` con 500 comentarios bajaba de **365 a 63 req/s**. Los comentarios **siguen sin paginar**.
   - El código actual ya pagina `/experiencias` (10 + “Cargar más”), pero **`/home`, `/events`, `/dashboard` y `/admin` siguen cargando todos los eventos** y el detalle sigue cargando todos los comentarios.
   - La paginación nueva se verificó con 12 experiencias: API página 0 = 10, página 1 = 2; HTML = 10 tarjetas + botón. No se volvió a medir throughput con carga.

3. **`spring.jpa.show-sql=true`** (valor por defecto) **duplica la latencia de lectura** con el jar: **386 → 194 req/s** y **251 → 498 ms** a 100 concurrentes. Recomendación: `false` por defecto y `spring.thymeleaf.cache=true` en producción.

4. **Login:** BCrypt limita a **≈36–38 logins/s** por instancia; a 100 concurrentes la latencia sube a ≈2,5 s por cola. No hay rate limiting de login.

5. **H2 vs PostgreSQL:** resultados de lectura y errores de concurrencia muy parecidos. El cuello de botella es la **CPU de la aplicación/renderizado**, no el motor SQL (PostgreSQL <1–8 % de un núcleo en lectura limpia).

6. **CPU/memoria:** con 100 concurrentes mixtos, la JVM usó ≈4–4,8 núcleos de 16 hilos, 360–506 MB de working set y ≈143 MB de heap sobre 200 MB. PostgreSQL temporal ≈290 MB y poco CPU.

**Límites de la evidencia:** una sola máquina, máximo 100 concurrentes, sin red real, sin Neon/Cloudinary/SMTP reales, sin k6/JMeter. No es una prueba de producción.

---

## 12. Pruebas

**28 tests, 0 fallos** (`mvn test`, verificado el 5 dic 2026).

| Clase | Tests | Cobertura principal |
|---|---:|---|
| `AuthServiceTests` | 6 | Login, admin persistido, validaciones, migración de contraseñas antiguas, no credenciales hardcodeadas. |
| `MediaStorageServiceTests` | 2 | Validación/almacenamiento de medios. |
| `AdminAccountInitializerTests` | 2 | Creación/actualización del administrador. |
| `ExperienceServiceTests` | 2 | Creación/borrado de experiencias. |
| `DevutApplicationTests` | 6 | Contexto, galería, JWT sin sesión, flag `isAdmin` falsificado, cambio de rol invalida JWT, login JWT inválido. |
| `RegistrationVerificationTests` | 6 | Cuenta solo tras código, expiración/intentos, reenvío, rollback si falla el correo, `EmailPolicy`, CSRF web, email no modificable. |
| `UserDetailsServiceImplTests` | 2 | Carga de usuarios y autoridades. |
| `VerificationMailSenderTests` | 2 | Configuración y contenido del correo. |

- Los tests usan H2 en memoria con **`spring.flyway.enabled=false`** y un `JWT_SECRET` de prueba.
- El envío de correo se simula con `@MockBean VerificationMailSender`.
- **Smoke test manual adicional** (no forma parte de `mvn test`): jar con H2, 12 experiencias, API 10 + 2, login de formulario con `_csrf`, `/admin` con sesión y 401 de la API para anónimos.
- **No** hay test automatizado de la carrera de `EventRegistrationService.add` ni de los límites de paginación; esos hallazgos vienen de las pruebas de carga.

---

## 13. Cómo ejecutar

### Con la configuración real (Neon + Cloudinary)

1. Crear `.env` con `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `DB_URL_UNPOOLED`, `JWT_SECRET` (≥32 bytes) y las claves de Cloudinary si se van a subir imágenes.
2. Opcional: `ADMIN_*` para crear/actualizar el administrador. Si la base está vacía, `ADMIN_INITIAL_PASSWORD` es obligatoria.
3. Ejecutar:

```powershell
mvn spring-boot:run
```

Abrir `http://localhost:8080`.

### Con H2 local (sin tocar Neon)

```powershell
$env:SPRING_FLYWAY_ENABLED="false"
$env:JWT_SECRET="una-clave-de-al-menos-32-bytes-para-desarrollo"
mvn spring-boot:run
```

- Hibernate crea el esquema (`ddl-auto=update`).
- Si no se configuran `ADMIN_*`, el inicializador no crea administrador.
- Para el registro hace falta SMTP; sin él, el flujo devuelve error y no crea cuenta.

### Jar empaquetado

```powershell
mvn clean package
java -jar target/devut-0.0.1-SNAPSHOT.jar
```

### SMTP para el registro

```properties
MAIL_ENABLED=true
MAIL_FROM=remitente@dominio-valido.com
MAIL_HOST=smtp.proveedor.com
MAIL_PORT=587
MAIL_USERNAME=...
MAIL_PASSWORD=...
MAIL_SMTP_AUTH=true
MAIL_STARTTLS=true
```

Sin esas variables, `MAIL_ENABLED` es `false` y el registro no puede completarse.

### Producción (recomendaciones, no aplicadas)

- `spring.jpa.show-sql=false`.
- `spring.thymeleaf.cache=true`.
- Dimensionar Hikari y considerar `open-in-view=false`.
- Corregir la carrera de asistencia y paginar comentarios/eventos.
- Usar un límite de registro compartido si hay varias réplicas.

---

## 14. Limitaciones y discrepancias honestas

1. **Flyway no crea una base desde cero**: V3/V4/V6 dependen del esquema previo. En Neon funciona porque el historial ya existía; en H2 local hay que desactivar Flyway.
2. **Registro E2E no verificado sin SMTP**: no hay `MAIL_*` en `.env`; los tests simulan el correo. No se afirma que el envío real funcione con un proveedor concreto.
3. **Neon solo se consultó en lectura**; no se probaron escrituras, pooling real ni latencia de red. Cloudinary y SMTP reales tampoco se probaron.
4. **La gestión de eventos del admin no persiste**: `POST /admin/events` es un no-op y no hay crear/editar/borrar eventos.
5. **Carrera de asistencia**: doble clic o dos pestañas pueden devolver HTTP 500 aunque el guardado se haya completado (o no). Sigue sin corregir.
6. **Paginación parcial**: experiencias sí; comentarios, `/home`, `/events`, `/dashboard` y `/admin` no.
7. **“Cargar más” falla para visitantes anónimos**: `/experiencias` es público, pero `GET /api/experiences` está bajo `/api/**` y exige autenticación (401 verificado). Con sesión funciona.
8. **`GET /logout`** no está protegido por CSRF.
9. **No hay rate limiting de login**; el de registro es por instancia.
10. **El email no se puede cambiar** desde el perfil; no hay flujo de verificación para cambio de email.
11. **No hay `emailVerified` persistido**: las cuentas antiguas no se verifican retroactivamente.
12. **`experiences.url_imagen`** es legado (`varchar(255)`), mientras las imágenes nuevas usan `experience_images` (TEXT).
13. **El README está desactualizado** en varios puntos: menciona `admin/123456`, `ddl-auto=none` y que no hay Flyway, cuando el código actual usa `ADMIN_*`, `ddl-auto=update` y Flyway V2–V6.
14. **Las cifras de rendimiento** son locales y anteriores a la paginación de experiencias; no deben presentarse como capacidad de producción.

---

## 15. Glosario breve

- **Spring Boot / Tomcat**: aplicación y servidor embebido.
- **Thymeleaf**: plantillas HTML del servidor.
- **JPA/Hibernate**: mapeo objeto-relacional.
- **Flyway**: control de versiones del esquema SQL.
- **BCrypt**: hash lento de contraseñas.
- **JWT HS256**: token firmado con secreto compartido.
- **CSRF**: protección contra peticiones cruzadas; cookie `XSRF-TOKEN` + cabecera/campo.
- **`ROLE_USER` / `ROLE_ADMIN`**: autoridades de Spring Security.
- **`PendingRegistration`**: solicitud temporal antes de crear la cuenta.
- **`experience_images`**: tabla de imágenes múltiples por experiencia.
- **`@EntityGraph`**: carga anticipada de relaciones para evitar N+1.
- **Neon**: PostgreSQL gestionado usado por la aplicación.

---

*Documento actualizado con el código y la base actuales. No contiene secretos. Versión visual: `COMO_FUNCIONA_DEVUT.html`. Informes: `EVALUACION_DEVUT.md` y `EVALUACION_RENDIMIENTO_CONCURRENCIA.md`.*
