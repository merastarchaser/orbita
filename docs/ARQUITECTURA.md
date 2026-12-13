# Arquitectura

## Módulos

| Módulo | Responsabilidad |
|---|---|
| `app` | Actividad Android, interfaz local adaptable, archivos SAF y notificaciones de topes. |
| `wear` | Captura nativa para pantalla circular y cola local. |
| `shared` | Validación, SQLite, cálculos exactos, límites, conversión, diagnóstico y sincronización. |

La WebView sirve únicamente recursos empaquetados desde un origen HTTPS interceptado. Se bloquean navegación remota, acceso directo a archivos, contenido mixto y conexiones web. Los enlaces se abren mediante una acción explícita en el navegador del sistema. El trabajo de entrada/salida del teléfono se ejecuta en una cola serial.

```mermaid
flowchart TD
  UI[Interfaz del teléfono] --> Bridge[Puente local y SAF]
  Bridge --> Store[Repositorio SQLite]
  Store --> Budgets[Motor de topes]
  Budgets --> Warning[Aviso en dashboard]
  Budgets --> Notify[Notificación opcional al abrir]
  Bridge --> FX[Proveedor HTTPS de tasas]
  Watch[Captura nativa en reloj] --> Outbox[SQLite y cola persistente]
  Outbox --> Work[Trabajo de entrega]
  Work --> Layer[Wear Data Layer]
  Layer --> Store
  Store --> Ack[Confirmación por ID]
  Ack --> Outbox
```

## Esquema 2

- `expenses`: ID, propietario local, campos del gasto, fecha, modificación UTC, origen y marcador de eliminación.
- `categories`: ID, nombre, ícono y color.
- `currencies`: código, nombre y precisión.
- `rates`: base/destino, tasa, fecha de fuente y recepción.
- `outbox`: registros del reloj pendientes de envío o confirmación.
- `preferences`: apariencia, idioma, dashboard, moneda base y avisos.
- `budgets`: clave compuesta moneda/período, importe, activación y modificación.
- `alert_state`: huella y fecha del último aviso por moneda; estado derivado no exportable.

La migración 1→2 crea solo `budgets` y `alert_state`; conserva las tablas y registros existentes. No hay recuperación destructiva automática.

Se utilizan claves foráneas, WAL e índice por estado/moneda/fecha. Los cálculos de gasto y umbral usan `BigDecimal`; la interfaz utiliza `BigInt` para sumar importes. El punto flotante se reserva a proporciones visuales de gráficas.

## Consumo

No hay servicio permanente, escaneo Bluetooth continuo ni trabajos periódicos para topes. El conversor actualiza al abrir según caché. La sincronización se activa con registros nuevos y reintenta con espera exponencial. Los avisos se deduplican por día y condición.

El snapshot de la interfaz es adecuado para el límite de importación actual. Para volúmenes mayores, la paginación y agregación completamente consultadas en SQLite forman parte del roadmap.
