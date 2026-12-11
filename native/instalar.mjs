// Copia el código nativo de Oro (alertas con la app cerrada + widgets) al proyecto Android
// que crea `npx cap add android`. Se ejecuta en GitHub Actions antes de compilar el APK.
import fs from 'node:fs';
import path from 'node:path';

const raiz = path.resolve(path.dirname(new URL(import.meta.url).pathname), '..');
const app = path.join(raiz, 'android', 'app', 'src', 'main');
const cfg = JSON.parse(fs.readFileSync(path.join(raiz, 'capacitor.config.json'), 'utf8'));
const pkg = cfg.appId;                                  // com.andrews.oro
if (!fs.existsSync(app)) { console.error('No existe android/app/src/main. Ejecuta antes: npx cap add android'); process.exit(1); }

// 1) Java
const javaDir = path.join(app, 'java', ...pkg.split('.'));
fs.mkdirSync(javaDir, { recursive: true });
for (const f of fs.readdirSync(path.join(raiz, 'native', 'java'))) {
  const src = fs.readFileSync(path.join(raiz, 'native', 'java', f), 'utf8').replace(/^package [\w.]+;/m, `package ${pkg};`);
  fs.writeFileSync(path.join(javaDir, f), src);
  console.log('java  →', path.relative(raiz, path.join(javaDir, f)));
}

// 2) Recursos
const copiar = (de, a) => { for (const f of fs.readdirSync(de)) { const s = path.join(de, f), d = path.join(a, f);
  if (fs.statSync(s).isDirectory()) { fs.mkdirSync(d, { recursive: true }); copiar(s, d); } else { fs.copyFileSync(s, d); console.log('res   →', path.relative(raiz, d)); } } };
copiar(path.join(raiz, 'native', 'res'), path.join(app, 'res'));

// 3) Manifiesto
const mf = path.join(app, 'AndroidManifest.xml');
let x = fs.readFileSync(mf, 'utf8');
if (!x.includes('.OroWidget"')) {
  const bloque = `
        <receiver android:name=".OroWidget" android:exported="false" android:label="@string/oro_w_nombre">
            <intent-filter><action android:name="android.appwidget.action.APPWIDGET_UPDATE" /></intent-filter>
            <meta-data android:name="android.appwidget.provider" android:resource="@xml/oro_widget_info" />
        </receiver>
        <receiver android:name=".OroWidgetMini" android:exported="false" android:label="@string/oro_w_mini_nombre">
            <intent-filter><action android:name="android.appwidget.action.APPWIDGET_UPDATE" /></intent-filter>
            <meta-data android:name="android.appwidget.provider" android:resource="@xml/oro_widget_mini_info" />
        </receiver>
        <service android:name=".OroJob" android:permission="android.permission.BIND_JOB_SERVICE" android:exported="false" />
    </application>`;
  x = x.replace(/\s*<\/application>/, bloque);
  if (!x.includes('android.permission.RECEIVE_BOOT_COMPLETED')) x = x.replace(/<\/manifest>/, '    <uses-permission android:name="android.permission.RECEIVE_BOOT_COMPLETED" />\n</manifest>');
  if (!x.includes('android.permission.POST_NOTIFICATIONS')) x = x.replace(/<\/manifest>/, '    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />\n</manifest>');
  // la cámara del teléfono para «Tomar foto» (Android 11+ necesita declararlo)
  if (!x.includes('android.media.action.IMAGE_CAPTURE')) x = x.replace(/<\/manifest>/, '    <queries><intent><action android:name="android.media.action.IMAGE_CAPTURE" /></intent></queries>\n</manifest>');
  fs.writeFileSync(mf, x);
  console.log('manifiesto actualizado');
}
console.log('Código nativo de Oro instalado ✓');
