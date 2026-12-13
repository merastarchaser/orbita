# Privacidad y contenido público

Los APK comienzan sin gastos, límites ni cuentas precargadas. Las imágenes y pruebas usan exclusivamente datos sintéticos.

La base vive en el almacenamiento privado de la app. Las copias se exportan mediante el selector de archivos de Android únicamente cuando se solicita. Las copias automáticas del sistema están desactivadas en esta versión; desinstalar elimina los datos locales.

No hay anuncios, analítica ni envío de gastos a servicios de IA. El proveedor de tasas recibe la moneda base, no nombres, montos, enlaces, categorías ni topes. Google Play Services administra el transporte entre instalaciones emparejadas; Data Layer puede usar Bluetooth o un intermediario de Google con cifrado de extremo a extremo.

Los consejos se calculan localmente. Los avisos usan visibilidad privada en pantalla bloqueada; Android y los ajustes del usuario controlan la presentación final.

Los logs de la app excluyen mensajes de excepción con contenido financiero. Antes de compartir un archivo de diagnóstico conviene revisarlo; la app no recopila registros del sistema u otras aplicaciones.

El repositorio excluye bases, respaldos, logs de ejecución, claves, configuración local de SDK y credenciales. El control `tools/privacy_scan.py` revisa archivos versionados para detectar formatos de credenciales, rutas de usuario y direcciones locales. Las capturas se revisan visualmente además del control automático. Este control es una ayuda y no reemplaza la revisión humana.

La cuenta pública del CODEOWNER aparece únicamente donde corresponde a la administración y ubicación del repositorio. No se incluyen identidades de usuarios de la aplicación ni información de hardware particular.
