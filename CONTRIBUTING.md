# Contribuir

Trabajar en una rama y abrir un pull request hacia `main`. Describir el problema y el comportamiento final, acompañados de pruebas pertinentes y capturas exclusivamente sintéticas.

Antes de solicitar revisión:

```sh
python3 tools/privacy_scan.py
./gradlew :shared:testDebugUnitTest :app:lintDebug :wear:lintDebug :app:assembleDebug :wear:assembleDebug
```

No incluir bases, gastos reales, diagnósticos privados, claves, credenciales, rutas locales o identificadores de hardware. El código de prueba instrumentado rechaza dispositivos físicos antes de preparar sus bases aisladas.

## Protección de main

Para colaboradores sin permisos de administración, `main` exige PR, una aprobación del CODEOWNER indicado en `.github/CODEOWNERS`, invalidación de aprobaciones al cambiar el código, conversaciones resueltas y el check `verify` de GitHub Actions aprobado con la rama actualizada.

La administración tiene una excepción explícita: puede hacer push directo a `main` o integrar cambios sin PR ni aprobaciones. Los requisitos de revisión y CI pueden omitirse por esa excepción; el CI continúa ejecutándose después de cada push a `main`. La excepción se aplica a la identidad administradora desde cualquier equipo, no a un ordenador específico, y también alcanzaría a otras cuentas si recibieran ese rol en el futuro.

Force push y eliminación de `main` permanecen bloqueados para todos, incluidos administradores. La protección real se configura en GitHub; CODEOWNERS por sí solo no la activa.

El propietario indicado es el único CODEOWNER de todos los archivos. Para PR sujetos a las reglas, otras aprobaciones no sustituyen la suya. GitHub no permite aprobar un PR propio; la excepción de administración permite trabajar sin depender de una segunda cuenta.
