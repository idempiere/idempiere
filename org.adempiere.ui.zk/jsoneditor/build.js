'use strict';

const fs = require('fs');
const path = require('path');
const esbuild = require('esbuild');

const outDir = path.resolve(__dirname, '../WEB-INF/src/web/js/org/idempiere/jsoneditor');
const noticesPath = path.join(outDir, 'THIRD-PARTY-NOTICES.txt');
const outfile = path.join(outDir, 'json-editor-bundle.js');

const notices = fs.readFileSync(noticesPath, 'utf8')
  .trim()
  .replace(/\*\//g, '* /');

const banner = [
  '/*!',
  ' * @license',
  ...notices.split(/\r?\n/).map((line) => (line ? ` * ${line}` : ' *')),
  ' */',
].join('\n');

esbuild.buildSync({
  entryPoints: [path.join(__dirname, 'src/index.js')],
  bundle: true,
  minify: true,
  format: 'iife',
  target: 'es2020',
  legalComments: 'eof',
  banner: { js: banner },
  nodePaths: process.env.NODE_PATH ? process.env.NODE_PATH.split(path.delimiter) : [],
  outfile,
});
