# Verificación de la versión 1.1.1

La versión 1.1.1 amplía el soporte del APK Android a API 29 (Android 10); Wear OS conserva API 30. Se sustituyeron las APIs de colecciones y ventanas que requerían Android 11, manteniendo el esquema SQLite y el protocolo de sincronización existentes.

La compilación release, lint de los tres módulos y las tres pruebas unitarias finalizaron correctamente. Las 36 comprobaciones completas de regresión se ejecutaron sobre Android API 36 con el APK release.

En una tablet física con Android 10 se aprobaron 11 comprobaciones del modo `smoke` sobre el APK release. El modo `smoke` del runner comprueba la compatibilidad sin borrar la base real: utiliza bases temporales con nombres únicos para escrituras, validaciones, topes y copias CSV/JSON. La base principal solo se consulta; su número de registros se comprueba antes y después. También verifica el arranque de la actividad, el puente nativo y el ancho de la interfaz en el WebView del dispositivo.

```sh
adb -s DEVICE_SERIAL shell am instrument -w -e mode smoke app.orbita.ledger.test/app.orbita.mobile.VerificationRunner
```

El modo completo y el de capturas continúan restringidos a emuladores desechables. Las imágenes publicadas corresponden a datos sintéticos y a la interfaz de la versión 1.1.0.

# Verificación anterior: versión 1.1.0

La aplicación se compiló para Android y Wear OS con JDK 21, SDK 36 y Gradle 9.8.2. Las tareas de ensamblado de release y lint de ambos módulos finalizaron correctamente. La suite de cálculo decimal contiene tres pruebas unitarias.

La suite instrumentada `VerificationRunner` verifica 36 condiciones con bases aisladas y datos inventados. Incluye los límites exactos de color, importes grandes y pequeños, prioridad de reglas mensuales, excepciones sin tope, eliminación de reglas, aislamiento por moneda, importación/exportación CSV y JSON, formato anterior, migración de esquema sin pérdida de registros, consejos por categoría, notificaciones, deduplicación y controles del editor en español e inglés.

El runner rechaza dispositivos físicos antes de preparar las bases de prueba. El modo de captura sí sustituye la base del emulador: debe utilizarse exclusivamente en un emulador desechable.

```sh
./gradlew :shared:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
adb -s EMULATOR_SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
adb -s EMULATOR_SERIAL install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s EMULATOR_SERIAL shell am instrument -w app.orbita.ledger.test/app.orbita.mobile.VerificationRunner
```

Las imágenes publicadas muestran gastos ficticios. Se comprobó el ajuste de ancho del dashboard en teléfono de 1080 × 2400 y tablet de 2560 × 1600; la captura Wear OS corresponde a una pantalla circular de 454 × 454. Se revisaron el dashboard, editor, modo claro/oscuro, inglés y las notificaciones nativas amarillas y rojas. El renderizado final de una notificación depende de Android y del fabricante; el degradé pertenece al contenido expandido.

La integración continua compila los dos módulos, ejecuta lint, las pruebas unitarias y el control de privacidad. La suite instrumentada se ejecuta localmente y no forma parte del job actual de CI.

La migración de datos, los cálculos y los avisos se verificaron automáticamente. La sincronización física entre fabricantes, el consumo prolongado de batería y la accesibilidad con lectores de pantalla requieren una matriz adicional de pruebas: aparecen en el [TO-DO](ROADMAP.md). Las capturas no sustituyen estas verificaciones.
