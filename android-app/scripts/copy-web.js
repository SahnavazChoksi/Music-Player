// Copies the web app (repo root) into www/ for Capacitor, and adds Capacitor's
// small runtime so the page can talk to the Android side (music scan, notification).
const fs = require('fs');
const path = require('path');
const root = path.resolve(__dirname, '..', '..');
const www = path.resolve(__dirname, '..', 'www');
fs.rmSync(www, { recursive: true, force: true });
fs.mkdirSync(www, { recursive: true });
for (const item of ['index.html', 'manifest.webmanifest', 'icons', 'audio']) {
  fs.cpSync(path.join(root, item), path.join(www, item), { recursive: true });
}
fs.copyFileSync(require.resolve('@capacitor/core/dist/capacitor.js'), path.join(www, 'capacitor.js'));
const page = path.join(www, 'index.html');
let html = fs.readFileSync(page, 'utf8');
if (!html.includes('src="capacitor.js"')) html = html.replace('</head>', '<script src="capacitor.js"></script>\n</head>');
fs.writeFileSync(page, html);
console.log('Copied web app into', www);
