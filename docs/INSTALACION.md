# Instalación y actualización

Descargar en Releases el APK de Android para teléfono/tablet y el APK Wear OS para reloj. Requieren API 30 o superior. Para sincronizar se necesita un teléfono Android emparejado con Wear OS y Google Play Services.

Se puede instalar manualmente desde el sistema o usar ADB, seleccionando explícitamente cada destino:

```sh
adb devices
adb -s SERIAL_ANDROID install -r orbita-android-1.1.0.apk
adb -s SERIAL_WEAR install -r orbita-wear-1.1.0.apk
```

No se debe desinstalar para una actualización que conserve datos. Ambos APK deben tener el mismo paquete y certificado. Si una firma no coincide, conservar los datos exportándolos antes de decidir una reinstalación. Nunca se borra una base como solución automática a un problema de firma.

Al abrir por primera vez, importar CSV/JSON o comenzar sin datos. Para los topes, usar Ajustes; las notificaciones solo se envían si se opta por ellas y Android las permite. La app puede utilizarse con avisos internos aunque el permiso se deniegue.

Las compilaciones de evaluación se firman con una clave de desarrollo local que no se publica. Las generadas por cuenta propia pueden no ser compatibles con una instalación firmada en otra máquina. `SHA256SUMS` permite comprobar la integridad de las descargas de una release.
