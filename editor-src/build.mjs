// Membundel src/main.js (CodeMirror 6) menjadi satu berkas IIFE untuk WebView Android.
// Jalankan dari folder editor-src: npm install && npm run build
import { build } from "esbuild";
import { dirname, resolve } from "node:path";
import { fileURLToPath } from "node:url";

const here = dirname(fileURLToPath(import.meta.url));

await build({
  entryPoints: [resolve(here, "src/main.js")],
  bundle: true,
  minify: true,
  format: "iife",
  target: "es2019",
  outfile: resolve(here, "../app/src/main/assets/editor/editor.js"),
  logLevel: "info",
});
