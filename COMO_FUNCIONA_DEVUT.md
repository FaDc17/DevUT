# DEVUT — Cómo funciona el proyecto (palabras simples + cosas visuales) · **ACTUALIZADO**

> **Directorio de eventos DEVUT** · `com.devut` · **Spring Boot 3.4.1** · **Java 21** · **Maven**
> Releí **todo el código actual** (`src/main`, `src/test`, `pom.xml`, `application.properties`, `README`, `db/migration`, plantillas, `app.js`, `app.css`, `fragments`, `Security`, `.env`, `.gitignore`) y **consulté la base de datos real de Neon** con `psql` **solo lectura** (`default_transaction_read_only=on`). **No escribí nada.** **No incluye contraseñas, claves, hosts, PII, hashes ni secretos.**
> **⚠️ Estado de build (verificado): `mvn clean compile` FALLA** por `com.devut.Security.SecurityConfig` (detalle §3/§16). `mvn compile` sin `clean` puede pasar con **clases viejas en `target/`**. 
> **También hay versión visual HTML** `COMO_FUNCIONA_DEVUT.html`. Fecha: 4 dic 2026.

---

## 📑 Índice
1. [En una frase](#1-en-una-frase)
2. [¿Qué hace la app?](#2-qué-hace-la-aplicación)
3. [Tecnologías + build + SecurityConfig](#3-tecnologías-y-build-según-pomxml)
4. [Arquitectura](#4-arquitectura-cómo-se-conecta-todo)
5. [Base de datos + Flyway + conexión Neon](#5-cómo-se-conecta-a-la-base-de-datos-flyway-neon)
6. [Modelo + ER + `experience_images` + `users.role`](#6-modelo-de-datos-tablas--diagrama-er)
7. [Eventos](#7-eventos-de-dónde-salen)
8. [Autenticación + admin + sesión](#8-autenticación-sesión-y-admin)
9. [Pantallas](#9-pantallas-endpoints-html)
10. [Mini-API JSON + flujos + galería](#10-mini-api-json-el-backend-para-el-javascript)
11. [Experiencias + multi-imagen + Cloudinary/disco](#11-experiencias-e-imágenes)
12. [Frontend + galería](#12-frontend-html--css--javascript)
13. [Cómo ejecutar](#13-cómo-ejecutar)
14. [Pruebas](#14-pruebas-automáticas)
15. [✅/⚠️/🚧](#15-resumen-visual)
16. [Discrepancias honestas + 🚧 build roto](#16-discrepancias-honestas-y-cosas-incompletas)
17. [Base de datos real verificada (Neon, solo lectura)](#17-base-de-datos-real-verificada-neon-solo-lectura)
18. [Glosario](#18-glosario-simple)

---

## 1. En una frase

**DEVUT = app web Spring Boot 3 + Thymeleaf + Spring Data JPA/Hibernate (Java 21, Tomcat :8080), un `@Controller`, servicios, repositorios, 6 entidades, base relacional (Neon/PostgreSQL aquí; H2/PostgreSQL/SQL Server soportados), migraciones Flyway, sesión propia `HttpSession`, contraseñas BCrypt, admin por `users.role=ADMIN`, mini-API JSON, eventos + comentarios + eventos guardados + experiencias con hasta 10 fotos, imágenes Cloudinary o disco.** **Pero `com.devut.Security.SecurityConfig` está roto y `mvn clean compile` no compila.**

---

## 2. ¿Qué hace la aplicación?

### Roles
| Rol | Puede |
|---|---|
| **Visitante** | Ver inicio/eventos/detalle/feed/dashboard vacío; registrarse; login. Publicar/comentar/guardar requiere login. |
| **Usuario `USER`** | + perfil; guardar/quitar eventos; comentar/borrar propios; publicar experiencias **con hasta 10 fotos**; borrar lo propio; panel. |
| **Admin `ADMIN`** | + `/admin`. **Admin = `users.role=ADMIN`** (no hardcoded `admin/123456`). Creado/actualizado por **`AdminAccountInitializer`**. No persiste eventos. |

### Funciones reales
🏠 Inicio + 3 eventos · 🔎 eventos + buscar + categoría JS · 📄 detalle · 💬 comentarios CRUD propios · ⭐ guardar eventos · ✍️ experiencias **multi-imagen (≤10, ≤5MB cada una)** + galería + buscar + borrar propio · 👤 perfil · 🔐 registro/login/logout **BCrypt** · **users.role** · 🖼️ **Cloudinary o disco** · 🌱 4 eventos semilla · 🛠️ `/admin` protegido por `isAdmin` (**no persiste eventos**).

### No funciona (honesto)
WhatsApp · comunidad · Google/LinkedIn · olvidé contraseña · footer · **admin agregar/editar/eliminar evento** · mapa · organizador · ENTRADA GRATUITA · contadores home · "evento guardado" admin · `POST /admin/events` no-op. **Build roto `SecurityConfig`.**

---

## 3. Tecnologías y build (según `pom.xml`)

### Backend
| Tech | Ver | Para qué |
|---|---|---|
| Java | **21** | — |
| Spring Boot | **3.4.1** | `@SpringBootApplication`, Tomcat :8080. |
| Maven | — | `pom.xml`. |
| Spring MVC `starter-web` | — | `@Controller`, mappings, `MultipartFile`. |
| Thymeleaf `starter-thymeleaf` | — | cache **off**. |
| Spring Data JPA + Hibernate `starter-data-jpa` | — | ORM; `@EntityGraph`; `@OneToMany`; `@Transactional`. |
| Jakarta Persistence | — | — |
| **Flyway** `org.flywaydb:flyway-core` + `flyway-database-postgresql` | — | **migraciones** `db/migration/V*`. |
| **Spring Security Crypto** `spring-security-crypto` | **6.4.2** | **Solo BCrypt. NO `spring-boot-starter-security`, NO `spring-security-web`, NO `spring-security-config`.** |
| **`@Bean BCryptPasswordEncoder`** | — | `com.devut.Security.SecurityConfig`. `AuthService` usa **su propio `new`**; `AdminAccountInitializer` inyecta el bean. |
| spring-dotenv `me.paulschwarz:spring-dotenv` | **4.0.0** | `.env`. |
| Cloudinary `cloudinary-http44` | **1.39.0** | imágenes. |
| H2 `h2` runtime | — | memoria default. |
| PostgreSQL JDBC `postgresql` runtime | — | **Neon/PostgreSQL**. |
| mssql-jdbc runtime | — | SQL Server. |
| spring-boot-starter-test | — | JUnit5/Mockito. |

### NO usa
Spring Security completo · **CSRF** · Actuator · WebFlux · Redis · colas · WebSockets · GraphQL · SPA · microservicios · devtools. **Flyway SÍ.** (Flyway aplicado en DB; app depende de flyway.)

### 🚧 `com.devut.Security.SecurityConfig` (roto) + `SeguridadFiltro`
Paquete `com.devut.Security`. `SeguridadFiltro` **clase vacía**.
```java
@Configuration
public class SecurityConfig {
    @Bean public BCryptPasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }
    @Bean public SeguridadFiltro seguridadFiltro(HttpSecurity http) throws Exception {
        http .authorizateRequests(auth -> auth )   // <-- typo + ';' + return + sin HttpSecurity + sin spring-security-*
    }
}
```
- **`HttpSecurity` no importado** y **no hay `spring-security-*`** en classpath (solo `spring-security-crypto`). 
- **`authorizateRequests`** no es un método real (typo). 
- **Falta `;`** y **falta `return`** de `SeguridadFiltro`. 
- **`mvn clean compile` → COMPILATION ERROR `SecurityConfig.java:[21,14] ';' expected`, BUILD FAILURE.** 
- **`mvn compile` sin clean** puede pasar por **clases compiladas viejas en `target/`** (no confiable). 
- **Spring Security web filter chain NO está activo.** La seguridad real es **sesión propia**. `SecurityConfig` solo intentaría exponer `BCryptPasswordEncoder` (`passwordEncoder`) + un `SeguridadFiltro`. 

### Frontend
HTML5 + CSS3 + **JS vanilla**; sin npm; `app.css`, `app.js`, `fragments`; `@{/...}`; `lang=es`; no-cache; `?v=`. Galería (`fragments::experienceGallery`, `experienceGalleryModal`).

---

## 4. Arquitectura: cómo se conecta todo

```
Navegador (HTML + app.js + app.css)
   │ HTTP :8080 (formularios + fetch JSON + cookie JSESSIONID)
   ▼
Tomcat embebido → DispatcherServlet (Spring MVC)
   ▼
controller.PageController  (único @Controller; revisa HttpSession)
   ▼
service.* (AuthService, EventService, EventRegistrationService, ExperienceService, MediaStorageService, AdminAccountInitializer)
   ▼
repository.* (JpaRepository + @EntityGraph)
   ▼
Hibernate/JPA → JDBC → driver (H2 | PostgreSQL/Neon | SQL Server)
   ▼
Base de datos  +  disco uploads/experiences  +  Cloudinary
   + Flyway (migraciones + flyway_schema_history)
```

**Paquetes `com.devut`:** `DevutApplication`, `config.MediaStorageConfig`, `controller.PageController`, `dto.LoginResult`, `dto.EventForm`(no usado), `model.{User,UserRole,Event,EventComment,Experience,ExperienceImage,UserEvent}`, `repository.*` (5, no `ExperienceImageRepository`), `service.*`, `Security.SecurityConfig`(roto), `Security.SeguridadFiltro`(vacío). `@Transactional`. DI constructor. `@PostConstruct`. `CommandLineRunner`. 

---

## 5. Cómo se conecta a la base de datos (Flyway + Neon)

### `application.properties` actual
```properties
spring.datasource.url=${DB_URL:jdbc:h2:mem:devut;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE}
spring.datasource.username=${DB_USERNAME:sa}
spring.datasource.password=${DB_PASSWORD:}

spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=true

spring.flyway.baseline-on-migrate=true
spring.flyway.baseline-version=1
spring.flyway.url=${DB_URL_UNPOOLED:${DB_URL:jdbc:h2:mem:devut;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE}}
spring.flyway.user=${DB_USERNAME:sa}
spring.flyway.password=${DB_PASSWORD:}

spring.thymeleaf.cache=false
server.port=8080
spring.web.resources.cache.cachecontrol.no-cache=true
spring.servlet.multipart.max-file-size=5MB
spring.servlet.multipart.max-request-size=51MB          # ← antes 5MB
app.media.upload-dir=${MEDIA_UPLOAD_DIR:uploads/experiences}

app.admin.first-name=${ADMIN_FIRST_NAME:}
app.admin.last-name=${ADMIN_LAST_NAME:}
app.admin.email=${ADMIN_EMAIL:}
app.admin.initial-password=${ADMIN_INITIAL_PASSWORD:}
```

### Reglas
- **Datasource app**: `DB_URL` (aquí **PostgreSQL/Neon pooled `-pooler`**, `jdbc:postgresql`, base `DevUT`, ssl `sslmode=require&channel_binding=require`, no se imprime host/usuario/clave). `DB_USERNAME`, `DB_PASSWORD`. 
- **Flyway usa `DB_URL_UNPOOLED`** (aquí **directa sin `-pooler`**) o `DB_URL`. `spring.flyway.user/password`. **`DB_URL_UNPOOLED` SÍ se usa** (por Flyway). 
- **Flyway**: `baseline-on-migrate=true`, `baseline-version=1`, **sin V1**. Migraciones `src/main/resources/db/migration` **V2,V3,V4**. Tabla `flyway_schema_history`. 
- **`ddl-auto=update` + Flyway juntos.** `show-sql`. No se afirmó `ddl-auto=none`. 
- **`.env` + spring-dotenv**. `.env` git-ignored. Con `.env`, conecta a base real. 
- **Neon**: `DB_URL` pooled + `DB_URL_UNPOOLED`. 
- **Admin bootstrap**: `app.admin.*` + `ADMIN_*`. `.env` aquí tiene `ADMIN_FIRST_NAME`, `ADMIN_LAST_NAME`, `ADMIN_EMAIL`. **`ADMIN_INITIAL_PASSWORD` NO en `.env`.** 

### `.env` actual (12 claves, sin valores)
`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`, `CLOUDINARY_URL`, `DB_URL_UNPOOLED`, `ADMIN_FIRST_NAME`, `ADMIN_LAST_NAME`, `ADMIN_EMAIL`, `MEDIA_UPLOAD_DIR`(**ausente**→default). 
**App + Flyway leen**: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `DB_URL_UNPOOLED`, 3 `CLOUDINARY_*`, `MEDIA_UPLOAD_DIR`, `app.media.upload-dir`, `ADMIN_*`, `spring.*`. **`CLOUDINARY_URL` NO se lee por el app.** **Cloudinary activo** (3 claves no vacías). 

### Migraciones Flyway (`db/migration`)
**V2__create_experience_images.sql**: `CREATE TABLE IF NOT EXISTS experience_images(id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY, experience_id BIGINT NOT NULL, image_url TEXT NOT NULL, media_type VARCHAR(255), storage_key VARCHAR(255), display_order INTEGER NOT NULL);` + `CREATE INDEX IF NOT EXISTS idx_experience_images_experience_order ON experience_images(experience_id,display_order);`. **Sin FK** (la FK `experience_id→experiences(id)` la añade **Hibernate `ddl-auto=update`**). 
**V3__add_admin_role_to_users.sql**: `ALTER TABLE users ADD COLUMN IF NOT EXISTS is_admin BOOLEAN NOT NULL DEFAULT FALSE;`. 
**V4__replace_is_admin_with_role.sql**: `ALTER TABLE users ADD COLUMN role VARCHAR(16);` `UPDATE users SET role=CASE WHEN is_admin THEN 'ADMIN' ELSE 'USER' END;` `ALTER COLUMN role SET DEFAULT 'USER', SET NOT NULL;` `ADD CONSTRAINT users_role_check CHECK(role IN ('USER','ADMIN'));` `DROP COLUMN is_admin;`. 

### `flyway_schema_history` aplicado (solo lectura, sin secretos)
1 BASELINE v1 · 2 V2 create experience images · 3 V3 add admin role to users · 4 V4 replace is admin with role · `success=t`. 
**H2 default + Flyway V2/V3 en `users` no verificado**; **app no compila.** 

---

## 6. Modelo de datos + diagrama ER

**JPA mapea 6 entidades. DB real tiene 7 tablas** (6 + `flyway_schema_history`).

```mermaid
erDiagram
    users ||--o{ event_comments : autor
    users ||--o{ experiences : autor
    users ||--o{ user_events : guarda
    events ||--o{ event_comments : tiene
    events ||--o{ user_events : guardado
    experiences ||--o{ experience_images : galeria
    users { long id PK string first_name string last_name string email UK string password string role }
    events { long id PK string title string category string date string time string place string description string accent string image_url }
    event_comments { long id PK string author string content long event_id long user_id FK datetime created_at }
    experiences { long id PK string author string content string image_url string media_type string storage_key long user_id FK datetime created_at }
    experience_images { long id PK long experience_id FK string image_url string media_type string storage_key int display_order }
    user_events { long id PK long user_id FK long event_id FK datetime saved_at }
```

| Tabla / Entidad | Campos + reglas |
|---|---|
| **`users` / `User`** | `id`,`first_name`,`last_name`,`email`(UK,NOT NULL,minúscula),`password`(BCrypt),**`role` `UserRole @Enumerated STRING NOT NULL len16 default USER`**; DB `users_role_check CHECK(role IN('USER','ADMIN'))`. |
| **`events` / `Event`** | `id`,`title`,`category`,`date`,`time`,`place`,`description`≤2000,`accent`,`image_url`; **fecha/hora TEXTO**; `image_url` **no se llena**; `findByCategory` no se usa. |
| **`event_comments` / `EventComment`** | `id`,`author`,`content`≤2000,`event_id`,`created_at`,`user_id`→`users` LAZY; **`event_id` sin FK**; recientes primero; `authorDisplayName`. |
| **`experiences` / `Experience`** | `id`,`author`,`content`≤4000,`image_url`(código TEXT; **DB varchar255**),`media_type`,`storage_key`,`created_at`,`user_id`→`users`; **`images` `@OneToMany(mappedBy=experience, cascade=ALL, orphanRemoval=true) @OrderBy("position ASC")`**; `getGalleryImages()`. |
| **`experience_images` / `ExperienceImage`** | `id`,`experience_id`→`experiences` NOT NULL LAZY,`image_url` TEXT NOT NULL,`media_type`,`storage_key`,`position`→`display_order` NOT NULL; **tabla V2 + entidad JPA; sin repository**. |
| **`user_events` / `UserEvent`** | `id`,`user_id`→`users`,`event_id`→`events`,`saved_at`; **UNIQUE(user_id,event_id)**; **no es inscripción real**. |
| **`flyway_schema_history`** | Flyway; **no JPA**. |

**`getGalleryImages()`**: si `images` no vacío → eso; sino si `image_url` no blanco + `mediaType` no `video/` → `ExperienceImage` sintético (**compat legado**); `video/` → vacío. 
**`POST /api/experiences` guarda en `experience_images`. Nuevas experiencias NO llenan `experiences.image_url`.** 

### Estado real Neon (solo lectura; sin PII/secretos/hashes)
**events=4 · users=2 (1 ADMIN + 1 USER, ambos BCrypt `$2a$10$` len60) · event_comments=0 · experiences=1 (legacy imagen PNG + storage_key + user; `experience_images` no la usa) · user_events=0 · experience_images=0 · flyway_schema_history=4.** `experiences.image_url` real **varchar255**. 

---

## 7. Eventos: de dónde salen

`EventService`. `@PostConstruct seedShowcaseIfEmpty` + `@Transactional`. Si `events.count()==0`, 4 eventos (no pisa id; IDENTITY; **no siembra `users`**): 

| Título | Categoría | Fecha | Hora | Lugar | accent |
|---|---|---|---|---|---|
| Data & AI Lima Meetup | Datos e IA | Jue, 24 de abril | 7 p. m. | UTEC, Barranco | `#7557ff` |
| Cloud Native Lima | Nube y DevOps | Sáb, 26 de abril | 10 a. m. | WeWork, Miraflores | `#1591e8` |
| Software Architecture Night | Ingeniería de software | Mar, 29 de abril | 7:30 p. m. | PUCP, San Miguel | `#f97316` |
| Startup Talks Lima | Emprendimiento y startups | Jue, 8 de mayo | 6:30 p. m. | CIDE PUCP, San Miguel | `#e84d8a` |

**Ahora `events=4` → no siembra.** `findAll`,`findById`. `/home` 3. `/admin`. `POST /admin/events` **no crea**. **No editar/borrar eventos.**

---

## 8. Autenticación, sesión y admin

**Sesión propia `HttpSession`. NO Spring Security web. NO CSRF.** `isAdmin` sesión.

### `AuthService`
- **No hay admin hardcoded `admin/123456`.** (Test `doesNotAcceptHardcodedDemoCredentials`.) 
- `authenticate`: no vacíos; `trim().toLowerCase()`; `findUser`; **BCrypt.matches**; `LoginResult(true, user.role()==UserRole.ADMIN, name, null)`. `role==ADMIN` → `isAdmin`. 
- `register`: nombre+apellido; email; email único; **≥8 + mayúscula + número + símbolo**; igual `repeatedPassword`; **BCrypt**; **`role=USER`**. 
- **BCrypt** `BCryptPasswordEncoder`. **Legacy**: `afterPropertiesSet`, no `$2a/$2b/$2y$...`, re-encripta + `saveAll`. 
- `updateProfile`: no usar email ajeno; **no cambia `role`**. 
- **Sin BD** `ConcurrentHashMap` + `RegisteredUser(...,role)`. 
- `@Bean passwordEncoder` en `SecurityConfig` (roto); **`AuthService` `new BCryptPasswordEncoder()`.** 

### `AdminAccountInitializer` (`CommandLineRunner`, `@Transactional`)
`app.admin.first-name/last-name/email/initial-password` + `ADMIN_*`. 
- Todos blancos → warn skip. firstName/lastName/email blanco → throw. email minúscula. 
- `findByEmail`. **nuevo**: `initialPassword` obligatorio + **BCrypt** + `role=ADMIN`. **existente**: actualiza nombre/email + `role=ADMIN`, **preserva contraseña**. 
- `.env`: `ADMIN_FIRST_NAME/ADMIN_LAST_NAME/ADMIN_EMAIL`. **No `ADMIN_INITIAL_PASSWORD`.** DB ya `role=ADMIN`. 
- **No hardcoded `admin/123456`.** README desactualizado. 

### `PageController` `POST /login`
`session.displayName`, `session.isAdmin`, `session.userEmail`. `isAdmin`→`/admin`. `POST /register` invalidate→`/login`. `GET /logout`. `currentUser` re-busca `User`. `GET /admin` `isAdmin`. **`/dashboard` no protegida.** APIs 401. `JSESSIONID`. 

---

## 9. Pantallas (endpoints HTML)

`@Controller`. `redirect:`. 

| Ruta | Plantilla | Notas |
|---|---|---|
| `GET /`,`/login` | auth | `?error`. |
| `POST /login` | redirect | §8. |
| `GET /register` | register | `?error`. |
| `POST /register` | redirect | §8. |
| `GET /home` | home + events | 3. |
| `GET /events` | events + events | JS. |
| `GET /event/{id}` | event-detail | comments,eventSaved,currentUserId;→/events; hardcoded. |
| `GET /experiencias` | experiences | + galería + `experienceGalleryModal`. ver sin login. |
| `GET /dashboard` | dashboard | eventos guardados/mis publicaciones; **no redirige**; perfil. |
| `POST /profile` | /dashboard | `profileUpdated/profileError`. |
| `GET /admin` | admin | `isAdmin`; **no-op add**. |
| `POST /admin/events` | /admin?tab=list | `isAdmin`. **no guarda.** |
| `GET /logout` | /login | invalidate. |

**Fragments**: `navbar`, `footer`, **`experienceGallery(experience)`**, **`experienceGalleryModal`**. 

---

## 10. Mini-API JSON + flujos + galería

Sin CSRF. Sesión. 401 sin login. 

**Experiencias**
- `POST /api/experiences` **`content` + `@RequestParam(required=false) List<MultipartFile> media`** (multipart; **`media` repetido; hasta 10**; vacíos filtrados; **>10 → 400**). → **200** `{id,author,content,images:[{imageUrl,mediaType}],imageUrl,mediaType,createdAt}` (`imageUrl/mediaType` **primera imagen** o `""`). 400 · 500 `{error,technicalDetail}`. 
- `DELETE /api/experiences/{id}` solo autor → 204/403/401. Borra **`getGalleryImages()`** media + fila; cascade+orphan. 

**Eventos guardados** `POST /api/events/{id}/registration` 200 {"saved":true}/404 · `DELETE` 204. 
**Comentarios** `POST /api/events/{id}/comments` content urlencoded no vacío → 200 `{id,author,content,createdAt:"Ahora"}` · `DELETE /api/events/{eventId}/comments/{commentId}` solo autor → 204/403/404. 

**`ExperienceService.create`**: filtra vacíos; **`MAX_PHOTOS_PER_EXPERIENCE=10`**; **`mediaStorage.store`**; `ExperienceImage` `position`; **rollback `uploaded.forEach(mediaStorage::delete)`**; `@Transactional`. **No `experiences.imageUrl` para nuevas.** `@EntityGraph`. 

**Galería** `experienceGallery`: **5 visibles + `Ver más (+N)`** + `experience-gallery-photo-hidden`; modal keyboard. **`POST` JS render igual.** 

**Admin no-op.** 

---

## 11. Experiencias + imágenes

`MediaStorageService`. **Por foto**: no vacía; **≤5MB**; MIME **JPG/JPEG/PNG/WEBP**; **magic bytes** (PNG sig; WEBP RIFF....WEBP; JPEG FFD8FF); ext `png/webp/jpg`. **≤10 fotos/experiencia.** **multipart max-file 5MB; max-request 51MB.** 

**Cloudinary** (3 claves no vacías): `folder=devut/experiences`, `resource_type=image`, `format=ext`, `secure=true`, `secure_url`,`public_id`. **Aquí activo.** **Sino disco** `uploads/experiences/UUID.ext`, `/uploads/experiences/...`, `MEDIA_UPLOAD_DIR`, `@Value app.media.upload-dir`, `MediaStorageConfig /uploads/experiences/**`, anti path-traversal. 
**Borrar**: Cloudinary `destroy` si `devut/`; sino `Files.deleteIfExists`; `catch ignored`. `isExternalStorageEnabled`. 
**Video**: `getGalleryImages` excluye `video/`; **solo imágenes**; plantilla `<video>` no se alimenta. 
**Legacy `experiences.image_url/media_type/storage_key`.** 

---

## 12. Frontend + galería

**Templates**: auth, register, home, events, event-detail, experiences, dashboard, admin, fragments. `app.css`, `app.js`, imágenes. español. no-cache. 
**`app.js`**: jsonRequest; menú; pass; reglas; **galería** (`showGalleryImage`,`openExperienceGallery`,`closeExperienceGallery`,`createExperienceGallery`, keyboard Esc/arrows, 5+`Ver más`, `data-gallery-*`); filtrar; **modal multi-foto `multiple` hasta 10**; tipo/tamaño; `URL.createObjectURL`; `FormData.media` repetido; `post.images`; `createPostElement`; comentarios; guardar; perfil; admin tabs. `textContent`. 
**`fragments::experienceGallery` + `experienceGalleryModal`.** 

---

## 13. Cómo ejecutar

```bash
mvn spring-boot:run   # http://localhost:8080
```
**Java 21 + Maven.** :8080. **Pero `mvn clean compile` FALLA (`SecurityConfig`).** 
- **Admin**: `users.role=ADMIN`; `AdminAccountInitializer` con `ADMIN_*`. **No `admin/123456`. README desactualizado.** 
- **DB**: `.env` `DB_URL/DB_USERNAME/DB_PASSWORD`, **`DB_URL_UNPOOLED`** (Flyway/Neon), PG/SQLServer/H2. **Flyway V2-4.** **H2 default + Flyway no verificado.** 
- **README `ddl-auto=none`, no Flyway, `.env.example`, admin/123456** **no coinciden con código.** `.env.example` ausente. 
- **Imágenes**: `CLOUDINARY_*`, `MEDIA_UPLOAD_DIR`, 5MB/10. 

---

## 14. Pruebas automáticas

**11 tests** (no se pueden correr ahora porque **no compila `SecurityConfig`**; antes de estos cambios, 7 unitarias pasaron):

| Clase | # | Prueba |
|---|---|---|
| `AuthServiceTests` | 5 | **`doesNotAcceptHardcodedDemoCredentials`**; **`authenticatesAdminFromPersistedAccount` (role ADMIN)**; campos; registro+login; **BCrypt**; **migración texto→BCrypt**. |
| `MediaStorageServiceTests` | 2 | PNG local; URL; delete; MIME gif. |
| `AdminAccountInitializerTests` | 2 | **crea admin BCrypt**; **preserva contraseña + role ADMIN**. |
| `ExperienceServiceTests` | 2 | **orden imágenes**; **rechaza >10**; no sube si >10. |
| `DevutApplicationTests` | 2 | `@SpringBootTest @AutoConfigureMockMvc`, **H2 `devut_test`, `spring.flyway.enabled=false`, admin blank**; contextLoads; **`rendersGalleryAndMoreButtonForExperiencesWithOverFiveImages`** (`experience-gallery-grid`,`Ver más (+1)`,`experience-gallery-photo-hidden`,6 imágenes). |

**`mvn clean test` → falla compilación.** 

---

## 15. Resumen visual

✅ **Funciona (si se arregla `SecurityConfig`):** Spring Boot; Thymeleaf; JPA; **Flyway**; H2/PG/Neon/SQLServer; sesión; **BCrypt**; **users.role**; **AdminAccountInitializer**; eventos; comentarios; guardados; **experiencias multi-imagen 10**; **galería**; **Cloudinary/disco**; API; JS; tests. 
⚠️ **Parcial/decorativo:** dashboard público; eventos texto; placeholders; **legacy `image_url`**; **video excluida**; **no Spring Security**; `EventForm` no; `event_id` no FK; `.env`. 
🚧 **No hace nada / roto:** **`SecurityConfig` no compila**; `SeguridadFiltro` vacío; `POST /admin/events` no-op; admin editar/eliminar no; WhatsApp/social/olvidé no; `Event.imageUrl` no; **`mvn clean` no.** 

---

## 16. Discrepancias honestas + cosas incompletas

1. **🚧 `mvn clean compile` FALLA `SecurityConfig` (`;`, `HttpSecurity`, `authorizateRequests`, `return`, no spring-security-*).** No Spring Security web. **`mvn compile` stale.** 
2. **Admin NO hardcoded `admin/123456`.** `users.role=ADMIN` + `AdminAccountInitializer`. README **`admin/123456`** obsoleto. 
3. **README `ddl-auto=none`, no auto, no Flyway.** Código **`ddl-auto=update` + Flyway V2-4 + baseline.** 
4. **README `.env.example` ausente.** 
5. **`.env` 12 claves; `ADMIN_*`; `DB_URL_UNPOOLED`; `CLOUDINARY_URL`. `CLOUDINARY_URL` no leída. `ADMIN_INITIAL_PASSWORD` no en `.env`.** 
6. **`experience_images` + `ExperienceImage`.** Flyway V2; Hibernate FK; 0 filas; no repo; app sigue `experiences.image_url`. `getGalleryImages` legacy. 
7. **Multi-imagen hasta 10; `POST ... List<MultipartFile> media`; `images` response; max-request 51MB; max-file 5MB; atomic rollback.** 
8. **`experiences.image_url` real varchar255 vs modelo TEXT.** 
9. **`users.role` varchar16 NOT NULL DEFAULT 'USER' CHECK; V3 `is_admin` → V4 `role`.** 
10. **Flyway usa `DB_URL_UNPOOLED`; Neon pooled/unpooled.** 
11. **`POST /admin/events` no-op. `EventForm` no. `Event.imageUrl` no. `event_id` no FK. `findByCategory` no.** 
12. **Sin CSRF/Spring Security web; `/dashboard` pública; admin `/login`; admin no usuario extra.** 
13. **Galería 5 + `Ver más`.** 
14. **No verificé app en marcha / subida Cloudinary real / H2+Flyway limpio; sí `mvn clean compile` FAIL + BD Neon SOLO LECTURA.** 
15. **No PII/secretos/hashes impresos. `.env` git-ignore. `cookies.txt`. `.agents`/`skills-lock`/`.github/modernize`.** 
16. **Skills etc no runtime.** 

---

## 17. Base de datos real verificada (Neon, solo lectura)

**Consultado Neon PostgreSQL** `DB_URL` (pooled `-pooler`) y `DB_URL_UNPOOLED` (directo); base `DevUT`; `psql` 17; `default_transaction_read_only=on`; **no se imprimen host/usuario/clave/PII/hash; no escribir.** 

- **Flyway app + DB** + `flyway_schema_history`. 
- **7 tablas**. JPA 6. 
- **users=2 ADMIN1+USER1 BCrypt.** 
- **events=4 seed match.** 
- **experiences=1; experience_images=0.** 
- **comments=0; user_events=0.** 
- **schema** + `users_role_check` + `UNIQUE`. 
- **`.env` 12.** 

**No se ejecutó la app** (no compila + no mutar Flyway/`ddl-auto`/`@PostConstruct`/`AdminAccountInitializer`/auth legacy). 

---

## 18. Glosario simple

Spring Boot · Controller · Service · Repository · Entity · **`UserRole`** · DTO · Thymeleaf · JPA/Hibernate · JDBC · **Flyway** · H2/PostgreSQL/**Neon**/SQL Server · **BCrypt** · `HttpSession` · `JSESSIONID` · Multipart · **multi-imagen** · `@OneToMany` · `@EntityGraph` · `@Transactional` · `@PostConstruct` · `CommandLineRunner` · **`AdminAccountInitializer`** · **`experience_images`** · **Cloudinary** · `.env`+spring-dotenv · **`spring-security-crypto`** · **(no) Spring Security web** · **`SecurityConfig`(roto)** · `SeguridadFiltro`. 

---

*Documento actualizado tras re-leer el **código actual** + **consultar Neon solo lectura**. **No contiene secretos.** Versión visual: `COMO_FUNCIONA_DEVUT.html`.*
