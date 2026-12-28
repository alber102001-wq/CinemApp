---
description: Reglas permanentes de flujo de trabajo en 4 pasos (Android -> Desktop/Web -> GitHub -> Reddit y Web oficial), estética VHS y seguridad para CinemApp.
---

# Reglas del Proyecto CinemApp

## 1. Flujo de Trabajo Obligatorio (4 Pasos)
1. **Solo Android mientras iteramos (`app/`)**: Durante el desarrollo, pruebas y ajustes de nuevas funciones o cambios, **solo se modifica la app de Android** (`app/`). No se tocan las demás plataformas hasta que el usuario dé su visto bueno.
2. **Al aprobar, compilar y subir → Replicar a todas las plataformas**: Cuando el usuario dé el visto bueno y pida compilar y subir a GitHub, **SIEMPRE** se deben aplicar todos esos cambios al resto de plataformas donde existe la app (actualmente **Escritorio Rust/Tauri** y **Web PWA** en `desktop/` → `docs/app/`), con sus adaptaciones necesarias para ordenador (ancho completo, menús amplios, etc.) y compilar tanto el APK de Android como la versión Web (`npm run build:web`).
3. **Preparar la subida a GitHub**: Dejar todo commiteado, subido a `main` y preparar todos los pasos claros para publicar la nueva Release en GitHub (incluyendo el APK de Android y el flujo de GitHub Actions para el `.exe` en Rust).
4. **Difusión y Web oficial**: Al finalizar cada lanzamiento, elaborar automáticamente un **post listo para publicar en Reddit** con las novedades de la versión **y actualizar la página web oficial de la app** (`docs/index.html`, `docs/app.js`, capturas y descripciones) con los cambios y todo lo necesario.

## 2. Invariantes de Producto y Estética
- **Paridad 1:1 de VHS**: El motor procedural de lomos y carátulas en `desktop/src/engine/vhsArtEngine.js` debe mantenerse fiel a `app/src/main/java/com/example/art/VhsArtEngine.kt` (41 tipografías, desgaste fractal, pegatinas y carátula 3D).
- **Sin edición de lomo**: No incluir opciones para personalizar/editar el lomo en ninguna plataforma (Android, Escritorio ni Web).
- **Valoración limpia**: Usar estrellas interactivas (con medias estrellas) sin filas de botones numéricos.

## 3. Seguridad y Comunicación
- Nunca subir secretos privados (`.env`, `*.jks`, `*.keystore`, clave real de TMDB). La clave real de TMDB vive únicamente como secreto en Cloudflare Worker (`worker/tmdb-proxy.js`).
- Nunca revocar claves cliente públicas de Firebase (`google-services.json` / `desktop/src/services/firebase.js`) sin reemplazarlas primero, ya que rompería el inicio de sesión de los usuarios.
- Responder siempre en **español claro, directo y sin jerga innecesaria** para un usuario no programador.
