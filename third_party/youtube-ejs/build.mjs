import { build } from 'esbuild';
import { fileURLToPath } from 'node:url';
import { readFile, mkdir, writeFile } from 'node:fs/promises';
const root = new URL('.', import.meta.url);
const output = new URL('../../levyra-extraction/src/main/resources/youtube-ejs/solver.js', root);
const result = await build({
    absWorkingDir: fileURLToPath(root), entryPoints: ['entry.ts'],
    bundle: true, write: false, format: 'iife', globalName: 'LevyraEjs',
    target: 'es2020', platform: 'neutral', minifyIdentifiers: true, minifySyntax: true,
    legalComments: 'inline',
    banner: { js: '/* EJS: Unlicense; Meriyah: ISC; Astring: MIT. See third_party/youtube-ejs/NOTICE.md. */' }
});
await mkdir(new URL('.', output), { recursive: true });
await writeFile(output, result.outputFiles[0].contents);
await mkdir(new URL('../../levyra-extraction/src/main/resources/youtube-ejs/licenses/', root), { recursive: true });
for (const [name, path] of [['ejs', 'LICENSE'], ['meriyah', 'node_modules/meriyah/LICENSE.md'], ['astring', 'node_modules/astring/LICENSE']]) {
    await writeFile(new URL(`../../levyra-extraction/src/main/resources/youtube-ejs/licenses/${name}.txt`, root), await readFile(new URL(path, root)));
}
