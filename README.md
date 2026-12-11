# Oro

App para llevar la inversión en compras de **oro de mina y prendas** para revender a joyerías mayoristas:
contabilidad por lotes, calculadoras de compra, mercado en vivo con gráficos de hasta 15 años, tasa del dólar,
recibos, alertas de precio y guía de términos.

Este repositorio genera **dos apps** automáticamente cada vez que subes un cambio a `main`:

| App | Cómo se obtiene |
|---|---|
| **Web instalable** | `https://TU-USUARIO.github.io/oro/` → en Chrome: menú ⋮ → **Instalar app** |
| **Android (.apk)** | Pestaña **Releases** del repositorio → descargar `Oro-1.0.N.apk` |

## Estructura

```
www/                 la app (index.html), manifest, service worker e íconos
assets/              íconos y pantalla de inicio para Android
native/              código Android propio: avisos con la app cerrada y widgets (se instala solo al compilar)
tests/               revisión automática (errores y diseño) que corre antes de publicar
keystore/            firma fija del APK (para actualizar sin borrar datos)
capacitor.config.json, package.json
.github/workflows/   pages.yml (web) y android.yml (APK)
```

## Actualizar la app

Reemplaza `www/index.html` por la versión nueva y súbelo. En unos minutos:
- la web se actualiza sola (al abrirla avisa "Nueva versión lista");
- aparece un APK nuevo en **Releases**, que se instala encima del anterior.

## Datos

Los datos viven solo en cada teléfono/navegador. La web, el APK y el archivo HTML viejo **no comparten datos**:
para pasarlos usa ⚙️ Ajustes → Respaldo → *Respaldar ahora* en la vieja y *Restaurar* en la nueva.
