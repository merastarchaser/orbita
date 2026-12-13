# Contribuir

Trabajar en una rama y abrir un pull request hacia `main`. Describir el problema y el comportamiento final, acompañados de pruebas pertinentes y capturas exclusivamente sintéticas.

Antes de solicitar revisión:

```sh
python3 tools/privacy_scan.py
./gradlew :shared:testDebugUnitTest :app:lintDebug :wear:lintDebug :app:assembleDebug :wear:assembleDebug
```

No incluir bases, gastos reales, diagnósticos privados, claves, credenciales, rutas locales o identificadores de hardware. El código de prueba instrumentado rechaza dispositivos físicos antes de preparar sus bases aisladas.

## Protección de main

La política solicitada requiere PR, una aprobación, revisión del CODEOWNER indicado en `.github/CODEOWNERS`, invalidación de aprobaciones al cambiar el código, conversaciones resueltas y CI satisfactorio. No deben permitirse bypasses, force pushes ni borrado de `main`. La protección se configura además en GitHub; CODEOWNERS por sí solo no la activa.

Solo el propietario indicado es CODEOWNER de todos los archivos. Otras aprobaciones no sustituyen la suya.

GitHub no permite que una persona apruebe su propio PR. Con esta política estricta, los PR deben tener un autor distinto del propietario que los revisa, por ejemplo un colaborador o una automatización autorizada. No se añade un bypass para evitar esa regla. El propietario conserva, como administrador de la cuenta, la capacidad de cambiar las reglas del repositorio.
