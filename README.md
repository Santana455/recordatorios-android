# Recordatorios – Programación Mobile (Actividad 3)

App Android de recordatorios con Jetpack Compose. Esta tercera versión agrega:

- **DataStore** para guardar preferencias: tema, orden del listado y si se muestran los completados.
- **Room** como base de datos local y fuente de verdad de la interfaz.
- Un **repositorio local-first** que coordina DataStore, Room y el servidor.
- **Retrofit + OkHttp** para el servicio remoto, que puede ser simulado o real.
- **Sincronización controlada** con estados *Pendiente / Sincronizado / Error*, sin registros duplicados y con funcionamiento **offline**.

## Requisitos

- Android Studio (versión 2026 o posterior), con el JDK incluido.
- Android SDK 37.
- Un emulador o teléfono con Android 7.0 (API 24) o superior.

## Configuración

1. Abre la carpeta del proyecto en Android Studio: **File → Open**.
2. *(Opcional)* Copia el contenido de `local.properties.example` al final de `local.properties`:
   ```properties
   api.baseUrl=https://api.recordatorios.example/
   api.usarServidorSimulado=true
   ```
   Si no agregas nada, se usan esos mismos valores por defecto.
   - Con `api.usarServidorSimulado=true`, la app usa el servidor simulado incluido, implementado como Interceptor de OkHttp.
   - Para usar un servidor real, cambia `api.baseUrl` y pon `api.usarServidorSimulado=false`. El servidor debe exponer:
     - `GET  /recordatorios` → lista de recordatorios (JSON)
     - `PUT  /recordatorios/{id}` → crea o reemplaza un recordatorio (idempotente)
     - `DELETE /recordatorios/{id}` → elimina un recordatorio
   - **No** pongas contraseñas ni tokens en el código ni en el repositorio.

## Compilar y ejecutar

1. Espera a que termine el **Gradle Sync**. Si no empieza solo, usa *File → Sync Project with Gradle Files*.
2. Elige el emulador en la barra superior, por ejemplo *Medium Phone API 37*.
3. Presiona **Run ▶**.

Desde la terminal:
```bash
./gradlew assembleDebug        # genera app/build/outputs/apk/debug/app-debug.apk
./gradlew installDebug         # instala en el emulador o teléfono conectado
```

## Cómo probar

| Prueba | Pasos |
|---|---|
| Persistencia en Room | Crea un recordatorio, cierra la app por completo (deslízala en Recientes) y vuelve a abrirla. |
| Editar y eliminar | Toca un recordatorio y usa **Editar**, **Marcar como completado** o **Eliminar**. |
| Preferencias (DataStore) | En **Ajustes**, cambia el tema, el orden y "Mostrar completados". Cierra y vuelve a abrir la app. |
| Dato inválido | En **Ajustes**, toca **Probar dato inválido**. La app usa el orden predeterminado y lo informa. |
| Offline | Activa el **modo avión** del emulador y crea o edita recordatorios. Quedan como *Pendiente de sincronizar*. |
| Sincronización | Desactiva el modo avión. La app sincroniza sola y los registros pasan a *Sincronizado*. |
| Errores del servidor | En **Ajustes → Servidor simulado**, elige *Error 500*, *Error 400* o *Timeout* y toca **Sincronizar**. |
| Sin duplicados | En **Ajustes**, el contador "Registros en el servidor" no aumenta al sincronizar varias veces. |

Logcat útil: `tag:SYNC`, `tag:PREFERENCIAS`, `tag:okhttp.OkHttpClient`.

## Estructura

```
app/src/main/java/com/example/recordatorios/
├── RecordatoriosApp.kt          # Application: inicializa el ServiceLocator
├── MainActivity.kt              # Aplica el tema guardado en DataStore
├── model/Modelos.kt             # Modelos de dominio (los usa la UI)
├── data/
│   ├── ServiceLocator.kt        # Instancias únicas: Room, DataStore, Retrofit, repositorio
│   ├── Repositorio.kt           # RecordatorioRepository + RepositorioLocalFirst (sincronización)
│   ├── Mapeos.kt                # DTO <-> Entidad -> Dominio
│   ├── DatosSimulados.kt        # Datos iniciales del servidor simulado
│   ├── local/                   # Room: Entity, DAO, AppDatabase
│   ├── remote/                  # Retrofit: DTO, API, ResultadoRemoto, ServidorSimulado, MonitorRed
│   └── preferencias/            # DataStore: PreferenciasRepository
├── navegacion/AppNavegacion.kt  # NavHost y rutas
└── ui/                          # Pantallas (lista, crear/editar, detalle, ajustes) y componentes
```
