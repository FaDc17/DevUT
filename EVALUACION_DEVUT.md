# Evaluación integral de DEVUT (DebUT) — funcional + recorridos + rendimiento

**Proyecto:** `Directorio de eventos DevUT`, `com.devut`, **Spring Boot 3.4.1**, **Java 25 (pom)**, Maven.
**Alcance cumplido:** inspección de arquitectura, **build**, **app local en instancia desechable**, funcionalidades, **recorridos**, **usuarios independientes**, **concurrencia**, **rendimiento**, límites de carga, hallazgos, recomendaciones.
**Restricciones respetadas:** no se modificó **ningún código funcional**; no se desplegó; no se alteraron **datos reales**; no servicios externos ni herramientas extra instaladas; temporales fuera del proyecto. **No se afirma nada no ejecutado. No se imprimen secretos.**

Fecha: 4 dic 2026. Evidencia: logs en `C:\Users\Fabian Dc\AppData\Local\Temp\opencode`, `mvn` outputs, `psql` solo lectura.

> **Nota de vigencia (5 dic 2026):** este informe describe el estado **evaluado** (pom Java 25, sin paginación de experiencias, `POST /register` duplicado). El repositorio actual ya usa **Java 21**, tiene **paginación** y eliminó el duplicado. Las cifras y hallazgos de este documento se conservan como evidencia histórica; el estado actual está en `COMO_FUNCIONA_DEVUT.md`.

---

## A. Análisis previo: ¿qué puedo hacer con las herramientas disponibles?

### Herramientas presentes (verificado `Get-Command`)
- `mvn` 3.9.15; **Maven JAVA_HOME = JDK 21.0.10**; `java` PATH = **JDK 24**. 
- `java`; **pom exige Java 25**. 
- `psql` 17 (PostgreSQL). **SQL Server `sqlcmd`.** 
- **Node.js + `npx`**. 
- **VS Code `code`.** 
- **In-app browser** (OpenCode) para inspección/servir; **sin app no sirve para E2E.** 
- PowerShell: `Invoke-WebRequest`, `Invoke-RestMethod`, `Start-Job`, `Measure`, `System.Net.Http.HttpClient`, `System.Net.CookieContainer`, `System.Drawing`. 
- `curl` **no disponible**. 

### NO disponibles (no se instala sin autorización)
**k6, JMeter, wrk, siege, ab, Gatling, Locust, Playwright, Selenium, Cypress, Pact, Postman/Newman.** No testing en nube. No servicios externos. 

### Capacidades dentro de restricciones
1. **Arquitectura**: leer todo `src`, `pom.xml`, `application.properties`, `README`, `db/migration`, `Security`, `API`, templates, `app.js`. 
2. **Build/test**: `mvn clean compile`, `mvn clean test`, `mvn dependency:tree`, **sin `spring-boot-starter-test` extra**. **`-Dmaven.compiler.release=21`** workaround. 
3. **App local**: `mvn spring-boot:run`. **H2 in-memoria** (`jdbc:h2:mem`, `MODE=PostgreSQL`, `DATABASE_TO_LOWER`); **no Neon real**; `DB_URL/DB_URL_UNPOOLED` OS override; `spring.flyway.enabled=false`; `MEDIA_UPLOAD_DIR` temp; **Cloudinary desactivado**; `MAIL_ENABLED=false`; `JWT_SECRET` local; `ADMIN_*` local; **`SERVER_PORT`**. 
4. **Recorridos**: `Invoke-RestMethod`/`Invoke-WebRequest`/`System.Net.Http`. **`POST /login` + CSRF**; **`POST /api/auth/login` + JWT Bearer**; multipart `POST /api/experiences`; `POST/DELETE registration`; `POST/DELETE comments`; `POST /profile`; `/logout`. 
5. **Usuarios independientes**: `JSESSIONID`+`XSRF-TOKEN`, **JWT Bearer**, anónimo. (Una cuenta local desechable; **no se puede crear 2º usuario sin SMTP**; registro real no se completa.) 
6. **Concurrencia**: `Start-Job` n=12. **No carga distribuida.** 
7. **Rendimiento**: `Stopwatch`. 
8. **BD**: `psql` **solo lectura** `default_transaction_read_only=on`. 
9. **Carga**: `mvn test` MockMvc + concurrencia manual + `Stopwatch`. **Hasta dónde llega**: sin k6/JMeter, una máquina, una instancia, H2; **no medir Neon/Cloudinary/producción**. Puedo generar **script temporal fuera del proyecto**, pero **no lo corro como prueba de app no arrancada**. 

### No posible aquí (honesto)
- **`mvn clean` sin JDK25** (release 25). 
- **App por defecto** con `.env` real **Neon + Cloudinary + admin real** **no se puede usar** sin riesgo de alterar datos; **no se hace.** 
- **Registro completo con email** sin **SMTP local/config**; no hay servicio externo. 
- **E2E UI completo** en navegador (no pude arrancar app por defecto); uso app local desechable + **`mvn test` MockMvc**. 
- **Carga masiva real** sin k6/JMeter + sin app en marcha garantizada + sin BD temporal real; **no se afirma carga de producción.** 

---

## B. Método + entorno verificable + honestidad

**No se tocó código fuente.** `mvn clean` solo limpia `target`. **Temporal en `C:\Users\Fabian Dc\AppData\Local\Temp\opencode`.** 
**App de evaluación:** copia **sin `.env`** en `...\devut-eval`, `SERVER_PORT=8081`, **H2 `jdbc:h2:mem:devut_eval`**, `SPRING_FLYWAY_ENABLED=false`, `MEDIA_UPLOAD_DIR` temp, `CLOUDINARY_*` vacío, `JWT_SECRET` **valor local de prueba (no real; no se imprime)**, `MAIL_ENABLED=false`, `ADMIN_*` local desechable. **No Flyway en esta instancia.** `ddl-auto=update`. 
**Proyecto original** `.env` **no modificado**. **No secretos impresos.** 
**Preexistente:** ya había un `java com.devut.DevutApplication` **escuchando :8080** (JDK21; no es mío; **no se mató**; **no se usó para escribir**; primer intento mío en :8080 falló "Port 8080 already in use"; mi instancia usó :8081). 
**Real Neon (`.env`) solo lectura `psql` + `default_transaction_read_only=on`.** Conteos **antes y después idénticos**. No `uploads` en proyecto. 

### ⚠️ Incidente honesto
En una primera instancia de prueba, mi app **tenía Cloudinary activo desde el `.env` real** y un `POST /api/experiences` con un PNG de prueba **llamó a `cloudinary.uploader().upload`**. La respuesta fue **`Invalid image file`** → **`500`**, **sin `secure_url`, sin confirmar creación en Cloudinary**. **No puedo verificar externamente que no haya artefacto remoto; no se usó con éxito ningún servicio externo.** Inmediatamente se reinició la app en **copia temporal sin `.env`**, **Cloudinary desactivado**, y la prueba de imagen funcionó **local**. **No era intención violar la restricción; se reporta.**

---

## C. Arquitectura (resumen verificable)

`@SpringBootApplication DevutApplication`. Tomcat :8080. 
**com.devut.API `@RestController AuthApiController`. controller `PageController` + `RegistrationController`. `Security com.devut.Security`: `SecurityConfig`, `SeguridadFiltro`, `JwtService`, `UserDetailsServiceImpl`. service `AuthService`,`AdminAccountInitializer`,`EventService`,`EventRegistrationService`,`ExperienceService`,`MediaStorageService`,`RegistrationVerificationService`,`RegistrationVerificationService`,`RegistrationRateLimiter`,`EmailPolicy`,`VerificationMailSender`,`EventRegistrationService`. config `MediaStorageConfig`,`PendingRegistrationCleanup`. repository 6. model 7 + `UserRole`.** 
`PageController` session + `SeguridadFiltro` + Spring Security `SecurityFilterChain`. 
`experience_images` JPA `ExperienceImage`. `@OneToMany`. `@EntityGraph`. 
**Flyway V2–V5 + `flyway_schema_history`.** `ddl-auto=update`. 
**`PendingRegistration`.** `PendingRegistrationCleanup`. 
**Spring Mail.** `PasswordEncoder` BCrypt. **JWT HS256 `JWT_SECRET`.** 
(Detalle completo en `COMO_FUNCIONA_DEVUT.md`.) 

---

## D. Build — verificado (comandos reales)

| Comando | Resultado |
|---|---|
| `mvn -v` | Maven 3.9.15; JAVA_HOME **JDK21.0.10**; `java` **JDK24**; **pom `java.version=25`.** |
| `mvn -o clean compile` | **BUILD FAILURE `error: release version 25 not supported`.** |
| `mvn -o clean test` | **BUILD FAILURE `release version 25 not supported`.** (no se corren tests.) |
| `mvn -o clean compile -Dmaven.compiler.release=21 -Dmaven.compiler.source=21 -Dmaven.compiler.target=21` | **BUILD SUCCESS.** |
| **`mvn -o clean test -Dmaven.compiler.release=21 -Dmaven.compiler.source=21 -Dmaven.compiler.target=21`** | **BUILD SUCCESS. `Tests run: 28, Failures: 0, Errors: 0, Skipped: 0`.** (con Cloudinary/admin/mail desactivados en env; tests H2 + `spring.flyway.enabled=false`.) |
| app local `mvn spring-boot:run -Dmaven.compiler.release=21...` | **arranca :8081 en instancia temp sin `.env`.** |
| app local :8080 | **falla `Port 8080 was already in use`.** |
| avisos | Mockito self-attaching; **no son fallos.** |

**28 tests** (6+2+2+2+6+6+2+2). 

---

## E. Funcionalidades — verificado app local (+ tests `mvn test`)

### Público (sin auth) — `GET` 200 verificado en mi instancia
`/`, `/login`, `/register`, `/home`, `/events`, `/event/1`, `/experiencias`, `/verify-email`, `/css`,`/js`,`/images`,`/uploads`, etc. **Spring `permitAll`.** 
- **4 eventos semilla** `EventService`. (en mi H2; `events=4`.) 
- **`GET /dashboard` sin auth → `302 /login`.** 

### `POST /api/auth/login` (JWT) — verificado
- `@Valid correo@Email + password`. `AuthenticationManager` + BCrypt. 
- **200** `{token,tipo:"Bearer",expiraEnSegundos:3600,correo,rol}`. `rol=ADMIN`. **JWT len~203.** 
- `@Email` invalid → **400**. wrong password → **401**. no-auth → **401** `/api`. 
- **sin CSRF. `POST /api/auth/login`.** 
- `JwtService` **`JWT_SECRET`≥32**; issuer `DevUT`; `subject=email`; `rol`; `uid`; exp 60min. 
- `@Mock...` `DevutApplicationTests`: **`jwtLoginAuthenticatesAndLoadsDashboardWithoutSession`**, **`jwtIsRejectedAfterUserRoleChanges`**, **`jwtLoginRejectsInvalidEmailAndWrongPassword`**, **`normalUserCannotAccessAdminWithForgedSessionFlag`**. 

### `POST /login` (sesión) — verificado
- **Spring CSRF.** `GET /login` → `XSRF-TOKEN`. **sin `X-XSRF-TOKEN` → `403`.** **con `X-XSRF-TOKEN` → `302 /admin` (admin) o `/home`.** `JSESSIONID`. `userEmail`,`isAdmin`,`displayName`. 
- `session.isAdmin` **no** basta; `ROLE_ADMIN` desde BD. 
- **app.js no añade `X-XSRF-TOKEN`; `auth.html` sin `_csrf`.** (Mi prueba manual con header funcionó.) 

### `GET /logout` — verificado `302 /login`; sesión invalidada; `/dashboard` antes 200 / después 302. 

### Eventos — verificado
- `/events`,`/event/{id}`. `eventSaved`,`currentUserId`,`comments`. 
- **`POST /api/events/{id}/registration` → `200 {"saved":true}`; `DELETE` → `204`.** `UNIQUE(user_id,event_id)`. 
- **concurrencia n=12 → todos 200; `savedEvents=1`; una `DELETE`→0.** (estático: sin `@Retry`/catch `DataIntegrityViolation`.) 

### Comentarios — verificado
- `POST /api/events/{id}/comments` `content` no vacío; evento; auth. **200 `{id,author,content,createdAt:"Ahora"}`.** `@ResponseBody`. 
- `DELETE /api/events/{eventId}/comments/{commentId}` propio → **204**; no → **403**. `authorDisplayName`. 
- **concurrencia n=12 → 12×200.** no uniqueness. 

### Experiencias + imágenes — verificado
- **`POST /api/experiences` `content` + `@RequestParam(required=false) List<MultipartFile> media`.** 
- **sin imagen → 200 `images=[]`, `imageUrl=""`,`mediaType=""`.** `DELETE`→204. 
- **con PNG local temp + no Cloudinary → `200`, `imageUrl=/uploads/experiences/<uuid>.png`, `images=[{imageUrl,mediaType:"image/png"}]`. `DELETE`→204.** 
- **≤10 fotos `MAX_PHOTOS_PER_EXPERIENCE`.** `>10`→400. ≤5MB por imagen; max-file 5MB; **max-request 51MB**. JPG/JPEG/PNG/WEBP; **magic bytes**. `experience_images`. `@OneToMany ALL orphan @OrderBy`. `getGalleryImages`. `@EntityGraph`. rollback subidas. 
- `DELETE /api/experiences/{id}` propio → 204; borra media + `experience_images`. 
- **concurrencia `POST /api/experiences` n=12 → 12×200.** 
- **Mi PNG "mínimo" (solo firma 8B) pasó `MediaStorageService` pero no Cloudinary (`Invalid image file`); PNG real (1x1) local pasó.** 
- `POST` `POST /api/experiences` app.js usa `FormData` **sin CSRF** (pero mi prueba usó **Bearer** que salta CSRF). 

### `POST /profile` (estático + Spring auth)
- `firstName`,`lastName`,`email`. `authenticated`. **CSRF.** **no cambiar email** (`normalizedCurrent==new` else false). no role. **app.js no `_csrf`.** `profileUpdated/profileError`. 

### Registro con email verification (verificado + tests)
- `RegistrationController`. **`POST /register` no crea usuario directo.** `PendingRegistration`. **código 6 dígitos; BCrypt `codeHash`; 10 min; no repetir; 1 min; 5/h; max5 intentos; `PESSIMISTIC_WRITE`; rollback si mail falla.** `EmailPolicy`. no temporales. 
- `POST /verify-email`; `POST /verify-email/resend`; `POST /register`/`POST /verify-email*` **CSRF-ignore + `registrationCsrf`.** `register.html`/`verify-email.html` `csrf`. `session.invalidate`. 
- **En mi app `MAIL_ENABLED=false` + sin SMTP → `VerificationMailSender` throws; no `PendingRegistration` ni `User`.** **No registro completo.** 
- `mvn test` `RegistrationVerificationTests` con `@MockBean VerificationMailSender`: account only after correct code + no reuse; expired + 5 attempts; resend cooldown + invalidate; **failedSendRollsBackPendingRegistration**; EmailPolicy; **webFlowRequiresSessionCodeAndCsrf**; **can't change email to unverified.** 
- **Creé usuario admin local con `AdminAccountInitializer`, no con `POST /register`.** 
- `POST /register` en `PageController` **no existe** (releído). **duplicado `/register` no** (releído; `mvn test` pasa). 

### `POST /admin/events`
- `isAdmin`; `hasRole("ADMIN")`. **no-op** `redirect:/admin?tab=list`. **no `EventRepository.save`. `EventForm` no usado. `Event.imageUrl` no.** Admin editar/eliminar no. 

### `mvn test` (28) — verificado
(lista §D/`COMO_FUNCIONA`.) 

---

## F. Recorridos completos — matriz verificable

**Persona A: `POST /api/auth/login` (JWT Bearer).** login→`GET /home`,`/events`,`/event/1`,`/experiencias`,`/dashboard`(Bearer)→`POST registration`→`POST comment`→`POST /api/experiences`(±imagen)→`DELETE` comment→`DELETE` registration→`DELETE` experience→(no `/logout` para Bearer; no sesión). 
**Persona B: `POST /login` (sesión + CSRF).** `GET /login`→`XSRF-TOKEN`→`POST /login`+`X-XSRF-TOKEN`→`302 /admin|/home`→`/dashboard`→`/admin`→`GET /logout`. 
**Persona C: anónimo.** public `GET`→200; `/dashboard`→302; `/api/**`→401 `/api` or redirect; `/admin`→302/403. 
**Persona D/E: dos sesiones/JWT independientes + anónimo; concurrencia n=12.** 
**Registro:** `GET/POST /register`→`/verify-email`→(código)→`POST /verify-email`→`/login`. **No completado por SMTP; verificado test con mock + `failedSendRollsBack`.** 
**Cerrar sesión.** verificado. 

---

## G. Usuarios independientes + concurrencia — verificado (mi app temp)

- **Sesiones independientes** `JSESSIONID`+`XSRF-TOKEN`; **JWT Bearer independiente**; anónimo. 
- **Una cuenta local desechable (ADMIN).** No se pudo crear 2º `USER` sin SMTP/mail ni insertar en H2 app. (2 usuarios reales Neon verificados solo lectura.) 

### Bursts `Start-Job` n=12 (misma operación, simultáneo) — resultados observados
| Operación concurrente n=12 | Resultado observado |
|---|---|
| `POST /api/events/1/registration` (mismo usuario+evento) | **12× `200 {"saved":true}`**; `savedEvents=1`; sin duplicado en H2. `UNIQUE`. |
| `POST /api/events/1/comments` | **12× `200`.** no uniqueness; 12 comentarios. |
| `POST /api/experiences` (no imagen) | **12× `200`.** no uniqueness; 12. |
| `POST /api/auth/login` | **12× `200`.** BCrypt; no lock. |
| `GET /home` n=12 total | ~**841ms** (una corrida; no riguroso). |

**Análisis estático de concurrencia (no afirmado como prueba real en producción):**
- `EventRegistrationService.add` `@Transactional` + `UNIQUE(user_id,event_id)`. **`find`+`save` no atómico; no `@Lock`; no `ON CONFLICT`; no captura `DataIntegrityViolationException`.** En mi **H2** n=12→1; **en PostgreSQL podría `500` para uno.** 
- `RegistrationVerificationService` `lockEmail`/`lockChallenge` **`PESSIMISTIC_WRITE`** + `@Transactional` + attempts/sends. `PendingRegistrationCleanup` `@Scheduled` `@Modifying`. **rollback mail.** 
- `RegistrationRateLimiter` **synchronized por instancia; no compartido.** 
- `EventService.seedShowcaseIfEmpty` `@PostConstruct @Transactional` `count>0`; **no lock; multi-instancia podría duplicar.** 
- `AdminAccountInitializer` `@Transactional` find+save; `users.email` UNIQUE; **no `@Lock`.** 
- `AuthService.afterPropertiesSet` no `@Transactional`; `saveAll`. 
- `EventCommentRepository.deleteByIdAndEventIdAndAuthorUserId` `@Transactional @Modifying` derived. 
- `ExperienceService.create` `@Transactional`; external storage **no transaccional**; rollback media; no distributed lock. `@OneToMany`. 
- **`HttpSession` no store config; `SeguridadFiltro` DB cada request; JWT `uid`+`rol` revalidado.** 
- **H2 vs PostgreSQL real difieren.** 

---

## H. Rendimiento — medido (mi app temp; NO prueba de producción)

**`spring.jpa.show-sql=true`. no-cache. `spring.thymeleaf.cache=false`. no-cache recursos. no app cache. no paginación. `@EntityGraph`. no pool tuning. `ddl-auto`. multipart.** 

### Latencias (Stopwatch; GET; 20 muestras; `POST /api/auth/login` 10; app local H2; 1 instancia; no red real)
| Operación | avg | min | p95 | max |
|---|---|---|---|---|
| GET /home | ~82.9ms | 58.2 | 166.8 | 166.8 |
| GET /events | ~83.4ms | 63.8 | 135.0 | 135.0 |
| GET /event/1 | ~78.1ms | 64.3 | 108.7 | 108.7 |
| GET /experiencias | ~135.6ms | 65.1 | 631.3 | 631.3 (1ª/JIT) |
| GET /dashboard (Bearer) | ~122.7ms | 89.8 | 186.6 | 186.6 |
| POST /api/auth/login | ~230.6ms | 213.5 | 266.9 | 266.9 (**BCrypt**) |

**Concurrente n=12 GET /home total ~841ms.** 

**Cuellos de botella detectados (estático + medido):**
1. `POST /api/auth/login` + `authenticate` **BCrypt** CPU (`@Mock...`; ~230ms). no rate-limit login Spring; `RegistrationRateLimiter` solo registro. 
2. `spring.jpa.show-sql=true`. 
3. **no-cache total** (Thymeleaf + recursos + `no-cache`). `?v=`. 
4. **no paginación** `findAll`,`findAllByOrderByCreatedAtDesc`,`findByEventId...`,`users.findAll`,`/admin`. `@EntityGraph` ayuda N+1 experiences pero no tamaño. `/home` carga todos renderiza 3. 
5. **`@OneToMany LAZY`.** `@EntityGraph`. `open-in-view` default. 
6. **no HikariCP tuning**; no connection pool props. 
7. **H2 mem vs Neon pooled/unpooled; Flyway unpooled.** no CDN. no compression. no HTTP/2. 
8. **`MediaStorageService` `getBytes` + inputStream; no streaming.** Cloudinary/disk. max5MB×10; max51MB. 
9. `POST /api/experiences` **external storage + DB `@Transactional`.** 
10. `EventService` seeding. `AdminAccountInitializer`. 

---

## I. Hasta dónde puedo llevar las pruebas de carga con herramientas disponibles

**Sí, sin instalar ni externo, si mi app local desechable está en marcha:**
- `mvn clean test` (MockMvc) en local. 
- **`Start-Job`** (PS5.1 no `-Parallel`; PS7 sí pero no se instala). n=12. 
- `System.Net.Http.HttpClient` async (`Task.WhenAll`) para bursts. 
- **`Invoke-WebRequest`/`Invoke-RestMethod`.** 
- **`Stopwatch`.** 
- **Node presente** (`node`,`npx`) para un script temporal `fetch`; **no se instalan paquetes.** 
- **PowerShell script temporal fuera del proyecto.** 

**No puedo:** k6/JMeter/wrk/siege/ab; carga distribuida multi-máquina; medir CPU/memoria/threads profundamente sin herramientas extra (`Get-Process`/`Get-Counter` básico sí); **carga real contra Neon/Cloudinary** (no alterar datos); **app no arrancada**. 

**Ejecutado realmente:** concurrencia n=12 + benchmarks §G/§H en mi instancia temp. **No se afirma k6/JMeter ni carga de producción.** 

---

## J. Hallazgos (problemas encontrados) — verificables

### Build / runtime
1. `mvn clean compile/test` **release 25** vs **JDK21/24**. workaround `-Dmaven.compiler.release=21` (28 tests pass; app arranca). 
2. `JWT_SECRET` **obligatorio ≥32**. `JWT_EXPIRATION_MINUTES` default 60. 
3. `app.jwt.secret`/`app.admin.*`. `MAIL_*`. 
4. `spring.flyway.*`. `flyway-database-postgresql`. `flyway-schema-history=5`. `ddl-auto=update`. **H2+Flyway no verificado app**; test disable; Neon real tiene historial. README `ddl-auto=none` obsoleto. `.env.example` ausente. README `admin/123456` obsoleto. 
5. **`.env` real Neon + Cloudinary no usar**; OS empty no siempre desactiva **spring-dotenv** (visto). **copia temp sin `.env`.** 
6. `mvn clean` wipe `target`. 
7. `spring-boot-starter-mail` `MAIL_ENABLED=false`. 
8. **Preexistente :8080.** 

### Security (Spring Security completo; verificado + estático)
1. **CSRF activo.** `POST /login`→403 sin token. **app.js + `auth.html` no proveen `X-XSRF-TOKEN`/`_csrf`.** `POST /api/**` no-Bearer→403. **Bearer** salta CSRF. `POST /api/auth/login` ignore. registro `csrf`. 
2. `session.isAdmin` no concede `ROLE_ADMIN`. `hasRole("ADMIN")`. 
3. `POST /login` `@RequestParam` no `@Valid`; `@Email` solo `POST /api/auth/login`. 
4. `/dashboard` `/api/**` authenticated. 
5. `POST /admin/events` no-op. 
6. `POST /register` CSRF-ignore + own `registrationCsrf`. 
7. **`POST /profile` no cambiar email.** 
8. `RegistrationRateLimiter` no shared. no login rate-limit Spring. 
9. `JwtService` revalida `uid`+`rol`. 
10. **`GET /admin` también `session.isAdmin`.** 

### Functional
1. **`POST /admin/events` no persiste.** admin add/edit/del evento no. `EventForm`. `Event.imageUrl`. `POST /admin/events`. 
2. **Registro requiere SMTP.** 
3. **`POST /api/events/{id}/registration` no idempotente bajo race** (UNIQUE sin catch). 
4. **no paginación.** 
5. `show-sql`. no-cache. 
6. `getGalleryImages` legacy. `video/` excluida. 
7. `experiences.image_url` varchar255 vs TEXT. `event_id` no FK. `events.date/time` texto. `event-detail` hardcoded. `fragments` footer/social/WhatsApp no. `@PostConstruct` seed. `POST /login` no rate. `updateProfile`. `PendingRegistrationCleanup`. `PendingRegistration`. `EmailPolicy`. `JWT`. `CLOUDINARY_URL` no. `DB_URL_UNPOOLED`. 
8. `AuthService` legacy BCrypt migration. 
9. no `@Transactional` read explicit; `@EntityGraph`. 

### Concurrencia
(§G). 

---

## K. Recomendaciones (NO aplicadas; no se modificó código)

**Build/runtime:** **JDK 25** o `-Dmaven.compiler.release=21`; `JWT_SECRET` fuerte ≥32; `JAVA_HOME`. No `mvn clean` sin reconstruir. **No app por defecto contra Neon real sin sandbox.** Flyway `flyway-schema-history`; probar H2+Flyway limpio; `ddl-auto=validate` prod + `spring.flyway`; no `show-sql` prod; no secrets en `.env` repo; `.env.example`. 

**Security:** cablear **CSRF Spring** en `app.js` (`X-XSRF-TOKEN` + `_csrf`, `GET` token) o usar solo Bearer + ignore explícito; `_csrf` login; `POST /profile`; APIs. **Si usar `POST /login` form nativo añadir `_csrf`.** `registration` ya. Revisar `CookieCsrfTokenRepository`. no exponer `session.isAdmin`. `CSP`,`HTTPS`,`secure cookies`,`SameSite`. `MAIL_*`. no `CLOUDINARY_URL`. 

**Registro:** SMTP local/dev o sink **sin servicio externo**; `MAIL_ENABLED=true`. `MAIL_FROM/HOST/PORT/USERNAME/PASSWORD`, `starttls`. `PendingRegistration`. no `@Mock` en prod. 

**Concurrencia:** `ON CONFLICT DO NOTHING` / `INSERT ... ON DUPLICATE` o `@Retryable`/`DataIntegrityViolation` en `EventRegistrationService.add`. Pessimistic donde proceda. `@Version`. locking seed/`AdminAccountInitializer`. `RegistrationRateLimiter` shared (Redis no aquí; sin externo) + `@RateLimit`. `AtomicInteger`. 

**Rendimiento:** apagar `show-sql` prod. `cache-control`/`ETag`/compression. paginación `Pageable`. `@BatchSize`/`@EntityGraph`. `open-in-view=false`. HikariCP. `@Transactional(readOnly=true)`. no `getGalleryImages` sintético. `@Scheduled`. 
**Carga futura:** k6/JMeter **solo si se autoriza** contra sandbox + BD temp + no Cloudinary/Neon real. **No conectar carga a Neon real.** 

**Calidad:** separar `AuthApiController` CSRF; `EventForm`; `POST /admin/events` real; `Event.imageUrl`; `experiences.image_url`; `event_id` FK; `EventDetail` no hardcoded; `updateProfile` no email sin verification; no `target`. **`mvn test` con JDK25.** 

---

## L. Qué se verificó vs qué NO

### ✅ Se verificó realmente
- Lectura arquitectura completa. `pom`. `application.properties`. `README`. V2–V5. `.env` (sin valores). 
- `mvn -v`. `mvn clean compile`. `mvn clean test`. **release25 FAIL.** **override21 + 28 tests PASS.** 
- **App local temp sin `.env`, H2, Flyway off, no Cloudinary, no SMTP, no real data.** 
- Public GET. `GET /dashboard` auth. `POST /api/auth/login`. **JWT.** `POST /login` **CSRF 403→302.** `/dashboard`. `/admin`. `/logout`. `POST/DELETE registration`. `POST/DELETE comment`. `POST /api/experiences` sin + con imagen local. `DELETE`. **concurrencia n=12.** **Stopwatch.** **Neon read-only antes/después.** 
- **28 `mvn test`.** 

### ❌ NO se verificó (no se afirma)
- `mvn clean` en **JDK25** real. 
- app con **`.env` real Neon + Cloudinary real + SMTP real + admin real** (no alterar; no externo). 
- **registro email real + reenvío + envío SMTP.** (test mock + código). 
- **Cloudinary real persistido.** (falló `Invalid image file`; luego local. **no se puede confirmar ausencia artefacto remoto**). 
- **carga masiva real k6/JMeter; producción; Neon bajo carga; multi-instancia; CPU/mem; `POST /profile` `POST /admin` E2E app.js CSRF navegador; 2º usuario normal; sesión concurrencia dura.** 
- **`POST /admin/events` funciona.** no. 
- **H2+Flyway vacío app.** no. 
- **`mvn test` toca Neon.** no (H2 + flyway off). 

### Honestidad
- **Se re-llevó conversación; código cambió; re-verificado.** 
- **Incidente Cloudinary §B.** 
- **`mvn test` 28 no prueban carga.** 
- **No se imprime secretos.** 
- **No se modificó código. No datos reales. No externo. No install. No deploy. Temp fuera.** 

---

## M. Evidencia temporal (fuera del proyecto; sin secretos)
`C:\Users\Fabian Dc\AppData\Local\Temp\opencode\mvn-clean-test-21.log`, `mvn-clean-test.log`, `mvn-clean-compile-21.log`, `devut-app.log`, `devut-app-8081.log`, `devut-eval\`, `uploads\`, `eval-1px.png`, `check_user_pw.sql`, `neon_inspect.sql`. **No secretos.** 
**Comandos reproducibles** §D + app §B + journeys §F + concurrencia §G + benchmark §H + `psql -c ... default_transaction_read_only=on`. 

---

*Evaluación integral honesta. `COMO_FUNCIONA_DEVUT.md/html`.*

---

## N. Actualización — Ronda 2: rendimiento y concurrencia (5 dic 2026)

Se ejecutó una segunda ronda enfocada **solo** en rendimiento y concurrencia, con el informe completo en **`EVALUACION_RENDIMIENTO_CONCURRENCIA.md`**.

- **25 / 50 / 100 concurrentes** con **5 usuarios reales + admin**, JWT y sesiones CSRF independientes, lectura y escritura simultáneas.
- **H2 archivo** y **PostgreSQL 17.9 local real** (clúster temporal, sin Neon ni Cloudinary). Nada de datos reales; app y BD desechables.
- **Métricas**: avg, min, p90, p95, max, tasa de error y CPU/memoria.
- **La Ronda 1 no vio el defecto de carrera** porque `Start-Job` escalonaba las peticiones; el nuevo generador lo reproduce: **1–9 % de HTTP 500** en registro concurrente (mismo usuario) y **15,5–17,8 %** en POST/DELETE alternados, también en H2.
- **Sin paginación**: `/experiencias` pasa de 350 a 13 req/s (135 → 3.412 ms) con 100 publicaciones en modo dev; en el jar, 432 → 81 req/s.
- **`show-sql=true`** duplica la latencia de lectura con el jar; **login** topa en ≈36–38/s por BCrypt.
- **H2 ≈ PostgreSQL**: mismos cuellos de botella y mismos errores; el límite es CPU de renderizado, no la BD.
- Límites declarados: máximo 100 concurrentes, una sola máquina, sin red real, sin Neon/Cloudinary/SMTP, sin k6/JMeter.

Ver tablas, comparación Ronda 1 vs Ronda 2 y recomendaciones en `EVALUACION_RENDIMIENTO_CONCURRENCIA.md`.
