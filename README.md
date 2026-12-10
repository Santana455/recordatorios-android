# Recordatorios – Programación Mobile (Actividad 4, versión final)

App Android de recordatorios con Jetpack Compose. La versión **4.0.0-rc1** agrega:

- **Firebase Authentication** (correo y contraseña): registro, inicio de sesión, sesión persistente, cierre de sesión y detección de sesión inválida.
- **Cloud Firestore** como copia remota por usuario: `users/{uid}/reminders/{id}`.
- **Room** sigue siendo la fuente local de la interfaz (local-first y offline). Cada registro está asociado al `uid` de la cuenta.
- **Reglas de seguridad** de Firestore (`firestore.rules`): cada cuenta solo puede leer y escribir sus propios datos.
- **Product Flavors** `dev` y `prod`, y una **release firmada** (APK + AAB).

Se mantienen las funciones de la Actividad 3: DataStore (tema, orden, mostrar completados), repositorio local-first, sincronización sin duplicados y estados Pendiente / Sincronizado / Error.

## Requisitos

- Android Studio (versión 2026 o posterior), con el JDK incluido.
- Android SDK 37.
- Un emulador o teléfono con Android 7.0 (API 24) o superior.
- Un proyecto de Firebase con Authentication (correo y contraseña) y Firestore activados.

## Configuración

1. Abre la carpeta en Android Studio con **File → Open**.
2. **Firebase:** el archivo `app/google-services.json` ya está incluido. Para usar tu propio proyecto de Firebase:
   - Registra las apps Android `cl.juanneira.recordatorios` y `cl.juanneira.recordatorios.dev`.
   - Descarga tu `google-services.json` y reemplaza el de la carpeta `app/`.
   - Activa **Authentication → Correo electrónico/contraseña**.
   - Crea **Firestore** en modo producción y publica el contenido de `firestore.rules` en la pestaña **Reglas**.
3. **Firma (opcional):** copia `keystore.properties.example` como `keystore.properties` y completa la ruta del `.jks` y sus claves. Ese archivo y el `.jks` **no** se suben a Git. Sin este archivo, puedes firmar desde Android Studio con **Build → Generate Signed App Bundle or APK**.

## Variantes

| Flavor | applicationId | Nombre visible | Colección en Firestore |
|---|---|---|---|
| `dev` | `cl.juanneira.recordatorios.dev` | Recordatorios Dev | `users_dev/{uid}/reminders` |
| `prod` | `cl.juanneira.recordatorios` | Recordatorios | `users/{uid}/reminders` |

La variante se elige en **Build → Select Build Variant**: `devDebug` para desarrollar y `prodRelease` para la versión candidata.

## Compilar y ejecutar

```bash
./gradlew assembleDevDebug        # APK de desarrollo
./gradlew assembleProdRelease     # APK release (firmado si existe keystore.properties)
./gradlew bundleProdRelease       # Android App Bundle (AAB) release
```

Para instalar el APK release:

```bash
adb install -r app/build/outputs/apk/prod/release/app-prod-release.apk
```

## Estructura

```
app/src/main/java/com/example/recordatorios/
├── data/
│   ├── auth/AuthRepository.kt     # Firebase Authentication (registro, login, sesión)
│   ├── remote/FuenteRemota.kt     # FirestoreFuenteRemota: users/{uid}/reminders/{id}
│   ├── remote/RecordatorioRemoto.kt, ResultadoRemoto.kt, MonitorRed.kt
│   ├── local/                     # Room: Entity (con uid), DAO, AppDatabase v2
│   ├── preferencias/              # DataStore
│   ├── Repositorio.kt             # Local-first: Room <-> Firestore, por uid
│   ├── Mapeos.kt                  # Remoto <-> Entidad -> Dominio
│   └── ServiceLocator.kt
├── navegacion/AppNavegacion.kt    # Sin sesión: Login. Con sesión: NavHost por uid
└── ui/ (auth, lista, crear, detalle, ajustes, componentes)
firestore.rules                     # Reglas de seguridad de Firestore
```
