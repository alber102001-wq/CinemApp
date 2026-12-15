<div align="center">

<img src="docs/banner-cinemapp.jpg" alt="CinemApp Banner" width="100%" />

<br />

<img src="web/icon-512.png" alt="CinemApp Icon" width="96" />

# 📼 CinemApp

### Tu videoteca VHS personal en la nube para Android

[![Descargar APK](https://img.shields.io/badge/Descargar_APK-Última_Versión-E5372A?style=for-the-badge&logo=android&logoColor=white)](https://github.com/alber102001-wq/CinemApp/releases/latest)
[![Android 7.0+](https://img.shields.io/badge/Android-7.0%2B_(API_24)-34C759?style=for-the-badge&logo=android&logoColor=white)](https://github.com/alber102001-wq/CinemApp/releases/latest)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack_Compose-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)](#tecnologías)
[![Firebase](https://img.shields.io/badge/Firebase-Auth_%26_Firestore-FFCA28?style=for-the-badge&logo=firebase&logoColor=black)](#tecnologías)

<p align="center">
  Cataloga tus <b>películas y series</b> en una estantería de madera realista con lomos VHS únicos, puntúalas, escribe tus reseñas, comparte tarjetas visuales en redes y visita las videotecas de tus amigos.
</p>

[⬇️ Descargar APK](#-descargar-e-instalar-el-apk) · [✨ Funciones](#-qué-puedes-hacer-con-cinemapp) · [👥 Modo Social](#-perfiles-y-amigos) · [🐛 Reportar un fallo](https://github.com/alber102001-wq/CinemApp/issues)

</div>

---

## ⬇️ Descargar e instalar el APK

> **¿Quieres probar la app directamente en tu Android sin compilar nada?**

1. Entra en la última versión publicada:
   👉 **[Ir a Descargas (Releases)](https://github.com/alber102001-wq/CinemApp/releases/latest)**
2. Baja hasta la sección **Assets** y toca **`app-release.apk`** para descargarlo.
3. Abre el archivo descargado en tu móvil:
   - Si Android te pide permiso para **"Instalar aplicaciones desconocidas"**, actívalo para tu navegador o gestor de archivos.
   - Si **Google Play Protect** muestra un aviso por ser una app externa a Play Store, pulsa **Más detalles → Instalar de todas formas**.
4. Inicia sesión con tu **cuenta de Google** y empieza a montar tu videoteca.

---

## ✨ Qué puedes hacer con CinemApp

| Función | Descripción |
| :--- | :--- |
| 🪵 **Estantería VHS realista** | Mueble de madera con iluminación cálida, letrero de neón, zoom con pellizco (*pinch-to-zoom*) y doble toque por balda. |
| 🎨 **Lomos y carátulas 3D únicas** | Cada cinta genera un lomo con tipografía, colores, desgaste y textura propios según su género y póster. Al abrirla gira en 3D mostrando su carátula. |
| ⭐ **Notas, reseñas y pegatinas** | Puntúa de `0.5` a `5.0` estrellas (con pegatina dorada `★ 5` en el lomo) o marca títulos como **Pendientes** (pegatina amarilla `RESERVADA`). |
| 🎬 **Buscador TMDB integrado** | Busca cualquier película o serie al instante y carga póster, logo oficial, director, reparto, año y géneros automáticamente. |
| 📊 **Estadísticas anuales** | Gráfico mensual de títulos vistos, nota media, mejores películas y generador de imagen resumen **"Mi año en CinemApp"** (`9:16`) para compartir. |
| 📤 **Tarjetas para redes sociales** | Genera imágenes verticales (`1080×1920`) con tus reseñas y notas listas para Instagram Stories, WhatsApp o X. |
| ☁️ **Sincronización y copia local** | Tu colección se guarda en tu cuenta de Google y además puedes exportar/importar copias en formato `.json`. |

---

## 👥 Perfiles y Amigos

- **Perfil personal editable**: Al entrar con Google se crea tu perfil automáticamente con tu nombre y un `@alias` único (puedes cambiar tu foto, nombre, `@alias`, biografía y color de avatar).
- **Privacidad a tu medida**: Elige entre **Perfil Público** (cualquiera puede seguirte) o **Perfil Privado** (solo ven tu estantería quienes tú aceptes mediante solicitud de amistad).
- **Modo Visita en solo lectura**: Entra en la estantería de tus amigos, filtra por género/año/nota, compara vuestras puntuaciones (*"Tu nota vs. Su nota"*) y añade sus recomendaciones a tus **Pendientes** con un toque.

---

## 🔒 Privacidad y Seguridad

- **Inicio de sesión seguro** mediante Google Sign-In y Firebase Authentication.
- **Sin claves API expuestas**: las consultas a TMDB pasan por un *proxy* HTTPS seguro sin incluir claves en el APK.
- **Aislamiento de datos**: tu correo electrónico nunca se muestra en tu perfil público y las reglas de Firestore impiden que terceros modifiquen tu colección.

---

## 🛠️ Tecnologías

- **Android nativo**: Kotlin + Jetpack Compose + Material 3
- **Gráficos 2D/3D**: Motor procedural propio (`Canvas` / `Bitmap`) para madera, lomos VHS, pegatinas y tarjetas `1080×1920`
- **Backend y Nube**: Firebase Authentication, Cloud Firestore y Cloudflare Workers (proxy TMDB)

---

<div align="center">
  <sub>Hecho con cariño para amantes del cine y del videoclub · <a href="https://github.com/alber102001-wq/CinemApp/releases/latest">Descargar última versión</a></sub>
</div>
