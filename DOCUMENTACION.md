# Documentación técnica — Backend Delicias De Lo Errazuriz

## 1. Aplicación backend con base de datos, lógica de negocio y modelos de datos

### 1a. Conexión a la base de datos y modelo de datos

**Conexión.** El backend usa Spring Data JPA (Hibernate). Por defecto se conecta a **H2 en modo archivo**
(`./data/deliciasdb`), de modo que se ejecuta sin instalar nada y los datos persisten entre reinicios.
Con el perfil `mysql` se conecta a MySQL 8 (`docker-compose.yml` incluido). El esquema se crea solo
(`spring.jpa.hibernate.ddl-auto=update`). Para **comprobar la conexión** existe `GET /api/estado`, que abre una conexión
real y devuelve el motor, la versión y la URL; además, los tests verifican que responda `baseDeDatos: UP`.

**Modelo de datos.** Se derivó de lo que ya hacía el frontend (menú en `db.json`, carrito en `localStorage`,
formulario de entrega en `/comprar`):

```
 clientes 1 ──────< pedidos 1 ──────< detalle_pedido >────── 1 pizzas
 id               id                 id                       id
 nombre           cliente_id (FK)    pedido_id (FK)           nombre (único)
 apellidos        direccion_entrega  pizza_id  (FK)           descripcion
 telefono         fecha              cantidad                 precio
 email (único)    estado             precio_unitario          img
 direccion        total              subtotal                 disponible
```

| Requisito del cliente (se ve en el frontend) | Cómo lo refleja el modelo |
|---|---|
| Menú de pizzas con nombre, precio, descripción e imagen | Entidad `Pizza` (`desc` del frontend = `descripcion`) |
| Buscar por ingrediente | Consulta `PizzaRepository.buscar` sobre nombre y descripción |
| Formulario de entrega: nombre, apellidos, teléfono, correo, dirección | Entidad `Cliente` |
| Carrito con cantidades y total | `Pedido` + `DetallePedido` (cantidad, precio, subtotal) |
| Pedido "se prepara en el horno" | `EstadoPedido`: PENDIENTE → EN_PREPARACION → EN_CAMINO → ENTREGADO / CANCELADO |

### 1b. Lógica de negocio (capa `service`)

Está en `PizzaService`, `ClienteService` y `PedidoService`; los controladores solo reciben y responden.

1. **El servidor calcula los precios.** El frontend solo envía `pizzaId` y `cantidad`; el backend busca el precio en la BD
   y calcula subtotales y total. Así nadie puede alterar el precio editando el `localStorage`.
2. **Precio congelado.** `DetallePedido.precioUnitario` guarda el precio del momento de la compra: cambiar el menú después no altera pedidos pasados.
3. **Validaciones de pedido:** al menos una pizza; la pizza debe existir (404); debe estar disponible (409); máximo 20 unidades por pizza;
   pizzas repetidas se suman en una sola línea.
4. **Cliente automático.** El checkout no pide registro: se busca al cliente por correo y se reutiliza (actualizando sus datos) o se crea.
5. **Máquina de estados.** Solo se permiten transiciones válidas (no se puede pasar de PENDIENTE a ENTREGADO, ni reabrir un pedido entregado/cancelado).
6. **Modificar/eliminar con reglas:** un pedido solo se modifica si está PENDIENTE y solo se elimina si está PENDIENTE o CANCELADO.
7. **Integridad del historial:** no se elimina una pizza que ya aparece en pedidos ni un cliente con pedidos (409); para retirar una pizza del menú se marca `disponible=false`.
8. **Datos únicos:** nombre de pizza y correo de cliente no se repiten.

Las violaciones de reglas lanzan `ReglaNegocioException` (→ 409) o `RecursoNoEncontradoException` (→ 404), y
`GlobalExceptionHandler` las traduce a un JSON uniforme `{timestamp, status, error, message, details[]}`. Las validaciones de formato
(Bean Validation: `@NotBlank`, `@Email`, `@Min`…) devuelven 400 con el detalle por campo. Todas las operaciones de escritura son `@Transactional`.

### 1c. Descripción del desarrollo

Se organizó en capas: `model` (entidades JPA) → `repository` (Spring Data) → `service` (reglas de negocio) →
`controller` (REST) más `dto` (contratos de entrada/salida), `exception` y `config` (CORS, OpenAPI, carga inicial del menú).
Se usan DTOs en lugar de exponer las entidades para controlar el contrato con el frontend (por ejemplo `desc` y no `descripcion`, y sin precios
en la petición de pedido) y evitar problemas de serialización de relaciones perezosas. `DataInitializer` carga las 7 pizzas de
`db.json` la primera vez, por lo que el frontend funciona de inmediato. Las consultas de pedidos usan `@EntityGraph` para traer cliente, líneas y pizzas
en una sola consulta (evita el problema N+1).

## 2. API REST con Spring Boot y Swagger

### 2a/2b. Endpoints CRUD y documentación

Se implementaron con `@RestController` + `@RequestMapping("/api/...")`, usando los verbos HTTP y códigos de estado estándar
(200, 201 con cabecera `Location`, 204, 400, 404, 409).

| Recurso | Create | Read | Update | Delete |
|---|---|---|---|---|
| Pizzas | `POST /api/pizzas` | `GET /api/pizzas`, `GET /api/pizzas/{id}` | `PUT /api/pizzas/{id}` | `DELETE /api/pizzas/{id}` |
| Clientes | `POST /api/clientes` | `GET /api/clientes`, `GET /api/clientes/{id}` | `PUT /api/clientes/{id}` | `DELETE /api/clientes/{id}` |
| Pedidos | `POST /api/pedidos` | `GET /api/pedidos`, `GET /api/pedidos/{id}` | `PUT /api/pedidos/{id}`, `PATCH /api/pedidos/{id}/estado` | `DELETE /api/pedidos/{id}` |
| Estado | — | `GET /api/estado` | — | — |

**Swagger.** Se usa `springdoc-openapi-starter-webmvc-ui`. Sin configuración adicional genera la especificación OpenAPI 3 en
`/v3/api-docs` y la interfaz en **`http://localhost:8080/swagger-ui.html`**, donde se puede probar cada endpoint ("Try it out").
Se enriqueció con `@Tag` (agrupa por recurso), `@Operation` (resumen y reglas de negocio), `@ApiResponse` (códigos posibles, incluyendo el
esquema `ErrorResponse`) y `@Schema(example=…)` en los DTOs, de modo que los cuerpos de ejemplo ya vienen listos para ejecutar. `OpenApiConfig` define el título y la descripción.

**Cómo comprobarlo:** abrir Swagger UI → `POST /api/pizzas` (crear) → `GET /api/pizzas` (leer) → `PUT /api/pizzas/{id}` (actualizar) →
`DELETE /api/pizzas/{id}` (eliminar). Los tests `PizzaCrudIntegrationTest` y `PedidoFlujoIntegrationTest` automatizan ese recorrido y verifican que `/v3/api-docs` publique las rutas.

## 3. Integración frontend – backend

### 3a. Comprobación de la comunicación

1. Levantar el backend (`mvn spring-boot:run`) y el frontend (`npm run dev`, con `.env.local`).
2. En **Inicio** y **Menú** aparecen las pizzas que vienen de la base de datos (pestaña Network del navegador: `GET :8080/api/pizzas` → 200).
3. Agregar pizzas al carrito → **Confirmar y Pagar** → `POST :8080/api/pedidos` → 201; la ventana muestra el N° de pedido y el total calculado por el servidor.
4. Ese pedido aparece en Swagger (`GET /api/pedidos`) y en la consola H2 (`select * from pedidos`).
5. Con el backend apagado, el menú muestra "No se pudo conectar con el servidor" en lugar de romperse.

Las pruebas del frontend (`npm test`, 5 pruebas) simulan la API con `fetch` mockeado, incluido el caso de servidor caído.

### 3b. Cómo se logró la integración y flujo de datos

- **Capa única de acceso a la API** (`lib/api.ts`): concentra la URL base (variable `NEXT_PUBLIC_API_URL`), los tipos TypeScript
  que espejan los DTOs, el manejo de errores (`ApiError` con el mensaje que envía el backend) y las funciones `obtenerPizzas` y `crearPedido`.
  Las páginas no conocen URLs ni detalles HTTP.
- **Contrato compatible:** el backend responde `{id, nombre, precio, desc, img}`, los mismos nombres que usaba el frontend con `db.json`,
  y los `id` del carrito coinciden con los `id` de la BD, por lo que casi no hubo que cambiar la interfaz.
- **CORS:** `CorsConfig` autoriza `http://localhost:3000` (configurable con `app.cors.allowed-origins`) solo para `/api/**`, métodos GET/POST/PUT/PATCH/DELETE.

**Flujo de datos**

```
 Navegador (Next.js :3000)                     Spring Boot (:8080)                     BD
 ───────────────────────────                   ───────────────────                    ─────
 Inicio/Menú ── GET /api/pizzas?soloDisponibles=true ──▶ PizzaController ▶ PizzaService ▶ Repository ▶ SELECT pizzas
             ◀────────── JSON [{id,nombre,precio,desc,img}] ──────────────────────────────────────────────┘
 Agregar ──▶ localStorage('cart')  (el carrito sigue en el navegador, sin llamadas al servidor)
 Checkout ── POST /api/pedidos {cliente, items:[{pizzaId,cantidad}]} ─▶ validación (400)
                                                  ▶ PedidoService (transacción): cliente por correo, precios desde BD,
                                                    reglas (404/409), total ▶ INSERT clientes/pedidos/detalle_pedido
             ◀───── 201 {id, estado:PENDIENTE, total, items} ── (frontend vacía el carrito y confirma)
             ◀───── 400/404/409 {message, details[]} ── (frontend muestra el mensaje en una alerta)
```

**Eficiencia y robustez:** solo viaja lo necesario (ids y cantidades, no precios ni imágenes); el menú se pide una vez por pantalla y el filtro de búsqueda se
hace en el navegador sobre la lista ya cargada, sin una petición por cada tecla (el endpoint también admite `?buscar=` para otros clientes); el listado de pedidos usa
un solo `JOIN FETCH`; el cálculo de totales es del servidor (seguridad e integridad); el formulario se bloquea mientras se envía para evitar pedidos duplicados;
y los errores del servidor se muestran al usuario de forma comprensible.


## 4. Autenticación y autorización con roles y JWT

### 4a. Roles y permisos

Hay dos roles (`Rol`: `CLIENTE`, `ADMIN`) guardados en la entidad `Usuario` (tabla `usuarios`). El registro público siempre crea
`CLIENTE`; el primer `ADMIN` lo crea `AdminInitializer` al arrancar (credenciales por variables de entorno) y luego un ADMIN puede
promover o desactivar cuentas en `/api/usuarios`. Las reglas están centralizadas en `SecurityConfig` y siguen el principio
**"denegar por defecto"**: lo que no está listado exige estar autenticado.

| Recurso | Sin sesión | CLIENTE | ADMIN |
|---|---|---|---|
| Registro, login, refresh, logout, menú (GET pizzas), `/api/estado`, Swagger | ✅ | ✅ | ✅ |
| Crear / editar / eliminar pizzas | ❌ 401 | ❌ 403 | ✅ |
| Crear pedido (checkout) | ❌ 401 | ✅ (a su nombre) | ✅ |
| Ver un pedido / mis pedidos | ❌ 401 | ✅ solo los suyos (si es de otro: 404) | ✅ cualquiera |
| Listar todos los pedidos, cambiar estado, modificar, eliminar | ❌ 401 | ❌ 403 | ✅ |
| Clientes (`/api/clientes`) y usuarios (`/api/usuarios`) | ❌ 401 | ❌ 403 | ✅ |

Dos códigos distintos: **401** = no hay sesión válida (falta el token, es falso o expiró); **403** = hay sesión pero el rol no alcanza.
Ambos responden con el mismo JSON de error del resto de la API (`RestAuthenticationEntryPoint` y `RestAccessDeniedHandler`).

Además del rol, se controla la **propiedad de los datos**: cada pedido guarda el usuario que lo hizo, así un cliente no puede leer pedidos
ajenos (se responde 404 para no revelar qué números existen), y el correo del pedido debe coincidir con el de la cuenta (si no, un usuario podría
sobrescribir los datos de contacto de otro cliente). Un ADMIN no puede cambiarse su propio rol ni desactivarse (evita quedarse sin administradores).

### 4b. Generación, verificación y renovación segura de los tokens

**Dos tokens con propósitos distintos** (ambos JWT firmados con HS256):

| | Access token | Refresh token |
|---|---|---|
| Duración | 15 min (`app.jwt.access-minutes`) | 7 días (`app.jwt.refresh-days`) |
| Contenido | `sub` (id), `email`, `roles`, `iss`, `iat`, `exp`, `jti`, `tipo=access` | `sub`, `iss`, `iat`, `exp`, `jti`, `tipo=refresh` (sin roles) |
| Uso | Cabecera `Authorization: Bearer …` en cada petición | Solo en `/api/auth/refresh` y `/api/auth/logout` |
| Guardado en servidor | No (sin estado) | Sí: tabla `refresh_tokens` (por `jti`) para poder revocarlo |

**Generación.** `TokenService` firma con una clave HMAC-SHA256 que sale de `app.jwt.secret` / variable de entorno `JWT_SECRET` (nunca está
en el código fuente de producción). `JwtConfig` **se niega a arrancar** si la clave tiene menos de 32 caracteres (256 bits) y avisa si se usa la de desarrollo.
El token de acceso es corto a propósito: si se filtra, deja de servir en minutos.

**Verificación (en cada petición).** Spring Security (`oauth2ResourceServer`) valida: firma, expiración, emisor (`iss`) y que el claim `tipo` sea `access`.
Por eso un refresh token no sirve como access token ni al revés, y un token firmado con otra clave, con la firma cambiada, expirado o mal formado recibe 401.
El algoritmo está fijado a HS256 en el decoder, lo que evita el ataque de "alg: none" o de cambio de algoritmo. Los roles se leen del token ya verificado.

**Renovación con rotación y detección de robo** (`AuthService.refrescar`):
1. El refresh token se verifica (firma, expiración, tipo) y se busca su `jti` en la BD.
2. Si es válido se **revoca** y se entrega un par nuevo (cada refresh token sirve una sola vez). El nuevo access token toma el rol vigente en la BD.
3. Si llega un refresh token **ya usado**, se interpreta como posible robo y se revocan **todas** las sesiones de ese usuario.
4. `logout` revoca el refresh token; desactivar a un usuario revoca todos los suyos. Los tokens vencidos se limpian de la BD al emitir nuevos.

**Otras medidas de seguridad en la autenticación**
- Contraseñas con **BCrypt** (hash con sal); nunca se guardan ni se devuelven en texto plano (`UsuarioResponse` no incluye el hash). Política mínima: 8–72 caracteres con letra y número.
- Login con **mensaje genérico** ("Correo o contraseña incorrectos") y comparación de relleno si el correo no existe, para no revelar qué cuentas existen ni por tiempo de respuesta.
- **Bloqueo temporal**: 5 intentos fallidos bloquean la cuenta 15 minutos (HTTP 423) frente a fuerza bruta.
- API **sin estado** (`STATELESS`, sin cookies de sesión), por lo que CSRF no aplica y se desactiva; CORS limitado a los orígenes del frontend.
- Frontend: redirección tras login solo a rutas internas (evita *open redirect*), una sola renovación de sesión a la vez (la rotación lo exige) y el menú público no envía el token.

### 4c. Cómo se implementó (descripción)

Se agregaron las dependencias `spring-boot-starter-security` y `spring-boot-starter-oauth2-resource-server` (incluye la librería Nimbus JOSE para firmar y verificar JWT,
con versiones administradas por Spring Boot).

- **Modelo:** `Usuario`, `RefreshToken`, enum `Rol`, y `Pedido.usuario` (dueño del pedido).
- **`JwtConfig`:** clave secreta, `JwtEncoder` (firma) y `JwtDecoder` (verificación + validadores de emisor y tipo).
- **`SecurityConfig`:** cadena de filtros sin sesión, reglas por rol, conversión del claim `roles` a autoridades `ROLE_ADMIN`/`ROLE_CLIENTE`, `PasswordEncoder` BCrypt.
- **`TokenService` / `AuthService` / `UsuarioService`:** emisión y validación de tokens, registro, login con bloqueo, renovación con rotación, logout y administración de usuarios.
- **Controladores:** `AuthController` (`/api/auth/*`) y `UsuarioController` (`/api/usuarios/*`); `PedidoController` usa `@AuthenticationPrincipal Jwt` para saber quién hace la petición.
- **Swagger:** esquema de seguridad `bearer-jwt`, por lo que aparece el botón **Authorize** para probar endpoints protegidos.
- **Frontend:** `lib/session.ts` (guarda la sesión), `lib/api.ts` (agrega `Authorization`, renueva el token ante un 401 y repite la petición), página `/login` (ingreso y registro), `/mis-pedidos`, y el checkout exige sesión.

**Flujo completo**
```
 1. POST /api/auth/login {email, password}
      └─ BCrypt compara ─▶ 200 {accessToken (15 min), refreshToken (7 días), usuario}
 2. GET/POST ... con  Authorization: Bearer <accessToken>
      └─ Filtro: ¿firma, exp, iss, tipo=access válidos? ─ no ─▶ 401
                 ¿el rol del token alcanza para la ruta?  ─ no ─▶ 403
                 ¿es dueño del recurso? (pedidos)         ─ no ─▶ 404
                 ─▶ controlador ▶ servicio ▶ BD
 3. El access token vence ─▶ 401 ─▶ el frontend llama POST /api/auth/refresh {refreshToken}
      └─ rota: refresh viejo revocado, par nuevo ─▶ el frontend repite la petición original
 4. Logout ─▶ POST /api/auth/logout ─▶ refresh revocado
```

**Cómo comprobarlo (Swagger):** `POST /api/auth/login` con `admin@delicias.cl` / `Admin123!` → **Authorize** → pegar el `accessToken` →
probar `POST /api/pizzas` (201). Luego `Authorize → Logout`, y repetirlo: responde **401**. Con un usuario CLIENTE (`/api/auth/register`) la misma llamada responde **403**.
Los tests `AuthSeguridadIntegrationTest`, `PedidoFlujoIntegrationTest` y `PizzaCrudIntegrationTest` automatizan estos casos (token falso, expirado, de otra clave, refresh reutilizado, bloqueo, roles).

### Limitaciones conocidas y mejoras para producción
- **HTTPS obligatorio en producción:** sin TLS los tokens viajan en claro. Es un requisito de despliegue, no de código.
- **Clave simétrica (HS256):** adecuada para un único backend. Con varios servicios conviene RS256 (clave privada para firmar, pública para verificar).
- **`localStorage` en el frontend:** es legible por JavaScript (riesgo XSS). Se mitiga con tokens de acceso cortos y refresh revocable; la alternativa más estricta es una cookie `httpOnly`.
- **Cambio de rol o desactivación:** el access token ya emitido sigue vigente hasta 15 min (el refresh sí se revoca de inmediato).
- **El bloqueo por cuenta** podría usarse para molestar a un usuario concreto; en producción se complementa con límite de peticiones por IP.
- **Registro:** informa si un correo ya existe (necesario para una buena experiencia de usuario, pero permite saber qué correos están registrados).
- **Credenciales del admin inicial:** cambiarlas con `ADMIN_PASSWORD` antes de exponer el sistema.
- El carrito sigue en `localStorage` (diseño original); solo el pedido confirmado se persiste en el backend.
