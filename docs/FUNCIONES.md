# Funciones y reglas de negocio

## Gastos, dashboard e historial

Cada gasto tiene ID estable, nombre, descripción opcional, categoría, monto, moneda, fecha local y enlace HTTP/HTTPS opcional. Los importes deben ser positivos y respetar los decimales de su moneda. Editar conserva el ID; eliminar deja un marcador para que una copia o entrega retrasada no lo recree.

Para cada moneda, el dashboard usa el mes actual si tiene registros. Si no los tiene, muestra el último mes anterior registrado. Los meses futuros no anticipan avisos. Se muestran total, categoría principal, promedio por día calendario del mes, distribución y evolución de seis meses. El historial permite consultar otros meses/años, buscar y filtrar sin mezclar monedas.

La lista presenta grupos de 50 filas para limitar el trabajo de la interfaz. La base sigue conservando todos los registros.

## Categorías, monedas y conversión

Una categoría tiene nombre, color e ícono. Las categorías nuevas se conservan localmente y se comparten con el reloj. Una moneda tiene código, nombre y precisión de 0 a 8 decimales. Cambiar la precisión de una moneda existente se rechaza para evitar reinterpretar importes guardados.

El conversor permite seleccionar una moneda base y consultar las demás agregadas. Frankfurter entrega tasas de referencia con fecha; no son cotizaciones de ejecución ni incluyen comisiones. La consulta se hace al abrir si falta caché o tiene más de seis horas, y manualmente con Actualizar. Ante una falla de red se conservan las tasas guardadas. Una moneda personalizada sin cotización se indica como no disponible y no bloquea las soportadas. Solo se envía el código de la moneda base al proveedor.

## Topes mensuales opcionales

Cada regla pertenece a una moneda y a un período: `*` significa todos los meses y `AAAA-MM` representa un mes específico.

Orden de resolución:

1. Si hay una regla específica del mes, se utiliza esa regla.
2. Si la regla específica está desactivada, el mes queda sin tope aunque exista uno general.
3. Si no hay regla específica, se utiliza la general.
4. Si no hay regla efectiva, no hay advertencia.

Se puede crear, modificar, eliminar y desactivar una regla mensual. Eliminar una regla mensual vuelve a aplicar la general. Desactivar un mes crea una excepción expresa. Los topes deben ser positivos; cero no se interpreta como «desactivado».

Solo se suman gastos activos de la misma moneda y del mes evaluado. Las categorías se ordenan por gasto; las dos principales se muestran junto al aviso. El consejo depende del ícono de la principal: alimentación, transporte, hogar, salud, ocio, compras, educación o consejo general. Los textos de salud sugieren planificación y margen para imprevistos, sin recomendar recortar atención necesaria.

## Gravedad exacta

| Condición | Resultado |
|---|---|
| Sin tope efectivo | Sin aviso |
| Gasto menor o igual al tope | Sin aviso |
| Exceso positivo menor al 20 % | Amarillo |
| Exceso igual o mayor al 20 % | Rojo |

El cálculo utiliza `BigDecimal`; no redondea el umbral para elegir color. El porcentaje visible se trunca a un decimal. Por ejemplo, un exceso de 19,99 % sigue siendo amarillo y se muestra como 19,9 %.

## Notificaciones

Los avisos de dispositivo son opcionales e independientes del dashboard. Android 13+ requiere `POST_NOTIFICATIONS`. Negar el permiso no impide registrar gastos ni ver advertencias dentro de la app.

Al abrir se revisan los topes. Se publica como máximo un aviso por moneda, mes, tope y gravedad en un día local. Un cambio de tope o de gravedad puede avisar inmediatamente. No hay alarmas periódicas ni sondeo en segundo plano para presupuestos. Eliminar/desactivar el tope o volver a estar dentro de él cancela su aviso.

El contenido expandido contiene un degradé amarillo o rojo, porcentaje y consejo. El marco exterior, la expansión y el aspecto final dependen de Android. Se utiliza visibilidad privada y una versión pública sin detalles financieros para la pantalla bloqueada. Al tocar el aviso se abre el dashboard de su moneda.

## Copias e intercambio

El JSON versión 2 incluye monedas, categorías, gastos, preferencias y topes. Se aceptan archivos versión 1 anteriores. Los montos son cadenas decimales y las fechas `AAAA-MM-DD`. El CSV nativo `orbita-v2` usa tipos de registro para conservar las mismas entidades; se acepta el formato anterior `orbita-v1`.

También se admite CSV simple con encabezados en español o inglés, coma o punto y coma, celdas entrecomilladas y saltos de línea. Para datos sin moneda se pide elegirla. Si hay ID, una importación repetida omite registros ya existentes; si no hay ID, cada fila se trata como nueva. Los registros existentes no se sobrescriben. Las categorías se reutilizan por nombre y las monedas deben conservar su precisión.

La importación valida todo el archivo y presenta un resumen antes de confirmar. Un error revierte la operación. Límites: 8 MB y 50.000 gastos por archivo. Los textos CSV con prefijos de fórmula se protegen para abrirlos en una hoja de cálculo y se restauran al reimportar el formato nativo.

No se exportan estados de entrega, caché de tasas, huellas de notificación ni logs como parte de la copia funcional.

## Wear OS y diagnóstico

El reloj ofrece captura nativa de todos los campos, con fecha predeterminada al día local. Puede guardar sin teléfono. Gasto y cola se escriben en la misma transacción; WorkManager entrega nuevos pendientes a Data Layer con reintentos exponenciales. El teléfono guarda por ID y responde con confirmación; el reloj entonces retira el pendiente. Una repetición conserva una sola fila.

El teléfono comparte categorías, monedas, idioma, tema y moneda base. Data Layer elige Bluetooth cuando existe el enlace directo; también puede usar el intermediario cifrado de Google cuando no está disponible. No se fuerza un transporte exclusivo.

El log privado conserva códigos, tipos de excepción y ubicaciones del código propio, sin mensajes que incluyan contenido financiero. Rota en dos archivos de aproximadamente 512 KB. Ajustes permite verlo y descargarlo; también se puede solicitar manualmente el log del reloj como un Asset. No se extraen logs del sistema ni de otras apps.
