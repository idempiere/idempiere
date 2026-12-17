# Building `json-editor-bundle.js`

This directory contains the JavaScript source and build configuration for the browser bundle used by `org.adempiere.webui.component.JsonCodeEditor` (and `WJsonEditorDialog` / `TabLayoutJsonDesigner`).

The compiled output is committed at:

```
org.adempiere.ui.zk/WEB-INF/src/web/js/org/idempiere/jsoneditor/json-editor-bundle.js
```

It is registered as a lazy-loaded ZK JavaScript module (`org.idempiere.jsoneditor`) in `org.adempiere.ui.zk/WEB-INF/src/metainfo/zk/lang-addon.xml` and packaged via `org.adempiere.ui.zk/WEB-INF/src/web/js/org/idempiere/jsoneditor/zk.wpd`. Because this `jsoneditor/` directory is not listed in `build.properties` (`bin.includes`), build sources and `node_modules/` are never packaged into the OSGi bundle.

## Prerequisites

- **Node.js** 18+ (tested with Node 24)
- **npm** 9+

## Dependencies

- **CodeMirror 6** (`@codemirror/state`, `@codemirror/view`, `@codemirror/language`, `@codemirror/lang-json`, `@codemirror/autocomplete`, `@codemirror/lint`, `@codemirror/commands`, `@codemirror/search`, `@lezer/highlight`) — MIT license
- **`vscode-json-languageservice`** and **`vscode-languageserver-textdocument`** — MIT license (headless JSON Schema autocompletion, hover documentation, and validation engine)
- **`esbuild`** (devDependency) — MIT license (bundler/minifier)

## Build Steps

1. Install exact locked npm dependencies (only needed once or after updating `package.json` / `package-lock.json`):

   ```bash
   cd org.adempiere.ui.zk/jsoneditor
   npm ci
   ```

2. Edit `src/index.js` as needed, then build the minified IIFE bundle:

   ```bash
   npm run build
   ```

   This runs `node build.js`, which bundles `src/index.js` with `esbuild` into:

   ```
   ../WEB-INF/src/web/js/org/idempiere/jsoneditor/json-editor-bundle.js
   ```

   and prepends the `/*! @license ... */` banner from `../WEB-INF/src/web/js/org/idempiere/jsoneditor/THIRD-PARTY-NOTICES.txt`. If you add or upgrade dependencies, keep exact pinned versions in `package.json`, commit the updated `package-lock.json`, and update `THIRD-PARTY-NOTICES.txt` to match the bundled versions and licenses.

3. **Bump the ZK cache-busting version** in `org.adempiere.ui.zk/WEB-INF/src/metainfo/zk/lang-addon.xml`:

   ```xml
   <javascript-module name="org.idempiere.jsoneditor" version="YYYYMMDDHHmm"/>
   ```

   Updating the `version` attribute ensures browsers fetch the newly built bundle instead of serving a cached copy.

4. Rebuild `org.adempiere.ui.zk` (Maven/Tycho or Eclipse) and restart/reload the server.

## Notes

- Do **not** commit `node_modules/` (already ignored via `.gitignore` in this directory).
- The bundle exposes `window.idempiere.jsonEditor` (`mount`, `setValue`, `setSchema`, `setReadonly`, `setPlaceholder`, `focus`, `destroy`) and communicates user edits back to ZK via `zAu.send(new zk.Event(wgt, 'onJsonChange', { value }, { toServer: true }))`.
