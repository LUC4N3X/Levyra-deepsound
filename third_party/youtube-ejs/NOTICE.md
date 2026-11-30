# Local YouTube solver sources

The source files listed in `UPSTREAM.json` come from
[yt-dlp/ejs](https://github.com/yt-dlp/ejs/tree/09951307c20889b03f2c1761c7ca9c17ee04db0d),
under the Unlicense in `LICENSE`. The manifest records upstream and local hashes; `nsig.ts` extracts two helpers to keep function complexity bounded, preserving behavior. `entry.ts` and `build.mjs` are Levyra's integration.

The bundle includes Meriyah 7.4.2 and Astring 1.9.0, both MIT-licensed. Their
complete license texts and EJS's Unlicense are packaged with the runtime resource
under `levyra-extraction/src/main/resources/youtube-ejs/licenses/`.

QuickJS-KT 1.1.0 is an Apache-2.0 runtime dependency. It embeds Bellard QuickJS
at commit `25197744030a9659b5a6e6f861ae78981b5fce07`, under the MIT license.
Both license texts are packaged in the same resource directory. QuickJS-NG was
evaluated as a reference; no QuickJS-NG code or binary is added.

Build the checked-in bundle with Node.js and npm:

```sh
cd third_party/youtube-ejs
npm ci --ignore-scripts
npm run build
```

The lockfile pins the parser, generator and build tool. Runtime execution does
not use npm, Node.js, a downloaded solver, a module loader, or a remote service.
The Kotlin preparer retains definitions and prototype helpers; AST discovery
receives at most 128,000 characters of candidate definitions and early string
pools. Failed candidates are ignored, and conflicting successful results fail
closed. The full player's AST is deliberately not constructed.
