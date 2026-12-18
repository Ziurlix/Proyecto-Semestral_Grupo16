# 📱 Logística en Terreno — Ventas y Distribución (Grupo 16)

**Evaluación Final Transversal (EFT - EV4)**  
**Asignatura:** DSY1105 — Desarrollo de Aplicaciones Móviles  
**Proyecto:** App de Gestión de Ventas, Pedidos, Rutas GPS y Entregas en Terreno  

---

## 👨‍💻 Integrantes y Datos del Proyecto

- **Integrantes:** Alejandro Manquilaf y Vicente Pino (Grupo 16)
- **Repositorio GitHub:** [https://github.com/Ziurlix/Proyecto-Semestral_Grupo16](https://github.com/Ziurlix/Proyecto-Semestral_Grupo16)
- **Rama Principal:** `main`
- **Versión de la App:** `1.1.0` (versionCode = 2)

---

## 🛠️ Requisitos del Sistema

- **Android Studio:** Ladybug / Jellyfish (o versión reciente con soporte Gradle Wrapper).
- **JDK:** 17 (configurado mediante Gradle Toolchain).
- **SDK de Android:**
  - `compileSdk`: 35
  - `targetSdk`: 35
  - `minSdk`: 24 (Android 7.0+)

---

## 👥 Cuentas de Prueba y Autenticación por Rol

Todas las cuentas predefinidas utilizan la contraseña de prueba **`111111`**:

| Perfil / Rol | Correo electrónico de prueba | Permisos y Vistas Habilitadas |
|---|---|---|
| **Administrador** | `admin@guardian.test` / `admin@gmail.test` | Acceso global a Resumen, Pedidos, Entregas, Rutas GPS y Perfil (Navegación adaptada a 5 pestañas). |
| **Supervisor** | `supervisor@gmail.test` | Acceso a Resumen, Métricas, Ventas, Rutas GPS y Perfil. |
| **Vendedor** | `vendedor@gmail.test` | Resumen, Métricas, Catálogo/Directorio, Ventas y Perfil. Creación de nuevos pedidos. |
| **Repartidor** | `operador@gmail.test` | Resumen, Entregas asignadas, Rutas GPS, Métricas de entregas y Perfil. |

### 🔐 Características de Autenticación
- **Creación de Cuentas:** Registro de nuevos usuarios definiendo correo, contraseña y rol inicial.
- **Restablecimiento de Contraseña:** Modal interactivo ("¿Olvidaste tu contraseña?") para actualizar credenciales.
- **Opción "Recordarme":** Persistencia segura del correo en `SharedPreferences` para precompletar la sesión.
- **Seguridad:** Bloqueo automático de acceso tras 3 intentos fallidos de contraseña.
- **Inicio de Sesión con Google:** Integración nativa mediante `Credential Manager` y `Google Sign-In API`.

---

## 📱 Funcionalidades y Vistas Principales

1. **Dashboard / Resumen:** Indicadores sintéticos en tiempo real de pedidos activos, entregas en proceso e ingresos totales en CLP.
2. **Pedidos:** Gestión completa con filtros por estado (`Pendiente`, `En preparación`, `En despacho`, `Entregado`), selector de fecha y modal de creación (`CreateOrderDialog`).
3. **Rutas GPS:** Mapa interactivo vectorial en Jetpack Compose (`NativeRouteMap`) con radar GPS en vivo, trazado neón de ruta y marcadores numerados de paradas.
4. **Entregas:** Control logístico de despacho en tiempo real con actualización de estados.
5. **Métricas Comerciales:** Gráficos de barras de ventas diarias, ingresos por vendedor, tasa de cumplimiento de entregas y tarjetas sintéticas formateadas (`formatClp`) con ajuste dinámico de fuente (`MetricCard`).
6. **Directorio:** Catálogo interactivo de productos y fichas de clientes.
7. **Perfil:** Gestión de cuenta, selector de tema (Modo Oscuro / Modo Claro) y cierre de sesión seguro.

---

## 🌐 Endpoints de API (Microservicios Propios y API Externa)

### 1. Backend Propio (`argentos-api` — Node.js / Express con PostgreSQL en NeonDB)
- `GET /api/v1/health` — Estado de salud de la base de datos.
- `GET /api/v1/users` — Consulta de usuarios registrados.
- `POST /api/v1/users/register` — Registro de nuevos usuarios.
- `POST /api/v1/auth/login` — Autenticación de credenciales.
- `PUT /api/v1/users/update-role` — Actualización remota de rol de usuario.
- `GET /api/v1/orders` — Consulta de pedidos.
- `POST /api/v1/orders` — Creación remota de pedido.
- `GET /api/v1/deliveries` — Lista de entregas de despacho.
- `PUT /api/v1/deliveries/{id}/status` — Cambio de estado de entrega.

### 2. API Externa Pública (Consumida mediante Retrofit)
- **OpenMeteo Weather API:** `GET https://api.open-meteo.com/v1/forecast`
  - Consulta en tiempo real las condiciones meteorológicas (temperatura, clima, velocidad del viento) en las coordenadas GPS de la ruta de despacho.

---

## 📲 Recursos Nativos del Dispositivo Integrados

1. **GPS / Geolocalización en Tiempo Real (`LocationHelper.kt`):**
   - Uso de `FusedLocationProviderClient` y `LocationManager` nativo de Android.
   - Permisos gestionados: `ACCESS_FINE_LOCATION` y `ACCESS_COARSE_LOCATION`.
   - Obtiene las coordenadas GPS del dispositivo físico para actualizar la posición en el mapa y calcular distancias/ETAs a cada parada.

2. **Credential Manager / Biometría y Google Sign-In API:**
   - Integración nativa con `androidx.credentials` y `GoogleIdTokenCredential`.
   - Permite autenticación de usuario mediante el selector seguro de cuentas del sistema Android.

---

## 🧪 Pruebas Unitarias (JUnit)

- **Ubicación del Módulo de Pruebas:**  
  `app/src/test/java/com/example/appworkchat_grupo16/AuthRepositoryLogicTest.kt`

- **Comando de Ejecución:**
  ```powershell
  .\gradlew.bat testDebugUnitTest
  ```

- **Cobertura de Pruebas:**
  - `autenticar_defaultAccount_returnsExpectedRole` — Valida autenticación y asignación de roles.
  - `autenticar_wrongPassword_fails` — Verifica el rechazo ante contraseñas incorrectas.
  - `registrarUsuario_blocksDuplicateAndDefaultAccounts` — Previene duplicación de correos.
  - `loginAttempts_blocksOnThirdFailure` — Valida el bloqueo automático al 3.er intento.
  - `emailMigration_updatesKeyAndPreservesRole` — Verifica la integridad de la sesión del usuario.
- **Resultado:** `5 passed, 0 skipped, 0 failed` (100% exito en verde).

---

## 🔑 Archivo APK Firmado (.jks) y Conexión Local en Teléfono

- **KeyStore de Firma:**  
  `app/argentos.jks`
- **Ubicación del APK Generado:**  
  `app/build/outputs/apk/release/app-release.apk`

> ⚠️ **IMPORTANTE para Pruebas en Teléfono Físico / Evaluación:**  
> Para que el APK instalado en un teléfono celular físico se conecte en tiempo real al servidor backend (`argentos-api` / Node.js) que se ejecuta en la laptop:
> 1. Conectar la laptop y el teléfono a la **misma red Wi-Fi**.
> 2. Obtener la IP local de la laptop ejecutando `ipconfig` en la terminal de Windows (buscar la dirección `IPv4`, ej: `192.168.1.14`).
> 3. En [`app/build.gradle.kts`](file:///C:/Users/Alejandro/Documents/Clases/4to Semestre/Proyectos Semestrales/App Gestion Personal/Proyecto-Semestral_Grupo16-main/app/build.gradle.kts#L15), actualizar el valor de `releaseApiUrl` con la IP de la laptop (ej: `http://192.168.1.XX:3000/`).
> 4. Iniciar el servidor backend (`node server.js`).
> 5. Generar el APK compilando la versión release.

---

## ⚙️ Instrucciones para Compilar y Ejecutar

### 1. Ejecutar en Android Studio / Emulador
1. Clonar o abrir la carpeta del proyecto en Android Studio.
2. Esperar la sincronización de Gradle Sync.
3. Iniciar el servidor backend en la laptop (`cd argentos-api` y `node server.js`).
4. Seleccionar la configuración de ejecución `app` y presionar **Run (Shift + F10)**.

### 2. Generar APK Firmado desde la Terminal (para Teléfono Físico)
Ejecutar el siguiente comando en la terminal de la carpeta raíz del proyecto:

```powershell
.\gradlew.bat clean assembleRelease --no-configuration-cache
```

### 3. Instalación en Teléfono Android mediante ADB
```powershell
adb devices
adb install -r app\build\outputs\apk\release\app-release.apk
```

---

## 📂 Estructura del Proyecto

```text
com.example
├── data
│   ├── local          # Room DB (AppDatabase, OperationsDao), LocalStore y MockData
│   ├── model          # Modelos de dominio (Order, Delivery, Sale, Client, Product, DeliveryRoute)
│   ├── remote         # Retrofit, ApiService, WeatherApi (OpenMeteo), DTOs y clients
│   └── repository     # OperationsRepository (Offline-First sync engine) y AuthRepository
├── ui
│   ├── components     # Componentes Compose (MetricCard, BarChartCard, DonutChartCard, etc.)
│   ├── screens        # Vistas (Orders, Deliveries, Sales, Directory, Profile, Routes, Summary, Metrics)
│   ├── theme          # Paleta de colores, tipografía y tema Material 3 (AppTheme)
│   └── utils          # LocationHelper (GPS), Formatters (CLP), ColorUtils
├── viewmodel          # DashboardViewModel y LoginViewModel
└── MainActivity.kt    # Punto de entrada con NavHost y configuración Edge-to-Edge
```
