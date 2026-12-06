# DEVUT — Rendimiento y concurrencia (Ronda 2: 25 / 50 / 100 usuarios)

**Fecha:** 5 dic 2026
**Alcance:** profundizar **solo** en rendimiento y concurrencia, sin modificar código funcional.
**Base:** informe previo `EVALUACION_DEVUT.md` (Ronda 1) y el mismo entorno local (VS Code / PowerShell / Node / JDK 21 / PostgreSQL 17).
**Regla:** todo lo que sigue son **mediciones ejecutadas**; lo no medido se declara como límite. No se conectó nada a Neon ni a Cloudinary reales.

> **Nota de vigencia (5 dic 2026, posterior a las mediciones):** el repositorio actual ya incorpora **paginación en `/experiencias`** (10 + “Cargar más”) y el `pom` declara **Java 21**. Las cifras de `/experiencias` describen el código evaluado, no el actual. Siguen vigentes la carrera de `EventRegistrationService.add`, los comentarios sin paginar, `show-sql=true` y el techo de login por BCrypt. Estado actual: `COMO_FUNCIONA_DEVUT.md`.

---

## 1. Resumen ejecutivo

1. **Se reprodujo el defecto de concurrencia** de `EventRegistrationService.add` (comprobar-y-insertar sin captura): con 100 peticiones simultáneas del **mismo usuario/evento** se obtuvieron **6 % y 9 % de HTTP 500** (`duplicate key ... uk80kr3p4p52i34u1mi2cc5lhcl`); con POST/DELETE alternados sobre el mismo registro, **15,5 %–17,8 %** de 500. También se reprodujo en **H2** (1/50 = 2 %), así que **no es un problema de PostgreSQL**: es lógica de aplicación.
2. **El techo de lectura** en esta máquina es **≈300–440 req/s** para páginas estáticas y **≈125–150 req/s** en carga mixta; a partir de 50–100 concurrentes la latencia crece de forma casi lineal (cola), no hay errores.
3. **`/experiencias` no escala con el volumen de datos**: con 0 publicaciones 350 req/s (135 ms); con 100 publicaciones **13 req/s (3.412 ms)** en modo dev. En el **jar empaquetado** el efecto se reduce pero sigue: 432 → 81 req/s (111 → 542 ms). Causa: se renderizan **todas** las publicaciones (sin paginación); el coste es CPU de Thymeleaf, no la base de datos (PostgreSQL < 1 % de un núcleo en lectura limpia).
4. **`/event/1`** con 500 comentarios baja de 365 a 63 req/s y de 132 a 710 ms (misma causa: sin paginación).
5. **`spring.jpa.show-sql=true`** (valor por defecto del proyecto) **duplica** la latencia de lectura con el jar (386 → 194 req/s; 251 → 498 ms a 100 concurrentes) y satura el log (≈6.100 líneas SQL en 2.400 peticiones).
6. **Login (BCrypt) está limitado a ≈36–38 logins/s** con independencia de la concurrencia (25/50/100): la latencia pasa de 664 ms a 2.558 ms porque las peticiones hacen cola. Un flujo de sesión completo (login CSRF + dashboard + logout) rinde **≈23 flujos/s** (PG) y **≈31 flujos/s** (H2).
7. **H2 y PostgreSQL dan resultados casi idénticos** en lectura (414 vs 398 req/s a 100) y en el bug de concurrencia (2 % vs 1–9 %). La diferencia real la marca la CPU de la aplicación, no el motor SQL.
8. **CPU/memoria**: con 100 concurrentes mixtos la JVM usa ≈4–4,8 núcleos (25–30 % de una máquina de 16 hilos), 360–505 MB de working set, heap usado ≈143 MB de 200 MB; PostgreSQL usa < 1–8 % de un núcleo y ≈290 MB. **El cuello de botella es la aplicación (renderizado), no la BD.**

---

## 2. Restricciones cumplidas

- **No** se modificó código fuente, `pom.xml`, configuración ni plantillas del proyecto (`git status` solo muestra la documentación `COMO_FUNCIONA_*` y el informe; nada en `src/`).
- **No** se desplegó nada; **no** se usaron servicios externos; **no** se instaló ninguna herramienta.
- **No** se tocó Neon: esta ronda no abrió conexión a Neon. Tampoco Cloudinary (variables vacías + copia sin `.env`).
- **No** se alteraron datos reales. Todo se ejecutó sobre una **copia temporal** de la app y **bases desechables** en `C:\Users\Fabian Dc\AppData\Local\Temp\opencode`.
- Los scripts de carga y los resultados viven **fuera del proyecto** (temporales).
- El servidor de aplicaciones de evaluación y el clúster PostgreSQL temporal quedaron **detenidos** al terminar.

---

## 3. Entorno y método

### 3.1 Hardware / software

| Elemento | Valor |
|---|---|
| CPU lógica | **16** |
| RAM | **13,8 GB** |
| SO | Windows (PowerShell 5.1) |
| JDK de ejecución | **JDK 21.0.10** (el `pom` declara Java 25; se compiló con `-Dmaven.compiler.release=21`) |
| App | Spring Boot 3.4.1, Tomcat embebido |
| Cliente de carga | **Node.js 24** (`fetch`/undici), script temporal |
| PostgreSQL | **17.9** local temporal (`initdb`, puerto **55432**, `shared_buffers=128MB`, `max_connections=100`, autenticación `trust`, solo `127.0.0.1`) |
| H2 | **2.3.232**, archivo local, `MODE=PostgreSQL`, `DATABASE_TO_LOWER=TRUE`, `AUTO_SERVER=TRUE` |

### 3.2 Dos formas de ejecutar la misma app

| Variante | Cómo | JIT | Uso en este informe |
|---|---|---|---|
| **dev** | `mvn spring-boot:run` (como en la Ronda 1) | **C1 only** (`-XX:TieredStopAtLevel=1`) | Series principales 25/50/100 (comparables con la Ronda 1) |
| **jar** | `mvn package -DskipTests` + `java -jar` | **C1+C2 (normal)** | Comprobación de que los hallazgos no son solo del modo dev |

> El modo `spring-boot:run` es **pesimista** para páginas grandes: multiplica por ~6–8 el coste de renderizar 100 publicaciones. Por eso se reportan ambas variantes donde importa.

### 3.3 Bases de datos: qué representa cada una

| | H2 (archivo) | PostgreSQL 17.9 (clúster temporal) |
|---|---|---|
| Motor real | H2 2.3.232 en modo PostgreSQL | **PostgreSQL real**, MVCC, índices y bloqueos reales |
| Esquema | Hibernate `ddl-auto=update` | Hibernate `ddl-auto=update` |
| Datos | desechables | desechables |
| Representa a Neon | **No** | **Parcialmente** (mismo motor, sin pooling de Neon, sin latencia de red, sin su configuración) |

**Hallazgo colateral (Flyway):** en una base PostgreSQL **vacía**, `SPRING_FLYWAY_ENABLED=true` **falla**: `V3__add_admin_role_to_users.sql` hace `ALTER TABLE users` cuando `users` aún no existe (la crea JPA), y `V4` no es idempotente (`ADD COLUMN role`, `DROP COLUMN is_admin`). Las migraciones **no pueden arrancar una BD desde cero**; dependen del esquema creado por Hibernate. Por eso la BD PostgreSQL de prueba se creó con `ddl-auto=update` (igual que H2) y **no** con Flyway. En Neon el historial ya existía (`flyway_schema_history=5`), lo que ocultaba el problema.

### 3.4 Usuarios y sesiones

- **5 usuarios reales** (`load1..load5@example.test`, rol `USER`) insertados en la BD desechable con el **mismo hash BCrypt** del admin de evaluación (contraseña `EvalPass123!`). No se crearon por registro web (bloqueado por SMTP), sino en la BD de prueba.
- **JWT**: cada worker usa el token de uno de los 5 usuarios (login previo, **no medido**).
- **Sesiones**: cada worker mantiene su propio `JSESSIONID` + `XSRF-TOKEN` y ejecuta el flujo real `GET /login → POST /login (+X-XSRF-TOKEN) → GET /dashboard → GET /logout`.
- **Anónimo**: páginas públicas sin credenciales.

### 3.5 Generador de carga

Script temporal `loadtest.mjs` (fuera del proyecto):

- **Pool de workers**: N workers en paralelo, cada uno con M iteraciones secuenciales (conexiones HTTP reutilizadas).
- **Calentamiento** no medido antes de cada escenario (JIT/clases/pool), salvo en pruebas de carrera (donde el calentamiento consumiría la carrera).
- **Métricas por petición**: `avg`, `min`, `p90`, `p95`, `max`, tasa de error y distribución de códigos HTTP.
- **Escenarios**: `read` (4 páginas), `read-exp`, `read-event`, `read-home`, `mixed`, `login`, `session`, `race-registration`, `race-toggle`, `race-comment`, `race-experience`.
- **Mixto**: 40 % páginas públicas, 15 % dashboard (JWT), 15 % login, 12 % comentario, 10 % publicar+borrar experiencia, 8 % guardar/quitar asistencia.
- **Muestreo de recursos** cada 200 ms: CPU y memoria de la JVM y del clúster PostgreSQL (procesos hijos del postmaster temporal).

### 3.6 Limpieza entre corridas

Antes de cada serie se borraban comentarios/experiencias/registros de prueba (`content LIKE 'load-%' | 'race-%' | 'scale-%'`). Aun así, el estado exacto entre corridas no es idéntico; se indica cuando el volumen de datos afecta al resultado.

---

## 4. Resultados medidos

### 4.1 Lectura pura — PostgreSQL, modo dev (4 páginas: `/home`, `/events`, `/event/1`, `/experiencias`)

| Conc. | Peticiones | req/s | avg | min | p90 | p95 | max | Errores |
|---:|---:|---:|---:|---:|---:|---:|---:|---:|
| 25 | 300 | 293,9 | 81,1 ms | 21,5 | 115,1 | 131,3 | 164,7 | 0 % |
| 50 | 600 | 350,3 | 137,1 ms | 17,8 | 186,9 | 217,0 | 273,7 | 0 % |
| 100 | 1.200 | 397,6 | 240,1 ms | 21,9 | 322,9 | 409,5 | 519,7 | 0 % |
| 100 (2.ª corrida, BD limpia) | 1.200 | 437,4 | 216,9 ms | 20,0 | 314,5 | 356,1 | 488,2 | 0 % |

Lectura con 1 usuario (20 muestras, recién arrancada la app): avg **148,7 ms**, min 23,3, p90 392, p95 418 — incluye efectos de calentamiento; el mínimo (23 ms) es el orden de magnitud real de una página sin carga.

### 4.2 Carga mixta — PostgreSQL, modo dev

| Conc. | req/s | avg | min | p90 | p95 | max | Errores |
|---:|---:|---:|---:|---:|---:|---:|---:|
| 25 | 126,5 | 156,7 ms | 15,8 | 346,9 | 367,9 | 467,8 | 0 % |
| 50 | 146,9 | 306,8 ms | 13,6 | 574,8 | 661,0 | 1.140,5 | 0 % |
| 100 | 129,3 | 695,1 ms | 17,4 | 1.436,8 | 1.638,2 | 2.377,2 | **0,08 %** (1/1.200) |
| 100 (repetición, BD limpia) | 124,0 | 734,4 ms | 19,8 | 1.429,8 | 1.762,3 | 2.982,7 | 0 % |

Desglose por operación a **100 concurrentes** (primera corrida):

| Operación | n | avg | p95 | Errores |
|---|---:|---:|---:|---:|
| `GET /home` | 131 | 360 ms | 524 | 0 |
| `GET /events` | 103 | 388 ms | 476 | 0 |
| `GET /event/1` | 122 | 422 ms | 589 | 0 |
| `GET /experiencias` | 129 | 419 ms | 591 | 0 |
| `GET /dashboard` (JWT) | 188 | 712 ms | 1.090 | 0 |
| `POST /api/auth/login` | 193 | 669 ms | 864 | 0 |
| `POST comment` | 124 | 701 ms | 909 | 0 |
| `POST/DELETE registration` | 91 | 1.346 ms | 1.948 | **1 × 500** |
| `POST+DELETE experience` | 119 | 1.420 ms | 1.919 | 0 |

La escritura de asistencia es la más lenta (dos peticiones internas + contención); el 500 es la carrera descrita en §5.

### 4.3 Login y flujo de sesión — PostgreSQL, modo dev

**`POST /api/auth/login`** (5 usuarios, token JWT):

| Conc. | n | logins/s | avg | min | p90 | p95 | max |
|---:|---:|---:|---:|---:|---:|---:|---:|
| 25 | 200 | 35,9 | 664,2 ms | 270,0 | 808,1 | 923,7 | 1.246,6 |
| 50 | 400 | **36,6** | 1.286,3 ms | 268,3 | 1.402,5 | 1.413,2 | 2.411,0 |
| 100 | 800 | **36,4** | 2.557,9 ms | 270,3 | 2.816,0 | 2.835,9 | 5.290,6 |

→ **Rendimiento plano ≈36 logins/s** (BCrypt es CPU-intensivo): más concurrencia **no** aumenta el throughput, solo la cola.

**Flujo de sesión completo** (4 peticiones por muestra: GET login, POST login con CSRF, dashboard, logout):

| Conc. | Flujos | flujos/s | avg por flujo | min | p90 | p95 | max |
|---:|---:|---:|---:|---:|---:|---:|---:|
| 25 | 125 | 23,3 | 1.045,6 ms | 602,4 | 1.268,9 | 1.285,6 | 1.680,5 |
| 50 | 250 | 23,8 | 2.045,5 ms | 663,1 | 2.470,1 | 2.722,4 | 3.231,4 |
| 100 | 500 | 23,2 | 4.217,7 ms | 1.774,9 | 4.826,0 | 5.253,8 | 6.399,5 |

→ Mismo patrón: **≈23 flujos/s** de techo, latencia proporcional a la cola. Sin errores de CSRF ni de sesión.

### 4.4 H2 vs PostgreSQL (misma app, mismo generador)

| Escenario | H2 | PostgreSQL |
|---|---|---|
| Lectura 25 | 243,0 req/s · 99,8 ms · p95 159,9 | 293,9 req/s · 81,1 ms · p95 131,3 |
| Lectura 50 | 341,4 · 137,4 · 227,0 | 350,3 · 137,1 · 217,0 |
| Lectura 100 | 414,0 · 228,9 · 386,8 | 397,6 · 240,1 · 409,5 |
| Mixto 25 | 131,1 · 166,4 · 408,3 · **0,33 % err** | 126,5 · 156,7 · 367,9 · 0 % |
| Mixto 50 | 149,3 · 293,4 · 599,6 | 146,9 · 306,8 · 661,0 |
| Mixto 100 | 152,2 · 584,5 · 1.367,0 | 129,3 · 695,1 · 1.638,2 |
| Login 100 | 37,9/s · 2.468,6 ms | 36,4/s · 2.557,9 ms |
| Sesión 100 | 31,9 flujos/s · 3.059 ms | 23,2 flujos/s · 4.218 ms |
| 100 publicaciones `/experiencias` (c=50) | 12,7 req/s · 3.519 ms | 13,1 req/s · 3.412 ms |
| Carrera de asistencia | 1/50 = **2 % 500** | 1–9 % 500 (según corrida) |

**Conclusión:** H2 es ligeramente más rápido en escritura/sesión (sin salto de red ni proceso aparte), pero **el comportamiento funcional y los cuellos de botella son los mismos**. Las pruebas con PostgreSQL sí representan el motor real (MVCC, restricciones, bloqueos), aunque **no** representan la red, el pooling ni la escala de Neon.

### 4.5 Jar empaquetado (C2) — contraste con modo dev

| Escenario (100 conc.) | dev (spring-boot:run) | jar (`java -jar`) |
|---|---|---|
| Lectura pura | 397,6 req/s · 240 ms · p95 410 | **383–386 req/s · 251 ms · p95 381–432** |
| Mixto | 129,3 · 695 ms · p95 1.638 | **100,4 · 896 ms · p95 2.080** |
| Login | 36,4/s · 2.558 ms | **41,3/s · 2.266 ms** |
| `/experiencias` 100 posts (c=50) | 13,1 req/s · 3.412 ms | **81,4 req/s · 542 ms** |

→ El modo dev **exagera** el coste de las páginas con muchas publicaciones (C1 vs C2), pero **el problema de fondo persiste** en el jar: 432 → 81 req/s al pasar de 0 a 100 publicaciones.

### 4.6 Concurrencia y carreras — resultados detallados

**Registro de asistencia (`POST /api/events/1/registration`), 5 usuarios, 1 petición por worker:**

| Conc. | PostgreSQL | H2 |
|---:|---|---|
| 25 | 23×200, **2×500 (8 %)** | 25×200 (0 %) |
| 50 | 50×200 (0 %) | 49×200, **1×500 (2 %)** |
| 100 | 99×200, **1×500 (1 %)** | 100×200 (0 %) |

**Mismo usuario, 100 peticiones simultáneas (PostgreSQL):** 94×200 + **6×500 (6 %)**; repetición: 91×200 + **9×500 (9 %)**.

**POST/DELETE alternados sobre el mismo registro (1 usuario, 100 workers × 6 iteraciones = 600 ops, PostgreSQL):**

| Repetición | 200 | 204 | **500** | Tasa 500 |
|---|---:|---:|---:|---:|
| 1 | 213 | 280 | **107** | **17,8 %** |
| 2 | 255 | 240 | **105** | **17,5 %** |
| 3 | 248 | 259 | **93** | **15,5 %** |

**Comentarios (`POST /api/events/1/comments`), 100 simultáneos:** 100×200, 100 filas creadas, **0 errores**.
**Experiencias (`POST /api/experiences` sin imagen), 100 simultáneos:** 100×200, 100 filas, **0 errores**.

**Log del servidor:** más de **576 líneas** `duplicate key value violates unique constraint "uk80kr3p4p52i34u1mi2cc5lhcl"` en una sola instancia de prueba (incluye las series de carrera y la mixta). El 500 expone el error de clave duplicada.

### 4.7 Volumen de datos: el problema de no paginar

**`/experiencias` a 50 concurrentes (modo dev):**

| Publicaciones en BD | req/s | avg | p95 | max |
|---:|---:|---:|---:|---:|
| 0 | 350,1 | 134,9 ms | 202,5 | — |
| 10 | 103,4 | 455,2 ms | 527,6 | — |
| 30 | 40,7 | 1.159,7 ms | 1.276,4 | — |
| 100 | **13,1** | **3.411,6 ms** | 3.828,4 | 4.611,5 |

**Mismo escenario, H2 (modo dev):** 0 → 231,3 req/s / 205,6 ms; 100 → **12,7 req/s / 3.519,5 ms** (p95 3.987; max 6.314). **El colapso es idéntico**, luego es de la aplicación.

**Jar (C2), `/experiencias` a 50 concurrentes:** 0 → 432 req/s / 111 ms; 100 → **81,4 req/s / 542 ms** (p95 713; max 1.101). Mejora mucho, pero sigue siendo **5,3× menos throughput y 4,9× más latencia**.

**`/event/1` a 50 concurrentes (modo dev):**

| Comentarios | req/s | avg | p95 | max |
|---:|---:|---:|---:|---:|
| 0 | 365,4 | 131,7 ms | 188,2 | — |
| 500 | **62,8** | **710,2 ms** | 827,0 | 1.028,1 |

**Causa medida:** la CPU de PostgreSQL durante la lectura limpia a 100 concurrentes fue **≈0,8 % de un núcleo**, mientras la JVM consumía **≈174 % de núcleo**. El coste está en **Thymeleaf/objetos por publicación**, no en SQL. `ExperienceRepository.findAll...` usa `@EntityGraph` (evita N+1), pero **trae y renderiza todas las filas**; no hay `Pageable` ni límite.

### 4.8 Impacto de `spring.jpa.show-sql` (valor por defecto del proyecto)

Con **jar** y BD limpia, 100 concurrentes:

| Escenario | show-sql = ON | show-sql = OFF |
|---|---|---|
| Lectura | **193,8 req/s · 498 ms · p95 800** | **386,5 req/s · 251 ms · p95 381** |
| Mixto | 103,0 req/s · 894 ms · p95 2.080 | 100,4 req/s · 896 ms · p95 2.080 |

→ En lectura **duplica** la latencia y reduce a la mitad el throughput; en mixto queda enmascarado por BCrypt/renderizado. Se registraron **6.097 líneas SQL** durante las dos corridas.

### 4.9 CPU y memoria (muestreo cada 200 ms)

| Escenario | CPU app | Working set app | Heap | CPU PostgreSQL | Memoria PostgreSQL |
|---|---|---|---|---|---|
| Mixto 100 (dev, PG) | 26,6 % máquina = **425 % de 1 núcleo** | pico **360,5 MB** | — | ~0,5 % máquina / 7,8 % de 1 núcleo | ~290 MB (suma de procesos) |
| Lectura 100 (dev, PG) | 10,9 % = **174 % de 1 núcleo** | pico 400,2 MB | usado **143–146 MB** de 200 MB; metaspace 79 MB | **0,8 % de 1 núcleo** | — |
| Mixto 100 (H2) | 24,2 % = 386 % | pico 403,4 MB | — | — (en proceso) | — |
| Lectura 100 (H2) | 11,3 % = 181 % | pico 362,0 MB | — | — | — |
| Mixto 100 (jar, PG) | 27,5 % = 440 % | pico **505,8 MB** | — | — | — |

- **16 hilos lógicos, 13,8 GB**: a 100 concurrentes la app satura ~4–5 núcleos; el cliente Node de carga compite por CPU en la misma máquina.
- **No hay fuga evidente** en las ventanas medidas: el working set se mantiene en 350–505 MB y el heap usado ≈143 MB (G1, total 200 MB).
- La medición de CPU de PostgreSQL tuvo **ruido** (una muestra dio delta negativo por recambio de procesos backend); se reporta como orden de magnitud, no como cifra exacta.

---

## 5. Reproducción del defecto de concurrencia (causa raíz)

`EventRegistrationService.add`:

```java
Event event = events.findById(eventId).orElse(null);
if (user == null || event == null || registrations.findByUserIdAndEventId(user.getId(), eventId).isPresent()) {
    return event != null;
}
...
registrations.save(registration);
```

- Dos transacciones leen “no existe” a la vez y ambas insertan → la restricción `UNIQUE(user_id, event_id)` rechaza una → `DataIntegrityViolationException` → **HTTP 500**.
- No hay `ON CONFLICT`, `@Lock`, `@Retryable` ni captura de la violación.
- `remove` tampoco es idempotente frente a carreras POST/DELETE: el POST que pierde la carrera devuelve 500.
- **Reproducido en PostgreSQL (1–9 %, hasta 17,8 % en toggle) y en H2 (2 %)**: es independiente del motor.

Impacto funcional: doble clic o dos pestañas del mismo usuario pueden mostrar un error 500 aunque la asistencia sí quede guardada (o no). En la UI, `app.js` no reintenta.

---

## 6. Comparación Ronda 1 vs Ronda 2

| Aspecto | Ronda 1 (`EVALUACION_DEVUT.md`) | Ronda 2 (este informe) |
|---|---|---|
| Concurrencia | 12 (`Start-Job`) | **25 / 50 / 100** (pool Node) |
| Simultaneidad real | Baja: arranque de procesos escalonado | Alta: workers en el mismo proceso, arranque en ms |
| Usuarios | 1 admin | **5 usuarios reales + admin**, JWT y sesiones CSRF independientes |
| Bases | H2 en memoria | **H2 archivo + PostgreSQL 17.9 real** |
| Escenarios | 4 escrituras + login, 12 GET | lectura, mixta, login, sesión completa, carreras, escalado por volumen, show-sql, dev vs jar |
| Métricas | media (min/max parcial) | **avg, min, p90, p95, max, tasa de error, códigos** |
| Errores de concurrencia | **0/48** observados | **500 reproducidos**: 1–9 % (registro), 15,5–17,8 % (toggle), 2 % en H2 |
| Throughput lectura | ~14 req/s (12 GET en 841 ms, con sobrecoste de `Start-Job`) | **294–437 req/s** a 25–100 |
| Login | 231 ms con 1 usuario | **techo 36–38/s**; 2,56 s a 100 |
| Hallazgos nuevos | — | falta de paginación (hasta 27×), `show-sql` (2×), carrera 500, H2≈PG, Flyway no arranca BD vacía, modo dev vs jar |

**Por qué la Ronda 1 no vio el 500:** con `Start-Job` cada petición arranca un proceso PowerShell (~cientos de ms de desfase); las inserciones se serializaban de facto. El pool Node lanza los workers en milisegundos y mantiene las conexiones, lo que hace visible la ventana de carrera.

---

## 7. Límites de esta evidencia (lo que NO se midió)

- **Máximo probado: 100 concurrentes.** No se probaron 200/500/1.000; la máquina (16 hilos, 13,8 GB) y el cliente Node en el mismo host imponen un techo práctico. No se extrapolan cifras.
- **Sin red real**: todo es `localhost`; no hay latencia WAN, proxy, TLS ni balanceador.
- **Sin Neon**: no se usó la BD real ni su pooler. PostgreSQL local ≈ mismo motor, pero **no** misma configuración, tamaño, latencia ni concurrencia.
- **Sin Cloudinary**: las pruebas de imagen usan disco local; no se midió subida remota.
- **Sin SMTP**: no se probó registro con código real.
- **Sin k6/JMeter/wrk/ab**: el generador es Node; no se instaló nada. Los percentiles son de una sola instancia y una sola máquina.
- **Modo dev (`spring-boot:run`) es C1**: las cifras dev son pesimistas para páginas grandes; se contrastó con jar en los casos clave, no en todas las combinaciones.
- **Sin tuning**: Hikari por defecto (10 conexiones), heap por defecto, Thymeleaf sin caché, `open-in-view` por defecto. No representa una configuración de producción optimizada.
- **Esquema PostgreSQL creado por Hibernate**, no por Flyway (ver §3.3): no es byte a byte el de Neon.
- **Una sola instancia**: no se probó escalado horizontal ni sesiones compartidas.
- **Datos de prueba**: se limpiaron entre corridas, pero el estado no fue idéntico en todas; el efecto del volumen se midió aparte y de forma controlada (§4.7).
- **CPU/memoria**: el cliente de carga comparte CPU; la CPU de PostgreSQL se midió con ruido; no hay perfilado de GC ni de asignación.

---

## 8. Recomendaciones (no aplicadas)

1. **Corregir la carrera de asistencia**: `INSERT ... ON CONFLICT DO NOTHING`, o capturar `DataIntegrityViolationException` y devolver idempotente; `DELETE` idempotente; opcional `@Retryable`. Añadir prueba concurrente al CI.
2. **Paginar** `/experiencias` y los comentarios de `/event/{id}` (`Pageable`, `LIMIT`, “cargar más”/scroll). Es la mejora de mayor impacto: hoy el coste por petición crece linealmente con el volumen.
3. **`spring.jpa.show-sql=false`** por defecto (y `spring.thymeleaf.cache=true` en producción). Duplica la latencia de lectura.
4. **Ejecutar el jar** (`java -jar`) en evaluaciones de rendimiento; `spring-boot:run` (C1) distorsiona páginas grandes.
5. **Login**: asumir ~36 logins/s por instancia; añadir rate limiting (hoy solo hay límite en registro) y, si se necesita más, ajustar coste BCrypt/CPU o escalar instancias.
6. **Pool JDBC**: dimensionar Hikari explícitamente y evaluar `open-in-view=false` + `@Transactional(readOnly=true)`.
7. **Flyway**: añadir una migración base que cree el esquema (o `baseline` correcto) para poder arrancar una BD vacía; hacer V4 idempotente.
8. **Pruebas de carga formales** (k6/JMeter) solo si se autoriza, contra un sandbox con PostgreSQL temporal, **nunca** contra Neon/Cloudinary reales.

---

## 9. Evidencia y reproducción

**Temporales (fuera del proyecto):** `C:\Users\Fabian Dc\AppData\Local\Temp\opencode\`

| Archivo | Contenido |
|---|---|
| `loadtest.mjs` | generador de carga (Node) |
| `run-scenario.ps1` | orquestador + muestreo CPU/memoria |
| `result-*.json` | **64** resultados (métricas + recursos) |
| `res-*.csv` | muestras crudas de CPU/memoria |
| `devut-app-pg.log`, `devut-app-h2.log`, `devut-app-h2b.log`, `devut-app-jar.log`, `devut-app-jar-showsql.log`, `devut-app-pg.log` | logs de las instancias |
| `pg-eval\` | clúster PostgreSQL temporal (detenido) |
| `h2-eval\` | BD H2 de prueba |
| `devut-eval\` | copia de la app usada (sin `.env`) |

**Comandos reproducibles (resumen):**

```powershell
# app dev contra PostgreSQL temporal
mvn -o spring-boot:run -Dmaven.compiler.release=21 -Dmaven.compiler.source=21 -Dmaven.compiler.target=21
# app empaquetada (C2)
mvn -o package -DskipTests -Dmaven.compiler.release=21 ... ; java -jar target/devut-0.0.1-SNAPSHOT.jar
# carga
node loadtest.mjs cfg.json
# o con muestreo de recursos
.\run-scenario.ps1 -Tag pg-mixed-100 -Scenario mixed -Conc 100 -Iter 12 -UsersJson users-pg.json
```

Variables de la instancia de prueba: `SERVER_PORT=8081`, `DB_URL`/`DB_URL_UNPOOLED` al PostgreSQL/H2 temporal, `SPRING_FLYWAY_ENABLED=false`, `SPRING_JPA_SHOW_SQL` según prueba, `CLOUDINARY_*=""`, `MAIL_ENABLED=false`, `JWT_SECRET` local, `ADMIN_*` desechables.

**Estado final:** app detenida (8081 libre), PostgreSQL temporal detenido (55432 sin respuesta), sin cambios en `src/`, sin acceso a Neon/Cloudinary.

---

## 10. Conclusión

Con las herramientas disponibles se pudo llevar la evaluación hasta **100 usuarios concurrentes reales** (5 usuarios + sesiones JWT/CSRF independientes, lecturas y escrituras simultáneas) sobre **H2 y PostgreSQL 17.9 local**, con métricas completas y muestreo de CPU/memoria. Los resultados son consistentes entre repeticiones y entre motores.

Los dos riesgos concretos son:

1. **Corrección**: la carrera de `user_events` produce **HTTP 500** de forma reproducible (hasta 17,8 % en POST/DELETE simultáneos), y no está cubierta por las pruebas actuales.
2. **Escalabilidad**: la falta de paginación hace que `/experiencias` y `/event/{id}` se degraden **linealmente con el volumen** (hasta 27× menos throughput con 100 publicaciones en dev; 5,3× en el jar), mientras la base de datos permanece ociosa: el coste es CPU de renderizado en la aplicación.

Ambos son corregibles sin cambiar la arquitectura y deberían priorizarse antes de cualquier prueba de carga contra un entorno real.
