# Control Parental (prototipo)

Límites diarios de uso por app, con bloqueo al pasarse. Android 8 o superior.

## Compilar sin computador (GitHub)
1. Crea un repositorio en github.com (puede ser privado).
2. Sube TODO el contenido de esta carpeta (incluida `.github`).
3. Pestaña **Actions** > "Compilar APK" > espera ~5 min.
4. Entra a la ejecución terminada y descarga **ControlParental-APK**.
5. Descomprime e instala `app-debug.apk` (permite "instalar apps desconocidas").

## Compilar con Android Studio
Abre esta carpeta, espera la sincronización y presiona Run con el teléfono conectado.

## Primer uso
1. Crea tu PIN.
2. Da los 2 permisos (estadísticas de uso y mostrar sobre otras apps).
3. Pon minutos a cada app (YouTube 60, otras 30) y toca "Activar vigilancia".

## Para la tablet
Instala el mismo APK. Cada aparato guarda sus propios límites.

## Limitaciones del prototipo
- Quien conozca el PIN o desinstale la app puede saltarse el control.
- Cada aparato se configura por separado (no hay sincronización).
