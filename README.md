# Pixel Minimal

Widget Android nativo de reloj y meteorología para Android 8.0 o posterior.

- Hora del sistema en formato 24 h, muy grande y centrada.
- Símbolo meteorológico minimalista de trazos finos en blanco y amarillo.
- Temperatura, descripción y fecha en una línea secundaria.
- Fondo transparente y tamaño redimensionable.
- Ciudad configurable desde la aplicación (por defecto, Jerez de la Frontera).
- Meteorología de Open-Meteo, sin clave API.

## Obtener el APK
Cada push a `main` ejecuta GitHub Actions y publica el APK debug como artefacto `Pixel-Minimal-debug`.
Abre la pestaña **Actions**, entra en la ejecución más reciente y descarga el artefacto.

## Limitaciones
Android no ofrece una API pública universal para leer todas las alarmas privadas de Google Clock. La frecuencia de actualización del widget puede verse afectada por las políticas de ahorro de batería.
