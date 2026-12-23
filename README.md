# ToDoKMP

Listas privadas y compartidas por hasta diez personas con la cuenta de XDataCore. El cliente Compose Multiplatform se conecta por HTTPS a `https://api.xdatacore.com`. La app web instalable tiene interfaz propia y se compila en Kotlin/Wasm desde `webApp` en este repositorio. Se accede desde [ToDoKMP](https://todokmp-4691f.web.app/) y desde Herramientas. La aplicación nativa está en español.

## Uso

1. Inicia sesión con el correo verificado y la contraseña de XDataCore. El registro y la recuperación abren XDataCore en el navegador.
2. Pulsa + en Mis listas. Puedes empezar desde cero o usar sugerencias para compras, viajes, casa o actividades en pareja.
3. Añade tareas y usa el lápiz para indicar cantidad, fecha local, repetición, notas o responsable. La estrella prioriza. Al marcar una rutina avanza una fecha, incluso si está atrasada. El resto se puede completar y reabrir.
4. En el menú de una lista genera un código de un solo uso válido 24 horas. Envíalo por un canal privado. La persona invitada entra con su cuenta y elige Unirme. Una vez que se una, genera el siguiente código. Si generas uno antes, se cancela el pendiente. Cada lista tiene sus propios participantes. Todos pueden ver los nombres, modificar y eliminar tareas. Solo quien creó la lista puede eliminarla, cambiar su nombre o invitar.
5. Para terminar una colaboración concreta usa Salir o Retirar acceso. Retirar acceso conserva los demás participantes y deja las tareas de esa persona sin asignar. El bloqueo la retira de tus listas e implica salir de otras listas que tengan en común. Impide volver a coincidir en una lista. La denuncia opcional incluye una categoría e identificadores internos.
6. Mi cuenta permite cerrar sesión o solicitar la eliminación de la cuenta de todo XDataCore. Para borrar solo una lista, usa su menú.

## Arquitectura y datos

El servidor xdatacore-api aplica las migraciones `SharedPlanner`, `PlannerSafety`, `PlannerRetention` y `PlannerGuests` mediante su procedimiento de migración con rol de propietario. El contrato se documenta en su ADR-0042. El cliente jamás recibe credenciales de PostgreSQL. Las solicitudes usan tokens en memoria y renovación rotatoria. Al reiniciar se requiere iniciar sesión. Se necesita conexión. Las listas se actualizan al guardar y al pulsar actualizar. La consulta periódica cada dos minutos solo se usa al compartir o invitar. En el menú de la lista se puede renovar el plazo de tres meses y abrir la web para importar o exportar. Si hay un conflicto, revisa la nueva versión antes de volver a editar.

La versión anterior usaba Realm local sin cuenta. Esta versión no lee, sube ni elimina ese archivo. Antes de actualizar una instalación con datos, conserva una copia y traslada los pendientes con la versión anterior disponible. No desinstales la aplicación anterior sin respaldarlos. No hay importador automático.

## Aplicación web independiente

- [webApp/src/wasmJsMain/kotlin](webApp/src/wasmJsMain/kotlin) contiene la interfaz, el estado, las operaciones de listas y la transferencia de archivos en Kotlin. La entrada es `Main.kt`.
- [webApp/src/wasmJsMain/resources](webApp/src/wasmJsMain/resources) contiene HTML, CSS e imágenes. `browser.js` conecta el módulo Wasm con el DOM, las descargas, la red y las funciones del navegador.
- [shared/src/commonMain/kotlin](shared/src/commonMain/kotlin) contiene los modelos, las plantillas y las reglas de fechas comunes con `composeApp`.
- El portal de XDataCore enlaza a la aplicación. Ambos usan la misma API. En web, el token de acceso queda en memoria y la cookie de renovación es HttpOnly. La sesión del portal es independiente. La caché solo conserva archivos estáticos.

Desde la raíz del repositorio, con un navegador moderno compatible con WasmGC, JDK 21 y el SDK de Android configurado, ejecuta en PowerShell lo siguiente.

```powershell
.\gradlew.bat :webApp:site
```

La salida de producción es `webApp/build/site`. Para probar la interfaz en Chrome con una API simulada, instala Playwright localmente con `npm install --prefix webApp --no-save --package-lock=false playwright` y ejecuta `node webApp/test/browser.cjs` desde la raíz. El modo `LIVE_TODO=1` usa los archivos publicados y mantiene las peticiones de la API simuladas.

Para publicar después de comprobar la compilación, usa una cuenta de Firebase con acceso al proyecto ToDoKMP.

```powershell
Push-Location webApp
try { firebase deploy --only hosting --project todokmp-4691f } finally { Pop-Location }
```

La configuración de [Firebase Hosting](webApp/firebase.json) está limitada al sitio `todokmp-4691f`. Publicar aquí no requiere compilar ni desplegar el portal. Para cambiar de dominio hay que verificar TLS, CORS con credenciales, la cookie de renovación y los enlaces de acceso.

## Desarrollo

Se necesita JDK 17, Android SDK 36 y el wrapper Gradle del repositorio. En Windows usa `gradlew.bat`. En macOS puedes usar `sh gradlew`.

- `gradlew.bat :composeApp:desktopTest :composeApp:assembleDebug`
- `gradlew.bat :composeApp:run` abre escritorio. Con `TODO_LOCAL_DEV=1` solo en escritorio, apunta a `http://localhost:5180` para pruebas con datos ficticios.
- La prueba de integración de escritorio usa `TODO_TEST_EMAIL` terminado en `@example.test` y `TODO_TEST_PASSWORD` contra la API local. Sin ambas variables se omite. Genera la cuenta sintética con el comando de desarrollo `seed-test-client` de la API.
- `gradlew.bat :composeApp:bundleRelease :composeApp:assembleRelease` produce paquetes sin la firma de publicación. No se guardan claves de firma en el proyecto.
- En Windows, con PowerShell 7 y Android SDK 36, ejecuta `./scripts/Check-Android.ps1 <ruta.apk>` o indica el AAB. Comprueba los segmentos de carga de bibliotecas de 64 bits. Para APK comprueba también alineación ZIP e imprime permisos y versión. No sustituye las pruebas en dispositivo.
- Para iOS usa macOS y Xcode, abre `iosApp/iosApp.xcodeproj` y verifica el equipo de firma y el identificador final. Se incluyen iPhone ARM64 y simulador ARM64.

Consulta [la guía de publicación](docs/PUBLICACION.md) y el [aviso sobre derechos](NOTICE.md).
