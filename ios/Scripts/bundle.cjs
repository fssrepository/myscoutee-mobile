const fs = require('node:fs');
const path = require('node:path');
const { createRequire } = require('node:module');
const ios = path.resolve(__dirname, '..');
const frontend = path.resolve(ios, '../android/myscoutee-frontend');
const fromFrontend = createRequire(path.join(frontend, 'package.json'));
const esbuild = fromFrontend('esbuild');
const { PNG } = fromFrontend('pngjs');
const prod = path.join(frontend, 'prod');
const read = file => fs.readFileSync(path.join(prod, file));
const resources = path.join(ios, 'build/AppResources');
const icons = path.join(ios, 'build/Assets.xcassets/AppIcon.appiconset');
fs.mkdirSync(resources, { recursive: true });
fs.mkdirSync(icons, { recursive: true });

// Keep the normal server origin for /api, WebSockets and user media. Package all Angular
// code (including lazy chunks) and fonts in the local document loaded by WebKit.
const { main } = JSON.parse(read('startup-bundles.json'));
let html = read('index.html').toString();
const style = html.match(/<link rel="stylesheet" href="(styles-[^"]+\.css)"/)?.[1];
const entry = '<script src="' + main + '" type="module"></script>';
if (!style || !html.includes(entry)) throw new Error('Unrecognized Angular output');
function bundle(file) {
  const result = esbuild.buildSync({
    entryPoints: [path.join(prod, file)], write: false, format: 'esm', bundle: true,
    minify: true, target: 'safari16.4', legalComments: 'inline', metafile: true,
    loader: { '.woff': 'dataurl', '.woff2': 'dataurl' }
  });
  if (result.outputFiles.length !== 1 || Object.values(result.metafile.outputs).some(output => output.imports.some(item => !item.path.startsWith('data:'))))
    throw new Error('Unexpected external module in ' + file);
  return result.outputFiles[0].text;
}
const css = bundle(style);
const js = bundle(main);
if (!js.includes('MyScouteeMobile') || /<\/script\b/i.test(js)) throw new Error('Invalid iOS application script');
html = html.replace(/<script id="myscoutee-landing-debug-recorder"[^>]+><\/script>/, '')
  .replace(/<link rel="(?:modulepreload|stylesheet|preload|manifest|apple-touch-icon|icon)"[^>]*>/g, '')
  .replace('src="assets/logo/heart.webp"', 'src="data:image/webp;base64,' + read('assets/logo/heart.webp').toString('base64') + '"')
  .replace('</head>', () => '<style>' + css + '</style></head>')
  .replace(entry, () => '<script type="module">' + js + '</script>');
fs.writeFileSync(path.join(resources, 'index.html'), html);
fs.copyFileSync(path.join(prod, '3rdpartylicenses.txt'), path.join(resources, '3rdpartylicenses.txt'));

// App Store icons must be opaque RGB. Reuse the frontend's 1024-pixel artwork.
const icon = PNG.sync.read(read('assets/icon/myscoutee-meta-app-icon-1024.png'));
if (icon.width !== 1024 || icon.height !== 1024) throw new Error('Expected a 1024px app icon');
fs.writeFileSync(path.join(icons, 'AppIcon.png'), PNG.sync.write(icon, { colorType: 2 }));
const info = { author: 'xcode', version: 1 };
fs.writeFileSync(path.join(icons, '../Contents.json'), JSON.stringify({ info }));
fs.writeFileSync(path.join(icons, 'Contents.json'), JSON.stringify({ info,
  images: [{ idiom: 'universal', platform: 'ios', size: '1024x1024', filename: 'AppIcon.png' }] }));
console.log('Packaged Angular document, fonts and app icon for iOS');
