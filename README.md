# Órbita

<img src="docs/images/orbita-icon.png" width="128" alt="Ícono de Órbita: nave sobre una órbita luminosa">

Gastos en perspectiva. App local para Android y Wear OS, con historial mensual/anual, conversión de monedas y topes opcionales de gasto.

**Versión 1.1.0 · Android 11+ · Wear OS con API 30+**

[Descargar APK desde Releases](https://github.com/merastarchaser/orbita/releases/latest) · [Funciones](docs/FUNCIONES.md) · [Arquitectura](docs/ARQUITECTURA.md) · [Privacidad](docs/PRIVACIDAD.md) · [TO-DO](docs/ROADMAP.md)

## Vista previa

Todas las imágenes de esta documentación usan datos ficticios generados en emuladores.

| Exceso inferior al 20 % | Exceso desde el 20 % | Configuración |
|---|---|---|
| ![Aviso amarillo](docs/images/phone-budget-yellow.png) | ![Aviso rojo](docs/images/phone-budget-red.png) | ![Editor de topes](docs/images/phone-budget-editor.png) |

| Tablet | Wear OS |
|---|---|
| ![Dashboard en tablet](docs/images/tablet-budget-red.png) | ![Inicio en Wear OS](docs/images/wear-home.png) |

Las notificaciones expandibles incluyen un degradé amarillo o rojo. Android mantiene el control del marco exterior y de su presentación en cada fabricante.

| Notificación amarilla | Notificación roja |
|---|---|
| ![Notificación amarilla](docs/images/phone-notification-yellow.png) | ![Notificación roja](docs/images/phone-notification-red.png) |

## Funciones

| Función | Comportamiento |
|---|---|
| Registro de gastos | Nombre, descripción, categoría, monto exacto, moneda, fecha y enlace; edición y eliminación. |
| Dashboard | Mes actual con registros o último mes anterior registrado, categoría principal, distribución, promedio por día y trayectoria. |
| Historial | Vista por mes/año, búsqueda, filtros por moneda y categoría; listas en grupos de 50. |
| Categorías y monedas | Categorías con ícono/color; monedas con código y entre 0 y 8 decimales. |
| Conversor | Tasas de referencia fechadas de Frankfurter, caché local y actualización al abrir si superan seis horas. |
| Topes opcionales | Por moneda: general para todos los meses, específico por mes y excepción para dejar un mes sin tope. |
| Avisos y consejos | Amarillo para exceso positivo menor al 20 %; rojo desde el 20 %. Consejo local según las categorías de mayor gasto. |
| Notificaciones | Al abrir, con permiso opcional; aviso expandido con degradé y protección de contenido en pantalla bloqueada. |
| Persistencia y copias | SQLite; exportación/importación CSV y JSON con previsualización, transacción y deduplicación por ID. |
| Wear OS | Captura nativa sin conexión; envío al teléfono emparejado, confirmación y cola persistente. |
| Personalización | Español/inglés, oscuro/claro/sistema, orden de tarjetas e iconografía. |
| Diagnóstico | Log rotativo de avisos/errores, visible y descargable; solicitud opcional de diagnóstico del reloj. |

Los totales de monedas diferentes se mantienen separados. La app no convierte retroactivamente compras usando una tasa actual.

## Topes en un minuto

1. Abrir **Ajustes → Topes mensuales → Establecer tope**.
2. Elegir la moneda, **Todos los meses** o un **Mes específico**, y el importe.
3. Elegir si se desean notificaciones. Si Android pide permiso, el usuario puede aceptarlo o continuar con los avisos del dashboard.
4. Editar o eliminar el tope cuando sea necesario. Un tope específico prevalece sobre el general; al eliminarlo vuelve a regir el general. «Sin tope para este mes» crea una excepción explícita.

Sin un tope efectivo no aparece ningún aviso. Alcanzar exactamente el importe tampoco dispara una advertencia. El color usa la comparación decimal exacta; el porcentaje visible se trunca a un decimal para que un 19,99 % no se presente como 20 %.

## Compilar

Se necesita JDK 21, Android SDK 36 y Build Tools 36.0.0. Configurar `ANDROID_HOME` o crear un `local.properties` local con `sdk.dir`.

```sh
./gradlew :shared:testDebugUnitTest :app:assembleDebug :wear:assembleDebug
./tools/build.sh
```

`tools/build.sh` produce ambos APK optimizados y `SHA256SUMS` en `artifacts/`, carpeta excluida del historial. Los APK de esta versión son compilaciones de evaluación firmadas con una clave de desarrollo local. No se publica ninguna clave privada. Las compilaciones hechas en otra máquina pueden tener una firma diferente; para actualizar una instalación existente debe conservarse el certificado usado por esa instalación.

Las descargas oficiales de este repositorio se encuentran en **Releases**; el código fuente no contiene bases de datos ni gastos precargados. [Instrucciones de instalación](docs/INSTALACION.md).

## Verificación y contribuciones

```sh
python3 tools/privacy_scan.py
./gradlew :shared:testDebugUnitTest :app:lintDebug :wear:lintDebug
```

La suite instrumentada usa exclusivamente emuladores y datos sintéticos; rechaza dispositivos físicos antes de preparar sus bases aisladas. [Pruebas](docs/PRUEBAS.md).

La rama `main` exige PR, revisión del CODEOWNER y CI a colaboradores sin permisos de administración. La administración tiene una excepción para push directo sin PR ni aprobaciones; force push y eliminación permanecen bloqueados para todos. [Proceso de contribución y protección](CONTRIBUTING.md). La configuración real de protección se administra en GitHub; el archivo CODEOWNERS por sí solo no bloquea pushes.

## Diseño y referencias

El ícono es un diseño vectorial original: una nave sobre una órbita, con capas y degradados. Se tomó como referencia general la [guía de íconos de Apple](https://developer.apple.com/design/human-interface-guidelines/app-icons/); no se incorporaron imágenes ni íconos de otras apps.

Fuentes técnicas: [Data Layer](https://developer.android.com/training/wearables/data/overview), [notificaciones Android](https://developer.android.com/develop/ui/views/notifications/custom-notification), [Frankfurter](https://frankfurter.dev/). Los consejos generales de organización del gasto siguen el enfoque de registrar, revisar y planificar de [Your Money, Your Goals](https://www.consumerfinance.gov/consumer-tools/educator-tools/your-money-your-goals/toolkit/); se generan localmente y no usan servicios de IA.
