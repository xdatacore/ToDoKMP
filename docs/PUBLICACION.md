# ToDoKMP · Revisión previa a las tiendas

Documento de trabajo para la persona titular y su asesoría. No acredita registro, conformidad legal ni aprobación de ninguna tienda.

## Identidad y propiedad

- Confirmar la persona o sociedad que opera XDataCore, domicilio, identificación, correo de privacidad, países de lanzamiento y edades admitidas. La web obtiene los datos de `NEXT_PUBLIC_LEGAL_COMPANY_NAME`, `NEXT_PUBLIC_REGISTRATION_NUMBER`, `NEXT_PUBLIC_BUSINESS_ADDRESS` y `NEXT_PUBLIC_CONTACT_EMAIL`. Verificar que el editor de cada tienda, el dominio y los avisos correspondan al mismo responsable.
- La web toma Costa Rica como referencia. Revisar con asesoría el consentimiento informado, evidencia de aceptación, retiro, acceso, rectificación, retención de copias, proveedores, transferencias internacionales y requisitos aplicables en otros territorios. La casilla del cliente nativo no genera un registro de consentimiento en el servidor. Consultar la [Ley 8968](https://www.pgrweb.go.cr/DOCS/NORMAS/1/VIGENTE/L/2010-2019/2010-2014/2011/1153F/DCEF7.HTML) y el [reglamento](https://www.pgrweb.go.cr/DOCS/NORMAS/1/NOVIGEN/D/2010-2019/2010-2014/2012/12270/ECA61.HTML).
- Conservar historial de autoría, cesiones, contratos y procedencia de recursos. Verificar disponibilidad del nombre y símbolo en cada territorio antes de invertir en la marca. Revisar la inscripción de la obra con el [Registro Nacional de Costa Rica](https://www.rnpdigital.com/registro_Propiedad_intelectual/Documentos/PI_Servicios_Formularios/Formularios%20de%20Derecho%20de%20Autor/DPI-DAC-HOJA_REQUISITOS.pdf). No se ha presentado una solicitud ni comprobado la disponibilidad de marca.
- Confirmar si el código debe continuar público. Revisar [las condiciones de repositorios públicos de GitHub](https://docs.github.com/en/repositories/managing-your-repositorys-settings-and-features/customizing-your-repository/licensing-a-repository). El aviso de derechos no revoca permisos previos ni sustituye un acuerdo de confidencialidad. Inventariar las dependencias directas y transitivas en cada binario final, conservar sus textos de licencia y atribuciones y comprobar los derechos del icono antes de aprobar el arte.

Tras compilar el AAB, `./scripts/Android-Dependencies.ps1` lee el informe de dependencias generado por Android Gradle Plugin. La opción `-ResolvePublic` permite consultar los POM públicos que falten en caché en Google Maven y Maven Central para los grupos de terceros previstos. Para inventariar, usar `./scripts/Android-Dependencies.ps1 -ResolvePublic | Export-Csv inventario.csv -NoTypeInformation -Encoding utf8BOM`. La versión declarada por Gradle puede incluir plataformas de dependencias y metadatos multiplataforma. El inventario ayuda a revisar licencias y no demuestra por sí solo qué código se distribuye ni sustituye los avisos exigidos.

## Enlaces destinados a las fichas

Publicar la API con sus migraciones y el sitio bilingüe antes de usar estos enlaces. Comprobar que se abren sin login, desde el país de destino y desde cada dispositivo. La eliminación efectiva requiere verificación de identidad.

- [Privacidad](https://xdatacore.com/es/privacy) y [condiciones](https://xdatacore.com/es/terms).
- [Solicitud externa de eliminación](https://xdatacore.com/es/todo#delete-account) y [contacto](https://xdatacore.com/es#contact).
- En la app, abrir Mi cuenta y elegir Eliminar mi cuenta. Se confirma con contraseña. Se desactiva la cuenta común, se ocultan sus listas y el servidor informa la fecha límite de recuperación. Confirmar en producción el plazo de `accounts.recovery_days`, la ejecución del worker de anonimización y el ciclo de copias. La eliminación de una lista propia desde su menú es independiente del cierre de cuenta.

## Inventario para declaraciones de privacidad

| Categoría | Uso y alcance |
|---|---|
| Correo, identificador de cuenta, nombre del perfil y credenciales | Identidad y acceso en XDataCore. El servidor verifica la contraseña. El cliente nativo mantiene tokens en memoria. El registro y la recuperación abren la web. |
| Contenido generado por la persona | Listas, notas, cantidades, fechas sin hora, repeticiones, asignaciones, prioridad y estado vinculados a la cuenta. La segunda cuenta ve y modifica únicamente las listas a las que se unió. |
| Acceso compartido | Código de un uso, almacenado como resumen con clave. Al desconectar se anulan el código y la asignación de pareja. Los aportes a listas ajenas siguen en ellas. |
| Seguridad | Bloqueos entre dos cuentas y motivo opcional de denuncia. No se copia el texto a la cola de revisión. Al resolver se borran motivo y referencia de lista. La anonimización de cualquiera de las dos cuentas retira el bloqueo. |
| Infraestructura | Revisar datos técnicos, IP, registros, retención y subencargados del servidor y CDN. El cliente nativo no añade SDK publicitario ni de analítica. La web tiene su propia medición y preferencias. No declarar ausencia de recogida de datos. |

La sincronización usa HTTPS en la aplicación distribuida. No se ofrece cifrado de extremo a extremo. Verificar el tráfico real y el manifiesto combinado de cada paquete final. No usar cuentas reales en capturas. No prometer sincronización sin conexión ni recordatorios del sistema.

## Seguridad y moderación

Comprobar con dos cuentas la revocación y el bloqueo en ambas direcciones. Una denuncia se inicia en el menú de una lista compartida. El equipo autorizado revisa las denuncias mediante `GET /api/admin/planner/reports` con permiso `platform.clients`. Para resolver se usa `POST /api/admin/planner/reports/{id}/resolve`. La resolución no quita el bloqueo. Asignar personal, un canal de seguimiento y plazos de atención antes de abrir el servicio. Validar si se requieren filtros adicionales o mecanismos de recurso. Consultar [Google Play sobre contenido de usuarios](https://support.google.com/googleplay/android-developer/answer/9876937/) y [App Review Guidelines](https://developer.apple.com/app-store/review/guidelines/).

## Paquetes y envío

- **Google Play.** Confirmar el paquete `com.xdatacore.todokmp`, el número de versión, el [nivel objetivo vigente](https://support.google.com/googleplay/android-developer/answer/16561298?hl=en), la [compatibilidad de páginas de 16 KB](https://developer.android.com/guide/practices/page-sizes), la clave de carga, la firma y el canal de pruebas. Completar [Seguridad de los datos](https://support.google.com/googleplay/android-developer/answer/10787469) y [eliminación de cuenta](https://support.google.com/googleplay/android-developer/answer/13327111).
- **App Store.** Compilar y archivar en Mac con [Xcode y SDK admitidos](https://developer.apple.com/support/upcoming-requirements/requirement-20260428a/). Confirmar Bundle ID final, firma y perfiles. Revisar el informe de privacidad del archivo, los manifiestos y APIs de motivo obligatorio, la [declaración de privacidad](https://developer.apple.com/app-store/app-privacy-details/), clasificación por edades y exportación de cifrado. Probar con TestFlight. El cliente nativo ofrece correo y contraseña. Reevaluar el apartado 4.8 si se añaden proveedores externos.
- **AppGallery.** Seleccionar distribución Android donde esté disponible, validar formato, firma, identidad del desarrollador, región y [declaración de privacidad en AppGallery Connect](https://developer.huawei.com/consumer/en/doc/app/agc-help-release-app-privacy-state-0000002278878296/). Probar en un dispositivo Huawei sin servicios de Google. No se incluye una aplicación nativa HarmonyOS.
- En cada tienda preparar cuentas aisladas para revisión, entregar el acceso solo en el campo privado de revisión y rotarlo después. Verificar registro, recuperación, expiración de sesión, uso en pareja, bloqueo, denuncia, borrado y pérdida de conexión. Confirmar copia y restauración del servidor y una actualización desde la versión local anterior antes de distribuir.

## Texto propuesto para la ficha

**ToDoKMP**
Compras, viajes y rutinas en listas privadas o en pareja.

Organiza tus pendientes, añade cantidades y fechas y marca lo importante. Empieza con una plantilla o crea una lista desde cero. Comparte una sola lista con un código temporal, reparte tareas y sigue el progreso desde la app o la web. Necesitas conexión y una cuenta de XDataCore.
