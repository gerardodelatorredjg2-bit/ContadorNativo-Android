# Contador y Cuadre — Android nativo

Aplicación Android escrita en Java con interfaz nativa. No contiene WebView, HTML, JavaScript ni requiere conexión a Internet.

## Funciones del HTML original conservadas

- Contador de billetes con las 12 denominaciones: 20.000, 10.000, 5.000, 2.000, 1.000, 500, 200, 100, 50, 20, 10 y 5.
- Subtotales por denominación, total en efectivo, transferencias y total general.
- Inventario compartido entre Día 1 y Día 2.
- Existencia inicial, entradas (incluye sumas con el formato `413+604`), roturas, disponible, existencia final, vendido, precio e importe.
- Traspaso automático del final del Día 1 al inicial del Día 2.
- Entradas del Día 2, cálculo de vendidos a partir de la existencia final y precio heredado del Día 1 cuando el precio del Día 2 está vacío.
- Productos marcados como «Venta Día».
- Añadir, renombrar, ocultar, recuperar y eliminar productos.
- Reinicio de cifras conservando nombres y productos.
- Resumen final acumulado y exportación a TXT mediante el selector de archivos Android.
- Los diez productos y los valores iniciales del HTML original.

## Datos locales y privacidad

El conteo y el inventario se guardan automáticamente en `SharedPreferences`, dentro del almacenamiento privado de la aplicación. No se envían a servidores. La copia de seguridad automática del sistema está desactivada.

## Compatibilidad

- Android 5.0 (API 21) o posterior.
- Una sola APK universal para las ABI Android habituales (ARMv7, ARM64, x86 y x86_64). El proyecto es Java puro y no incluye bibliotecas nativas `.so` ni filtros de ABI.
- Interfaz adaptable a orientación vertical y horizontal.
- No solicita permiso de Internet.

La APK de depuración se firma automáticamente con la clave de depuración de Android. Para publicar en Play Store se requiere una firma de lanzamiento propia.
