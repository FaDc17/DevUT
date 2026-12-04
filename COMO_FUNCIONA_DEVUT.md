# DEVUT — Cómo funciona el proyecto (explicado con palabras simples + cosas visuales)

> **Directorio de eventos DEVUT** · `com.devut` · Spring Boot 3.4.1 · Java 21 · Maven
> Documento creado **leyendo todo el código** (`src/main`, `src/test`, `pom.xml`, `application.properties`, `README`, plantillas, `app.js`, `app.css`, configuración). **No incluye contraseñas, claves ni secretos** (aunque haya archivos `.env` / `cookies.txt`, no se copian sus valores).
> Diagramas en **Mermaid** (se ven en GitHub, VS Code, etc.) + tablas + listas. También hay una versión **HTML con estilo** en `COMO_FUNCIONA_DEVUT.html`.
> Fecha: 4 de diciembre de 2026.
> **🔄 Actualización**: tras el aviso *"la base de datos se acaba de actualizar"*, verifiqué la **base de datos real conectada** (`.env`, **PostgreSQL**, base `DevUT`) con consultas **solo lectura** (`psql`, `default_transaction_read_only=on`). **No escribí nada.** Resultados y correcciones abajo (§5, §6, §16, §17).

---

## 📑 Índice

1. [En una frase](#1-en-una-frase)
2. [¿Qué hace la aplicación?](#2-qué-hace-la-aplicación)
3. [Tecnologías](#3-tecnologías-según-pomxml-y-el-código)
4. [Arquitectura: cómo se conecta todo](#4-arquitectura-cómo-se-conecta-todo)
5. [Cómo se conecta a la base de datos](#5-cómo-se-conecta-a-la-base-de-datos)
6. [Modelo de datos (tablas) + diagrama ER](#6-modelo-de-datos-tablas--diagrama-er)
7. [Eventos: de dónde salen](#7-eventos-de-dónde-salen)
8. [Autenticación y sesión](#8-autenticación-y-sesión-simple-pero-sin-spring-security)
9. [Pantallas (endpoints HTML)](#9-pantallas-endpoints-html)
10. [Mini-API JSON + flujos paso a paso](#10-mini-api-json-el-backend-para-el-javascript)
11. [Experiencias e imágenes](#11-experiencias--imágenes-mediastorageservice--mediastorageconfig)
12. [Frontend: HTML + CSS + JS](#12-frontend-html--css--javascript)
13. [Cómo ejecutar](#13-cómo-ejecutar-readme--código)
14. [Pruebas automáticas](#14-pruebas-automáticas-srctest)
15. [✅ Funciona / ⚠️ Parcial / 🚧 No hace nada](#15-resumen-visual-qué-funciona-qué-es-parcial-qué-no-hace-nada)
16. [Discrepancias honestas](#16-discrepancias-honestas-y-cosas-incompletas)
17. [Qué verifiqué](#17-qué-verifiqué)

---

## 1. En una frase

**DEVUT es una aplicación web para descubrir eventos, guardarlos, comentarlos y compartir "experiencias" con foto, con login propio y un panel de administración, hecha con Spring Boot + Thymeleaf + Spring Data JPA sobre una base de datos relacional, con imágenes en Cloudinary o en disco.**

Analogía simple: es como un **directorio de eventos comunitario**. El servidor es el "mostrador": recibe tu pedido, consulta el "archivo" (base de datos), te devuelve una página bonita; un poquito de JavaScript en tu navegador hace pequeñas acciones sin recargar todo.

- **Del lado del servidor**: Java + Spring Boot. El servidor arma **HTML completo**.
- **No es** una SPA, no hay React/Vue/Angular, no hay backend separado del frontend, no hay WebSockets, no hay app móvil.
- **Frontend**: plantillas **Thymeleaf** + **CSS** + **JavaScript puro** (`app.js`). Sin npm, sin build de frontend.
- **Backend REST mini**: pequeña API JSON para comentarios, eventos guardados y experiencias.
- **Base de datos**: relacional. **H2 en memoria por defecto**; **PostgreSQL** o **Microsoft SQL Server** si configuras `DB_URL`.
- **Sesión propia** con `HttpSession`. **No** usa Spring Security completo. Solo `spring-security-crypto` para **BCrypt**.

---

## 2. ¿Qué hace la aplicación?

### Personas
| Rol | Qué puede |
|---|---|
| **Visitante sin cuenta** | Ver inicio, eventos, detalle de evento, feed de experiencias, dashboard vacío, registrarse, iniciar sesión. (Publicar/comentar/guardar requiere login.) |
| **Usuario registrado** | + Crear cuenta, iniciar sesión, editar perfil, **guardar/quitar eventos**, **comentar/borrar sus comentarios**, **publicar experiencias con imagen**, borrar sus publicaciones, ver su panel. |
| **Administrador** | + `/admin`. Usuario **fijo en el código**: `admin` **o** `admin@devut.test` + contraseña **`123456`**. `isAdmin` en sesión. **Hoy no persiste eventos** (ver §15/§16). |

### Funciones (reales según el código)
- 🏠 **Inicio**: banner, "sobre nosotros", **primeros 3 eventos**, comunidad.
- 🔎 **Eventos**: lista, **buscar por nombre** + **filtrar por categoría** (en el navegador), detalle.
- 💬 **Comentarios por evento**: publicar (solo logueado), listar (más recientes primero), borrar **los tuyos**.
- ⭐ **Guardar eventos** ("Mis eventos"): marcar/desmarcar; no es inscripción real.
- ✍️ **Experiencias** (feed "comunidad"): texto (obligatorio, ≤4000) + **imagen opcional** (JPG/PNG/WEBP ≤5 MB); buscar; borrar lo propio; preview; modal.
- 👤 **Perfil**: ver datos, **editar** nombre/apellido/email; listar mis eventos guardados y mis publicaciones; eventos sugeridos.
- 🔐 **Cuentas**: registro + login + logout; **BCrypt**; reglas de contraseña; email único; **migración de contraseñas en texto plano a BCrypt** al arrancar.
- 🖼️ **Imágenes**: **Cloudinary** (si hay claves) o **disco local** `uploads/experiences`; validación MIME + "magic bytes"; anti path-traversal; borrado.
- 🛠️ **Admin** (`/admin`): protegido por sesión; pestañas; **formulario de "agregar evento" que NO guarda**; lista con "editar/eliminar" **no conectados**.
- 🌱 **Datos iniciales**: si `events` está vacío, inserta **4 eventos de ejemplo**.

### Cosas que se ven pero NO funcionan (honesto)
Botones **WhatsApp**, **Unirme a la comunidad**, **Google/LinkedIn login**, **Olvidé mi contraseña**, footer, **editar/eliminar en admin**, **agregar evento en admin**, "evento guardado" en admin. Mapas/organizador/entrada gratuita/precio fijos en HTML. Más en §16.

---

## 3. Tecnologías (según `pom.xml` y el código)

### Backend
| Tecnología | Versión | Para qué |
|---|---|---|
| **Java** | **21** | Lenguaje. |
| **Spring Boot** | **3.4.1** | Todo el framework; `@SpringBootApplication`. |
| **Maven** | (wrapper/instalado) | Build + dependencias. `pom.xml`. |
| **Spring MVC** `spring-boot-starter-web` | — | `@Controller`, `@GetMapping/@PostMapping/@DeleteMapping`, `@RequestParam`, `@PathVariable`, `MultipartFile`. |
| **Tomcat embebido** | — | Servidor web incluido. **Puerto 8080**. |
| **Thymeleaf** `spring-boot-starter-thymeleaf` | — | Plantillas HTML. Cache **off**. |
| **Spring Data JPA + Hibernate** `spring-boot-starter-data-jpa` | — | ORM. Repositorios; SQL automático. `@Transactional`. |
| **Jakarta Persistence** | — | `@Entity @Id @GeneratedValue(IDENTITY) @ManyToOne @JoinColumn @Table @Column @UniqueConstraint`. |
| **Spring Security Crypto** `spring-security-crypto` | — | **Solo BCrypt** (`BCryptPasswordEncoder`). **Sin** Spring Security. |
| **spring-dotenv** `me.paulschwarz:spring-dotenv` | **4.0.0** | Carga **`.env`** → propiedades. |
| **Cloudinary** `com.cloudinary:cloudinary-http44` | **1.39.0** | Subida/borrado de imágenes en la nube. Opcional. |
| **H2** | — | Base en memoria por defecto (`runtime`). `MODE=PostgreSQL`. |
| **PostgreSQL JDBC** `org.postgresql:postgresql` | — | Base PostgreSQL (`runtime`). Compatible con Neon. |
| **SQL Server JDBC** `com.microsoft.sqlserver:mssql-jdbc` | — | Azure SQL / SQL Server (`runtime`). |
| **Jakarta Servlet** `HttpSession` | — | Sesión. |

### Frontend
- **HTML5** + **CSS3** (`app.css`) + **JavaScript vanilla ES6** (`app.js`). `<html lang="es">`. **No framework, no build, no npm**.
- `fetch`, `FormData`, `URLSearchParams`, `URL.createObjectURL`, `confirm`, `alert`. Sin XSS por `innerHTML` con datos del servidor (usa `textContent`).
- Recursos estáticos + `@{/...}`. `app.css` / `app.js` con `no-cache`. Algunas páginas `?v=...`.

### Pruebas
- **JUnit 5** + **Mockito** + **Spring Boot Test** (`spring-boot-starter-test`).

### NO usa
Flyway/Liquibase · Spring Security completo · CSRF · Actuator · WebFlux · Redis · caché · colas · WebSockets · GraphQL · SPA · microservicios · contenedores en el repo · `spring-boot-devtools`.

---

## 4. Arquitectura: cómo se conecta todo

### Capas (paquete `com.devut`)

```mermaid
flowchart TB
    subgraph PRESENTACION["Presentación"]
        WEB["Navegador<br/>HTML + app.js + app.css"]
    end
    subgraph SERVIDOR["Servidor Spring Boot (Tomcat :8080)"]
        direction TB
        DS["DispatcherServlet<br/>(Spring MVC)"]
        CTRL["controller.PageController<br/>(único @Controller)"]
        SVC["service.*<br/>AuthService · EventService · EventRegistrationService<br/>ExperienceService · MediaStorageService"]
        REPO["repository.*<br/>Spring Data JPA (JpaRepository)"]
        JPA["Hibernate / JPA"]
        CFG["config.MediaStorageConfig<br/>+ application.properties + .env"]
    end
    subgraph DATOS["Datos"]
        DB[("Base de datos<br/>H2 | PostgreSQL | SQL Server")]
        FS["Disco local<br/>uploads/experiences"]
        CLD["Cloudinary<br/>(opcional, HTTPS)"]
    end
    WEB -->|"HTTP formularios + fetch JSON + cookie de sesión"| DS
    DS --> CTRL
    CTRL -->|"inyección de dependencias"| SVC
    SVC --> REPO
    REPO --> JPA
    JPA -->|"JDBC (driver incluido)"| DB
    SVC -.->|"imágenes"| FS
    SVC -.->|"imágenes"| CLD
    CFG -.->|"config"| SVC
    CFG -.->|"resource handler /uploads/experiences/**"| FS
    CTRL -->|"nombre de plantilla"| THY["Thymeleaf → HTML"]
    CTRL -->|"@ResponseBody / ResponseEntity"| JSON["JSON"]
    THY --> WEB
    JSON --> WEB
```

### Camino de UNA petición (paso a paso)

```mermaid
flowchart LR
    A["1. Navegador<br/>GET/POST/DELETE"] --> B["2. Tomcat embebido<br/>:8080"]
    B --> C["3. DispatcherServlet"]
    C --> D["4. PageController<br/>(mapeo de URL)"]
    D --> E["5. Revisa HttpSession<br/>(userEmail / isAdmin)"]
    E --> F["6. Service<br/>(lógica + @Transactional)"]
    F --> G["7. Repository JPA<br/>(SQL automático)"]
    G --> H["8. Hibernate → JDBC → DB"]
    H --> F
    F --> D
    D --> I{"¿Respuesta?"}
    I -->|"Página"| J["9a. Thymeleaf<br/>→ HTML"]
    I -->|"API"| K["9b. JSON<br/>@ResponseBody"]
    I -->|"redirect:/..."| L["9c. Redirección HTTP"]
```

### Roles de cada carpeta

| Carpeta / Archivo | Qué hace (simple) |
|---|---|
| `DevutApplication.java` | `main`; `@SpringBootApplication`; `SpringApplication.run`. |
| `controller/PageController.java` | **Único controlador.** Páginas + API JSON; sesión; `redirect:`; `ResponseEntity`. |
| `service/AuthService.java` | Login, registro, BCrypt, admin fijo, perfil, migración de contraseñas, memoria si no hay BD. |
| `service/EventService.java` | `findAll`, `findById`, **siembra** 4 eventos si vacío (`@PostConstruct` + `@Transactional`). |
| `service/EventRegistrationService.java` | Guardar/quitar/ver eventos (`@Transactional`); evita duplicados. |
| `service/ExperienceService.java` | Crear/borrar experiencias; llama a `MediaStorageService`; `@Transactional`. |
| `service/MediaStorageService.java` | Validar imagen; guardar en **Cloudinary** o **disco**; borrar. |
| `repository/*.java` | Interfaces `JpaRepository<..., Long>` + consultas por nombre. |
| `model/*.java` | Entidades JPA = tablas. |
| `dto/LoginResult.java` | `record(successful, admin, displayName, error)`. |
| `dto/EventForm.java` | `record(title, category, shortDescription, generalDescription, date, time, place, registrationUrl, whatsappUrl)`. **No se usa.** |
| `config/MediaStorageConfig.java` | Sirve `/uploads/experiences/**` desde la carpeta de subidas. |
| `resources/application.properties` | Configuración. |
| `resources/templates/*.html` | `auth`, `register`, `home`, `events`, `event-detail`, `experiences`, `dashboard`, `admin`, `fragments`. |
| `resources/static/{css,js,images}` | `app.css`, `app.js`, logos/banner. |

> **Inyección**: Spring crea una sola instancia de cada `@Service`/`@Repository` y la pasa por **constructor**. `PageController` recibe 5 dependencias. `EventRegistrationService`, `EventService`, `ExperienceService`, `AuthService`, `MediaStorageService` reciben las suyas. `MediaStorageConfig` lee `@Value("${app.media.upload-dir:...}")`. `MediaStorageService` lee `app.media.upload-dir` + `CLOUDINARY_*`.

---

## 5. Cómo se conecta a la base de datos

### Configuración real (`src/main/resources/application.properties`)

```properties
spring.datasource.url=${DB_URL:jdbc:h2:mem:devut;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE}
spring.datasource.username=${DB_USERNAME:sa}
spring.datasource.password=${DB_PASSWORD:}

spring.jpa.hibernate.ddl-auto=update
spring.jpa.show-sql=true

spring.thymeleaf.cache=false
server.port=8080
spring.web.resources.cache.cachecontrol.no-cache=true
spring.servlet.multipart.max-file-size=5MB
spring.servlet.multipart.max-request-size=5MB
app.media.upload-dir=${MEDIA_UPLOAD_DIR:uploads/experiences}
```

### Dos modos

```mermaid
flowchart TB
    APP["Spring Boot app<br/>:8080"]
    APP --> MODO{"¿Qué base?"}
    MODO -->|"NADA configurado<br/>(por defecto)"| H2["H2 EN MEMORIA<br/>jdbc:h2:mem:devut<br/>MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE<br/>user sa / sin pass<br/>tablas automáticas + 4 eventos<br/>se borra al apagar"]
    MODO -->|"DB_URL + DB_USERNAME + DB_PASSWORD<br/>o .env"| REAL["Base real"]
    REAL --> PG["PostgreSQL<br/>jdbc:postgresql://...<br/>(driver incluido; ej. Neon, sslmode=require)"]
    REAL --> MS["SQL Server / Azure SQL<br/>jdbc:sqlserver://...<br/>(mssql-jdbc incluido)"]
```

### Reglas de conexión (resumen)
- **URL**: `spring.datasource.url` = `${DB_URL: <H2 por defecto> }`. **Usuario/contraseña**: `DB_USERNAME`/`DB_PASSWORD` (o `sa` + vacío).
- **`.env`**: `spring-dotenv` carga `.env` en raíz; `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `CLOUDINARY_*`, `MEDIA_UPLOAD_DIR`. `.env`/`.env.local` **git-ignored**. (En este espacio hay un `.env` con credenciales; **no se muestran**.) `.env.example` se referencia en README pero **no existe**.
- **`.env` actual (nombres de clave, sin valores)**: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`, `CLOUDINARY_URL`, `DB_URL_UNPOOLED`, (`MEDIA_UPLOAD_DIR` **ausente** → default). **La app solo lee**: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`, `app.media.upload-dir`/`MEDIA_UPLOAD_DIR`, más propiedades `spring.*`. **`CLOUDINARY_URL` y `DB_URL_UNPOOLED` NO se usan** en el código (no rompen, pero no hacen nada). 
- **`.env` actual conecta a base real**: `DB_URL` = `jdbc:postgresql://...` (**PostgreSQL**, base `DevUT`; ssl/`channel_binding` en URL; no se imprime host/usuario/clave). Con `.env`, spring-dotenv conecta a esa base, **no a H2**. **No hay `MEDIA_UPLOAD_DIR`.**
- **Cloudinary ahora activo**: `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` presentes y no vacías → `MediaStorageService.cloudinary != null` → **imágenes a Cloudinary**, no disco. (`CLOUDINARY_URL` extra ignorada.)
- **Esquema**: **`ddl-auto=update`** (Hibernate crea/actualiza tablas). **Sin migraciones**. ⚠️ README dice Azure SQL con **`ddl-auto=none`** y "no se crean tablas ni datos" — **no coincide** con el código. `EventService` **sí** siembra eventos.
- **SQL visible**: `spring.jpa.show-sql=true`.
- **Transacciones**: `@Transactional` en servicios; `@Transactional` en `EventCommentRepository.deleteByIdAndEventIdAndAuthorUserId`.
- **Sesión**: **no en BD**; `HttpSession` en Tomcat.

---

## 6. Modelo de datos (tablas) + diagrama ER

El código JPA mapea **5 tablas**. En la **base de datos real conectada hay 6 tablas**: las 5 + **`experience_images`** (extra, **no mapeada por JPA**, ver más abajo). IDs autoincrementales (`IDENTITY` / `bigserial`). **Verificado con `information_schema` + `pg_constraint` en solo lectura.**

### Diagrama entidad-relación

```mermaid
erDiagram
    users ||--o{ event_comments : "autor"
    users ||--o{ experiences : "autor"
    users ||--o{ user_events : "guarda"
    events ||--o{ event_comments : "tiene"
    events ||--o{ user_events : "guardado por"

    users {
        long id PK
        string first_name
        string last_name
        string email UK
        string password
    }
    events {
        long id PK
        string title
        string category
        string date
        string time
        string place
        string description
        string accent
        string image_url
    }
    event_comments {
        long id PK
        string author
        string content
        long event_id
        long user_id FK
        datetime created_at
    }
    experiences {
        long id PK
        string author
        string content
        string image_url
        string media_type
        string storage_key
        long user_id FK
        datetime created_at
    }
    user_events {
        long id PK
        long user_id FK
        long event_id FK
        datetime saved_at
    }
```

### Campos detallados

| Tabla | Campos (columna) | Reglas / relaciones |
|---|---|---|
| **`users`** | `id`, `first_name`, `last_name`, `email`, `password` | `first_name/last_name/email/password` no nulos; `email` **único**; minúscula; `password` **BCrypt**. |
| **`events`** | `id`, `title`, `category`, `date`, `time`, `place`, `description`, `accent`, `image_url` | `description` ≤2000; **`date`/`time` son TEXTO**, no fechas reales; `accent` color CSS; `image_url` **no se usa**. `findByCategory` no se usa. |
| **`event_comments`** | `id`, `author`, `content`, `event_id`, `created_at`, `user_id` | `content` ≤2000; `user_id`→`users` `@ManyToOne(LAZY)`; `event_id` **campo simple (no FK)**; orden **recientes primero**. `authorDisplayName` = usuario actual o texto copiado. |
| **`experiences`** | `id`, `author`, `content`, `image_url`, `media_type`, `storage_key`, `created_at`, `user_id` | `content` ≤4000; `image_url` **código `@Column(columnDefinition="TEXT")`; en la BD real `varchar(255)`**; `user_id`→`users` LAZY; `/uploads/experiences/...` o `https://...cloudinary...`; `mediaType` **solo imágenes** (aunque la plantilla tenga rama `<video>`). |
| **`user_events`** | `id`, `user_id`, `event_id`, `saved_at` | **`UNIQUE(user_id, event_id)`**; `@ManyToOne(LAZY, optional=false)` a `users` y `events`; orden por `saved_at` desc. **No es inscripción real.** |

**"Mis cosas"**: `findByAuthorUserIdOrderByCreatedAtDesc` (mis experiencias), `findByUserIdOrderBySavedAtDesc` (mis eventos guardados), `findByEventIdOrderByCreatedAtDesc` (comentarios).

### Restricciones reales verificadas en BD (PostgreSQL `DevUT`)
| Tabla | PK | FK | UNIQUE / NOT NULL |
|---|---|---|---|
| `users` | `id` | — | `email` **UNIQUE** + NOT NULL; `first_name`,`last_name`,`password` NOT NULL. |
| `events` | `id` | — | (columnas nullable salvo `id`). |
| `event_comments` | `id` | `user_id`→`users(id)` | `event_id` **sin FK**; `event_id`,`user_id`,`author`,`content`,`created_at` nullable; `content`≤2000. |
| `experiences` | `id` | `user_id`→`users(id)` | `content`≤4000; `image_url` varchar255 real; resto nullable. |
| `user_events` | `id` | `user_id`→`users(id)`, `event_id`→`events(id)` | **UNIQUE(`user_id`,`event_id`)**; `saved_at` NOT NULL. |
| **`experience_images`** *(extra, no JPA)* | `id` | **`experience_id`→`experiences(id)`** | `image_url` **TEXT NOT NULL**; `display_order` **NOT NULL**; `media_type`,`storage_key` nullable. |

### ➕ Tabla extra `experience_images` (existe en BD, **no en el código**)
El modelo JPA **no** tiene entidad `@Entity`, ni `@JoinColumn`, ni `JpaRepository` para `experience_images`. Nada en `com.devut` la lee ni la escribe. `ddl-auto=update` **no la borra**. **Conteo actual: 0 filas.** Sirve (si algún día se usa) para varias imágenes por experiencia (`display_order`) además de `experiences.image_url`. **La app sigue guardando 1 imagen en `experiences.image_url`.**
```sql
experience_images(id PK, image_url TEXT NOT NULL, media_type varchar(255),
                  display_order int NOT NULL, storage_key varchar(255),
                  experience_id bigint NOT NULL → experiences(id))
```

### Estado real actual (solo lectura; sin PII ni secretos; no se imprimen hashes)
| Tabla | Filas ahora |
|---|---|
| `events` | **4** (mismo contenido que la siembra; `image_url` vacío; `id` 1–4) |
| `users` | **1** (contraseña **BCrypt `$2a$10$`**, longitud 60, matchea regex de la app; **no se imprime**; no se muestran nombre/email) |
| `event_comments` | **0** |
| `experiences` | **1** (`id=2`, **con imagen** `image/png`, `storage_key` presente, `user_id` presente, `created_at` 2026-12-04; **autor/no contenido secreto no se copia aquí**) |
| `user_events` | **0** |
| **`experience_images`** | **0** |
> **Seeding:** `events` ya tiene 4 → `EventService.seedShowcaseIfEmpty` **no inserta nada**. `users` con 1 **BCrypt** → `AuthService.afterPropertiesSet` **no re-encripta**. No se tocó nada.

---

## 7. Eventos: de dónde salen

`EventService` (`src/main/java/com/devut/service/EventService.java`):

- **`@PostConstruct seedShowcaseIfEmpty()`** + `@Transactional`: si `repository.count() == 0`, inserta **4 eventos** (no toca nada si hay datos; **no** pisa `id` manual; usa IDENTITY):

| id (según siembra) | Título | Categoría | Fecha | Hora | Lugar | Color `accent` |
|---|---|---|---|---|---|---|
| (auto) | **Data & AI Lima Meetup** | Datos e IA | Jue, 24 de abril | 7:00 p. m. | UTEC, Barranco | `#7557ff` |
| (auto) | **Cloud Native Lima** | Nube y DevOps | Sáb, 26 de abril | 10:00 a. m. | WeWork, Miraflores | `#1591e8` |
| (auto) | **Software Architecture Night** | Ingeniería de software | Mar, 29 de abril | 7:30 p. m. | PUCP, San Miguel | `#f97316` |
| (auto) | **Startup Talks Lima** | Emprendimiento y startups | Jue, 8 de mayo | 6:30 p. m. | CIDE PUCP, San Miguel | `#e84d8a` |

- `findAll()` → `/home` (primeros 3) + `/events` + `/admin`. `findById(id)`. Inexistente → `/events`.
- **Crear/editar/borrar eventos: NO implementado** (§15/§16).

---

## 8. Autenticación y sesión (simple pero sin Spring Security)

`AuthService` + `PageController`. **Sesión propia** (`jakarta.servlet.http.HttpSession`). **No** Spring Security filter chain, **no CSRF**, **no roles en BD**, **no rate-limit**, **no "recordarme"**, **no recuperación de contraseña**.

### Flujo de LOGIN (`POST /login`)

```mermaid
sequenceDiagram
    actor U as Usuario
    participant B as Navegador
    participant C as PageController
    participant A as AuthService
    participant DB as users (BD)
    U->>B: email/usuario + contraseña
    B->>C: POST /login (username,password)
    C->>A: authenticate(username,password)
    alt campos vacíos
        A-->>C: error "Ingresa tu usuario o correo." / "Ingresa tu contraseña."
        C-->>B: redirect /login?error=...
    else admin fijo
        Note over A: trim().toLowerCase(); "admin" o "admin@devut.test"
        A->>A: ¿password == "123456"?
        A-->>C: LoginResult(true, admin=true, "Admin", null)
        C->>C: session.displayName/isAdmin/userEmail
        C-->>B: redirect /admin
    else usuario BD
        A->>DB: findByEmail(normalizado)
        DB-->>A: User?
        A->>A: BCrypt.matches(password, hash)
        alt ok
            A-->>C: LoginResult(true, admin=false, nombre, null)
            C->>C: session attrs
            C-->>B: redirect /home
        else no
            A-->>C: "Usuario o contraseña incorrectos."
            C-->>B: redirect /login?error=...
        end
    end
```

### Flujo de REGISTRO (`POST /register`)

```mermaid
sequenceDiagram
    actor U as Usuario
    participant C as PageController
    participant A as AuthService
    participant DB as users
    U->>C: firstName,lastName,username(email),password,repeatedPassword
    C->>A: register(...)
    A->>A: nombre+apellido no vacíos
    A->>A: email no vacío + minúscula
    A->>A: contraseña ≥8 + mayúscula + número + símbolo
    A->>A: password == repeatedPassword
    A->>DB: findByEmail → ¿existe?
    alt ok
        A->>A: BCrypt.encode(password)
        A->>DB: save(User)
        A-->>C: success + displayName
        C->>C: session.invalidate()
        C-->>U: redirect /login
    else error
        A-->>C: mensaje en español
        C-->>U: redirect /register?error=...
    end
```

### Reglas clave

| Tema | Detalle según código |
|---|---|
| **Admin** | `admin` **o** `admin@devut.test` + `123456`. **No es fila en `users`.** `isAdmin=true`. `currentUserId` nulo. No persiste. No editable sin recompilar. |
| **Normalización** | `trim().toLowerCase()` en usuario/email. `userEmail` en sesión minúscula. |
| **Contraseña login** | Solo no vacía. BCrypt `matches`. |
| **Contraseña registro** | ≥8; `.*[A-Z].*`; `.*\d.*`; `.*[^A-Za-z0-9].*`; igual a `repeatedPassword`. |
| **BCrypt** | `BCryptPasswordEncoder`. **Legacy**: al arrancar, `afterPropertiesSet`, si `password` no matchea `\$2[aby]\$\d{2}\$[./A-Za-z0-9]{53}`, re-encripta y `saveAll`. |
| **Email único** | `users.findByEmail`. `@Column(unique=true)`. |
| **Sesión** | attrs **`displayName`**, **`isAdmin`**, **`userEmail`**. `session.invalidate()` en logout + tras registro. JSESSIONID. Sin timeout. |
| **currentUser** | cada request: `authService.findUserEntity(session.userEmail)`. |
| **API sin login** | **401** `{"error":"Debes iniciar sesión para realizar esta acción."}`. |
| **Perfil** `POST /profile` | `updateProfile`; no usar email de otra cuenta; actualiza sesión; `?profileUpdated=true|profileError=true`. |
| **Logout** `GET /logout` | invalidate + `/login`. (Admin usa `/login` por error.) |
| **Modo sin BD** | constructor sin args + `registeredUsers` (`ConcurrentHashMap`) para tests; en Spring real hay `UserRepository`. |
| **Login UI** | `auth.html` usa `<input type="email" required name="username">`. Backend acepta `admin`, **navegador no**. Usa `admin@devut.test`. |
| **No funciona** | Google, LinkedIn, "Olvidé contraseña". |

---

## 9. Pantallas (endpoints HTML)

`PageController` (`@Controller`). Nombre de plantilla → Thymeleaf. `redirect:`.

```mermaid
flowchart TB
    ROOT["GET /  → auth.html"]
    LOGIN["GET /login → auth.html"]
    PLOGIN["POST /login"]
    REG["GET /register → register.html"]
    PREG["POST /register"]
    HOME["GET /home → home.html"]
    EVENTS["GET /events → events.html"]
    DET["GET /event/{id} → event-detail.html"]
    EXP["GET /experiencias → experiences.html"]
    DASH["GET /dashboard → dashboard.html"]
    ADMIN["GET /admin → admin.html (isAdmin)"]
    PADMIN["POST /admin/events (no-op)"]
    PPROF["POST /profile"]
    OUT["GET /logout"]
    PROOT["POST /login"]:::dup

    ROOT --> LOGIN
    PLOGIN -->|"ok admin"| ADMIN
    PLOGIN -->|"ok"| HOME
    PREG --> LOGIN
    HOME --> EVENTS --> DET
    HOME --> EXP
    ADMIN --> PADMIN --> ADMIN
    DASH --> PPROF --> DASH
    OUT --> LOGIN
    classDef dup display:none
```

| Ruta | Resultado | Notas |
|---|---|---|
| `GET /` , `GET /login` | `auth.html` | `?error=`. |
| `POST /login` | redirect | §8. |
| `GET /register` | `register.html` | `?error=`. |
| `POST /register` | redirect | §8. |
| `GET /home` | `home.html` + `events` | primeros 3. Decoración. |
| `GET /events` | `events.html` + `events` | filtros JS. |
| `GET /event/{id}` | `event-detail.html` | `event`,`comments`,`eventSaved`,`currentUserId`. →`/events`. Hardcoded. |
| `GET /experiencias` | `experiences.html` | `experiences`,`currentUserId`. Ver sin login. |
| `GET /dashboard` | `dashboard.html` | `events`,`savedEvents`,`myExperiences`,`currentUserId`,`displayName`,`firstName`,`lastName`,`userEmail`. **Sin redirigir** si anónimo. `profileUpdated/profileError`. |
| `POST /profile` | redirect `/dashboard` | `firstName,lastName,email`. |
| `GET /admin` | `admin.html` | `isAdmin` else `/login`. `events`. |
| `POST /admin/events` | redirect `/admin?tab=list` | `isAdmin`. **No guarda.** |
| `GET /logout` | redirect `/login` | invalidate. |

**Fragments**: `fragments.html` → `navbar(page)`, `footer`. `th:replace`. **UI español**.

---

## 10. Mini-API JSON (el "backend" para el JavaScript)

`@ResponseBody` / `ResponseEntity`. **JSON**. Requieren **sesión** salvo indicado. Sin login → **401**. Sin CSRF. `app.js` usa `jsonRequest`.

### Experiencias

| Método | Ruta | Entrada | Salida |
|---|---|---|---|
| `POST` | `/api/experiences` | `multipart/form-data`: `content` (obligatorio); `media` (imagen opcional) | **200** `{id,author,content,imageUrl,mediaType,createdAt}` · **400** error · **500** `{error,technicalDetail}` · **401** |
| `DELETE` | `/api/experiences/{id}` | — | **204** · **403** no autor/no existe · **401** |

### Eventos guardados (`EventRegistrationService`, `@Transactional`)

| Método | Ruta | Salida |
|---|---|---|
| `POST` | `/api/events/{id}/registration` | **200** `{"saved":true}` · **404** evento inexistente · **401**. No duplica (`UNIQUE`). |
| `DELETE` | `/api/events/{id}/registration` | **204** · **401**. |

### Comentarios

| Método | Ruta | Entrada | Salida |
|---|---|---|---|
| `POST` | `/api/events/{id}/comments` | `content` form-urlencoded no vacío | **200** `{id,author,content,createdAt:"Ahora"}` · **400** · **401**. `createdAt=LocalDateTime.now()`. |
| `DELETE` | `/api/events/{eventId}/comments/{commentId}` | — | **204** · **403** no autor · **404** no evento · **401**. `deleteByIdAndEventIdAndAuthorUserId`. |

### Flujo visual: publicar una experiencia con imagen

```mermaid
sequenceDiagram
    actor U as Usuario
    participant JS as app.js
    participant C as PageController
    participant E as ExperienceService
    participant M as MediaStorageService
    participant DB as experiences
    participant S as Cloudinary / Disco

    U->>JS: "Publicar" + texto + imagen (≤5MB JPG/PNG/WEBP)
    JS->>JS: FormData; valida tipo/tamaño; preview
    JS->>C: POST /api/experiences (multipart)
    C->>C: currentUser(session)? else 401
    C->>E: create(user, content, media)
    E->>E: content no vacío
    opt imagen
        E->>M: store(media)
        M->>M: validar (no vacía, ≤5MB, MIME, magic bytes)
        alt Cloudinary
            M->>S: upload(folder=devut/experiences, resource_type=image, format=ext)
            S-->>M: secure_url, public_id
        else local
            M->>S: Files.copy → uploads/experiences/UUID.ext
        end
        M-->>E: StoredMedia(url,contentType,storageKey)
    end
    E->>DB: save(Experience)
    E-->>C: Experience
    C-->>JS: 200 JSON
    JS->>U: prepend tarjeta + limpiar modal
```

### Flujo visual: guardar / quitar evento

```mermaid
sequenceDiagram
    actor U as Usuario
    participant JS as app.js
    participant C as PageController
    participant R as EventRegistrationService
    participant DB as user_events
    U->>JS: clic "Guardar en mis eventos"
    JS->>C: POST /api/events/{id}/registration
    C->>C: login? else 401
    C->>R: add(user,eventId)
    R->>DB: evento existe? ya guardado?
    alt evento existe
        R->>DB: save (sin duplicar)
        C-->>JS: 200 {"saved":true}
    else no evento
        C-->>JS: 404
    end
    JS->>U: actualiza TODOS los botones del evento
    Note over JS,C: DELETE /api/events/{id}/registration → 204 (quitar)
```

### Flujo visual: comentar

```mermaid
sequenceDiagram
    actor U as Usuario
    participant JS as app.js
    participant C as PageController
    participant DB as event_comments
    U->>JS: escribir + "Comentar"
    JS->>C: POST /api/events/{id}/comments (content urlencoded)
    C->>C: login? + evento existe? + no vacío
    C->>DB: save(EventComment author=nombre, authorUser=user, createdAt=now)
    C-->>JS: 200 {id,author,content,createdAt:"Ahora"}
    JS->>U: prepend comentario + botón Eliminar (si es tuyo)
    Note over JS,C: DELETE /api/events/{eventId}/comments/{commentId} → 204 / 403
```

### Panel admin incompleto (honesto)

`POST /admin/events` revisa `isAdmin` y redirige; **no** `EventRepository.save`, no lee `title/category/...`, no guarda imagen (el `<input type=file>` **no tiene `name`**), **no** `param.saved`. `EventForm` **no se usa**. Editar/eliminar en admin **sin JS/endpoint**. Conclusión: **eventos solo por siembra o inserción directa en BD**.

---

## 11. Experiencias + imágenes (`MediaStorageService` + `MediaStorageConfig`)

### Flujo

```mermaid
flowchart TB
    IN["MultipartFile media"] --> V{"validate()"}
    V -->|"vacía"| E1["IllegalArgumentException: Selecciona una imagen..."]
    V -->|"> 5 MB"| E2["La imagen no puede superar los 5 MB."]
    V -->|"MIME no JPG/JPEG/PNG/WEBP"| E3["Formato no soportado..."]
    V -->|"magic bytes no coinciden"| E4["El contenido no coincide con su tipo MIME."]
    V -->|"ok"| Q{"¿Cloudinary activo?<br/>(3 claves no vacías)"}
    Q -->|"sí"| CLD["cloudinary.uploader().upload<br/>folder=devut/experiences<br/>resource_type=image<br/>format=png|webp|jpg<br/>secure=true"]
    CLD --> R1["StoredMedia(secure_url, contentType, public_id)"]
    Q -->|"no"| LOC["Files.createDirectories(localRoot)<br/>nombre = UUID + .ext<br/>target.startsWith(localRoot) ✓<br/>Files.copy"]
    LOC --> R2["StoredMedia(/uploads/experiences/archivo, contentType, archivo)"]
    R1 --> SAVE["Experience.imageUrl + mediaType + storageKey + content + author + createdAt → DB"]
    R2 --> SAVE
    SAVE --> VIEW["Thymeleaf <img>/<video> + app.js"]
```

### Validación (`validate`)
| Regla | Detalle |
|---|---|
| No vacía | `media.isEmpty()`. |
| Tamaño | `MAX_FILE_SIZE = 5*1024*1024`. Multipart 5MB + request 5MB. |
| MIME | `image/jpeg`, `image/jpg`, `image/png`, `image/webp`. (UI también limita.) |
| **Magic bytes** | PNG `89 50 4E 47 0D 0A 1A 0A`; WEBP `RIFF....WEBP`; JPEG `FF D8 FF`. |
| Extensión | `png` / `webp` / `jpg`. |
| Seguridad | nombre `UUID`; `target.startsWith(localRoot)`. |

### Almacenamiento
| Modo | Cuándo | Detalle |
|---|---|---|
| **Cloudinary** | `CLOUDINARY_CLOUD_NAME` + `CLOUDINARY_API_KEY` + `CLOUDINARY_API_SECRET` **no vacías** | `cloudinary-http44`; `secure=true`; `https`. `secure_url`, `public_id`. |
| **Disco local** | si no | `app.media.upload-dir` (`MEDIA_UPLOAD_DIR`, `uploads/experiences`, absoluta). `MediaStorageConfig` sirve `/uploads/experiences/**`. |
| `isExternalStorageEnabled()` | — | ¿Cloudinary? |

### Borrar
`mediaStorage.delete(StoredMedia)`: Cloudinary `destroy` si key empieza `devut/`; sino `Files.deleteIfExists`. **`catch (Exception ignored)`.** Al borrar experiencia se borra media + fila. Solo autor.

### Honesto
- `content` obligatorio. `author` = nombre copiado. `createdAt=now`. `@Transactional`.
- Plantilla tiene **`<video>` si `mediaType` empieza `video/`**, pero **solo imágenes** se guardan.
- `Event.imageUrl` no se usa. Admin no sube eventos.

---

## 12. Frontend: HTML + CSS + JavaScript

### Plantillas (`src/main/resources/templates`)
`auth`, `register`, `home`, `events`, `event-detail`, `experiences`, `dashboard`, `admin`, **`fragments`**. `th:` Thymeleaf. `th:replace="~{fragments :: navbar('...')}"`. `th:attr`. `session.*`. `app.css`, `app.js`. `lang="es"`. Logos en `/images`. Cache off. `?v=`.

### `app.js` (todo al `DOMContentLoaded`)
- `jsonRequest(url, options)`; `fetch`; error JSON; 204→null.
- Menú móvil; ver/ocultar contraseña; **reglas contraseña en vivo**.
- **Filtrar eventos** (texto + categoría); contador.
- **Filtrar experiencias**; contador.
- **Modal publicar**: `FormData`, `content`, `media`, tipo/tamaño, `createObjectURL`, `revokeObjectURL`, preview, `POST`, `createPostElement`, `prepend`.
- **Borrar experiencia** `confirm` + `DELETE`; quitar del DOM.
- **Borrar comentario** `confirm` + `DELETE`.
- **Guardar/quitar evento** `POST/DELETE`, actualiza todos los `[data-save-event]`.
- **Comentar** `URLSearchParams`, `POST`, prepend; **form-urlencoded**.
- **Editar perfil**: `fetch` POST `URLSearchParams`, `X-Requested-With`, seguir `redirected`.
- **Admin tabs**; `?tab=list`.
- Seguridad: `textContent` (no inyectar HTML de datos).

### Estáticos
`/css/app.css`, `/js/app.js`, `/images/{BannerPagina.png,devut-emblem.png,devut-wordmark.png}`, `/uploads/experiences/**`. Sin service worker, sin PWA.

---

## 13. Cómo ejecutar (README + código)

```bash
mvn spring-boot:run
# abrir http://localhost:8080
```

- **Java 21 + Maven**. `@SpringBootApplication`. Puerto **8080**.
- **Admin**: `admin` / `123456` (README) o `admin@devut.test` / `123456`. Login UI `type=email`.
- **Sin configurar**: H2 memoria + `ddl-auto=update` + **4 eventos** + tablas. Se pierde al apagar. `spring-dotenv` carga `.env` si existe → **conectaría a la base real** indicada.
- **Base real**: `.env` o env vars `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`. PostgreSQL / SQL Server incluidos. Azure SQL README `ddl-auto=none` (ajustar; código `update`). `.env.example` ausente. No subas `.env`. 
- **Imágenes**: `CLOUDINARY_*` opcionales; `MEDIA_UPLOAD_DIR`. 5MB.
- **Tests**: `mvn test`. 
- **Nota**: README "migrada a Spring Boot 3, Spring MVC, Thymeleaf, Spring Data JPA y Hibernate" + sección Azure SQL.

---

## 14. Pruebas automáticas (`src/test`)

| Clase | Qué prueba | Resultado |
|---|---|---|
| `AuthServiceTests` | admin `admin`/`123456`; campos; registro+login; **BCrypt**; **migración texto→BCrypt**; Mockito `UserRepository`. | **5** ✅ |
| `MediaStorageServiceTests` | PNG local → URL `/uploads/experiences/`, archivo, `delete`; MIME `image/gif` rechazado; `@TempDir`. | **2** ✅ |
| `DevutApplicationTests` | `@SpringBootTest contextLoads`. Necesita BD. | (no lo corrí para no tocar BD real) |

**Ejecutado por mí** (sin tocar base de datos):
```
mvn test -Dtest=AuthServiceTests,MediaStorageServiceTests -DfailIfNoTests=false
→ Tests run: 7, Failures: 0, Errors: 0, Skipped: 0
→ BUILD SUCCESS
```
(Avisos Mockito self-attaching / agente dinámico JDK, no errores. Un test tiene caracteres raros "contraseña" pero compara con la constante generada; pasa.)

---

## 15. Resumen visual: qué funciona, qué es parcial, qué no hace nada

```mermaid
pie showData
    title Cobertura funcional (aproximada)
    "Funciona de verdad" : 55
    "Parcial / con partes decorativas" : 25
    "No hace nada / no persiste" : 20
```

### ✅ Funciona de verdad
- Servir app Spring Boot :8080; páginas Thymeleaf; estáticos.
- H2 por defecto + tablas + **4 eventos**; PostgreSQL/SQL Server por `DB_URL` + `.env`.
- Login/logout; registro; **BCrypt**; **migración texto→BCrypt**; reglas; email único; editar perfil.
- Admin **acceso** con sesión.
- Ver eventos; detalle; comentarios CRUD propios; **guardar eventos**.
- **Experiencias**: publicar texto+imagen; feed; borrar propio.
- **Imágenes**: validación; **Cloudinary** o disco; borrado; 5MB; servir `/uploads/experiences/**`.
- API JSON + 401/403/404/400/204/200.
- JS: filtros, modales, API, admin tabs.
- Tests (7 unitarias).

### ⚠️ Parcial / con partes decorativas
- `/dashboard` sin proteger; admin enlace `/login`.
- Login `type=email` + `admin`.
- Evento: fechas texto; `imageUrl` sin uso; placeholders; hardcoded.
- Experience `<video>` vs solo imágenes.
- Home/dashboard/feed: contadores, WhatsApp, comunidad, categorías, mapa, organizador, "gratuita", footer, social, "olvidé", etc. **decorativos**.
- `EventForm` definido no usado.
- `@PostConstruct` seed solo si vacío.
- `EventComment.event_id` no FK.
- `spring-dotenv` + `.env`; `.env.example` ausente; `cookies.txt` en git no usado.
- README vs `ddl-auto` / `.env.example`.
- `.agents`, `skills-lock`, `.github/modernize`, `target` no son app.

### 🚧 No hace nada / no persiste
- **`POST /admin/events` no crea evento.** 
- Admin **editar/eliminar** no conectado. 
- Admin imagen `<input>` sin `name`. 
- `param.saved` nunca. 
- `EventRepository.findByCategory`, `EventService` extras, `Event.imageUrl`, `Experience.mediaType video`, `LoginResult` nada nuevo… 
- WhatsApp / social / comunidad / olvidé contraseña / footer / mapa / recuperación: **sin backend**.
- `cookies.txt`, `EventForm`, no-op `addEvent`.

---

## 16. Discrepancias honestas y cosas incompletas

1. **README `ddl-auto=none` vs código `update`.** 
2. **README `.env.example` no existe** (git `D`). 
3. **README `admin/123456` + `type=email`.** Usar `admin@devut.test`. 
4. **`POST /admin/events` no-op.** `EventForm` no usado. Admin no persiste. 
5. **`Event.imageUrl` no se llena.** 
6. **`mediaType.startsWith('video/')` vs solo imágenes.** 
7. **`cookies.txt` tracked + no usado.** No muestro contenido. 
8. **`.env` en espacio con secretos** + gitignore; no imprimir. `.env` con 9 claves: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET`, `CLOUDINARY_URL`, `DB_URL_UNPOOLED`. **`CLOUDINARY_URL` y `DB_URL_UNPOOLED` no se usan**. `MEDIA_UPLOAD_DIR` ausente. 
9. **`event_id` comentarios no FK.** 
10. **Eventos demo fechas texto.** 
11. **Sin CSRF / Spring Security completo / `isAdmin` manual / `/dashboard` pública.** 
12. **Admin no es usuario BD; `currentUserId` nulo.** 
13. **`spring.jpa.show-sql=true`.** 
14. **`experiences.html` `?v=...` + no-cache.** 
15. **`event-detail` hardcoded.** 
16. **Skills `.agents`/`skills-lock` + `.github/modernize` + `target`.** No runtime. 
17. **H2 `MODE=PostgreSQL` + drivers PG/SQLServer + Azure README.** 
18. **`spring.thymeleaf.cache=false`, `no-cache`.** 
19. **🗄️ Base de datos real verificada (solo lectura):** PostgreSQL base `DevUT`. **6 tablas** (5 JPA + **`experience_images`** no mapeada, vacía, FK→experiences, `image_url` TEXT NOT NULL + `display_order` NOT NULL). `experiences.image_url` **real `varchar(255)`** vs código `TEXT`. FKs reales (incl. `event_comments.user_id`→users; `event_id` sin FK; `experiences.user_id`→users; `user_events` UNIQUE; `experience_images.experience_id`→experiences). `users.email` UNIQUE. **Conteos: events=4, users=1 (BCrypt `$2a$10$`, no se imprime), event_comments=0, experiences=1 (imagen PNG + storage_key + user), user_events=0, experience_images=0.** Seeding ya no actúa; no re-encripta. **No se escribió nada.** 
19. **No verifiqué app vs BD real / Cloudinary** para no escribir. **Sí verifiqué compilación + 7 tests.** 
20. **`AuthServiceTests` encoding** ("contraseña" raro) pero pasa. 

---

## 17. Qué verifiqué

- ✅ Leí **todo** `src/main/java`, `src/test`, `pom.xml`, `application.properties`, `README`, `.gitignore`, `.env`, templates, `app.js`, `app.css`, `fragments`, configs, `EventForm`, `LoginResult`, tests, `.agents`, `skills-lock`, `.github`, `.vscode`.
- ✅ **Ejecuté** `mvn test -Dtest=AuthServiceTests,MediaStorageServiceTests -DfailIfNoTests=false` → **7/7**, `BUILD SUCCESS`.
- ✅ Compilación Maven + Java 21 + Maven 3.9.15.
- ❌ No arranqué app vs Neon/Azure/SQL Server. No subí a Cloudinary. No creé secretos. No muestro secretos.
- ❌ No corrí `DevutApplicationTests.contextLoads` (no tocar BD).
- ✅ **🗄️ Verifiqué la base de datos REAL conectada (`.env`, PostgreSQL `DevUT`) en SOLO LECTURA** con `psql` + `default_transaction_read_only=on`: `information_schema` (6 tablas + columnas), `pg_constraint` (PK/FK/UNIQUE/NOT NULL), conteos, esquema; sin imprimir secretos ni PII ni hashes. Ver §5/§6. 
- ❌ **No arranqué la app contra la BD real** (evitar `ddl-auto=update` + `@PostConstruct` siembra + `afterPropertiesSet` escrituras). No subí a Cloudinary. No creé secretos. No muestro secretos. 
- **Lo inferido** de plantillas/JS está marcado. **Lo leído** en Java está marcado. **Lo verificado en BD** está marcado.

---

## Glosario simple

| Palabra | En este proyecto |
|---|---|
| **Spring Boot** | Arranca servidor + configura todo. |
| **Controller** | `PageController`, recibe HTTP. |
| **Service** | Lógica. |
| **Repository** | Acceso a tablas (JPA). |
| **Entity** | `User/Event/...` = tabla. |
| **DTO** | `LoginResult`, `EventForm`, JSON. |
| **Thymeleaf** | HTML + datos. |
| **JPA/Hibernate** | Objetos ↔ SQL. |
| **JDBC** | Cable a BD. |
| **H2 / PostgreSQL / SQL Server** | BD. |
| **BCrypt** | Contraseña no reversible. |
| **HttpSession** | Sesión (`JSESSIONID`, `userEmail`, `isAdmin`, `displayName`). |
| **Multipart** | Subir archivo. |
| **Cloudinary** | Imágenes en nube. |
| **`.env` + spring-dotenv** | Secretos/config fuera del código. |
| **`@Transactional`** | Todo o nada. |
| **`@PostConstruct`** | Al iniciar, sembrar. |
| **Mermaid** | Diagramas en texto. |

---

*Documento generado para explicar DEVUT con palabras simples y cosas visuales. No contiene secretos.*
