# Tarjetas de estudio con gestos

Aplicación Android para crear mazos de tarjetas y repasarlas. En el modo de estudio, inclina el dispositivo a la derecha para avanzar, a la izquierda para retroceder y sacúdelo para alternar entre pregunta y respuesta. También puedes usar los botones en pantalla. Los mazos se guardan localmente con SQLite.

## Abrir en Android Studio

1. Clona el repositorio o descarga el ZIP desde GitHub y descomprímelo.
2. Usa Android Studio Rabbit 2 (2026.2.2) o una versión posterior compatible con Android Gradle Plugin 9.5. En el SDK Manager, instala Android SDK Platform 37.0 y Android SDK Build-Tools 36.0.0.
3. En Android Studio, selecciona **Open** y elige la carpeta que contiene `settings.gradle.kts`. Usa el JDK 25 integrado para Gradle. La primera sincronización necesita conexión a internet para descargar el wrapper y las dependencias.
4. Selecciona la configuración **app**, elige un emulador o un dispositivo con Android 8.0 (API 26) o posterior y pulsa **Run**. Para probar los gestos con movimiento físico, usa un dispositivo con acelerómetro.

## Compilar desde la terminal

Con JDK 25 y el SDK de Android configurados, ejecuta el comando correspondiente desde la raíz del proyecto.

**Windows (PowerShell)**

```powershell
.\gradlew.bat :app:assembleDebug
```

**macOS o Linux**

```sh
./gradlew :app:assembleDebug
```

El APK se genera en `app/build/outputs/apk/debug/app-debug.apk`.

## Instalar el APK

Descarga [TarjetasGestos-v1.0.apk](https://github.com/Andres-JA/sensores-moviles/releases/download/v1.0.0/TarjetasGestos-v1.0.apk), ábrelo en un dispositivo con Android 8.0 o posterior y confirma la instalación. Si Android lo solicita, permite instalar desde la aplicación con la que abriste el archivo. El APK de la versión 1.0 está firmado en modo debug.
