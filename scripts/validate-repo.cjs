#!/usr/bin/env node
// Zero-dependency repo sanity check for SmartisanMusic-Revived.
// Checks: required docs exist, launcher icon is a valid PNG, language-switch
// links inside the READMEs point to files that actually exist.
const fs = require('fs');
const path = require('path');

const root = process.cwd();
let failed = 0;
const ok = (m) => console.log('  ok  ' + m);
const bad = (m) => { failed++; console.error(' FAIL ' + m); };

console.log('== required files ==');
const required = [
  'README.md',
  'README.en.md',
  'THIRD_PARTY_NOTICES.md',
  'app/src/main/res/mipmap-xxhdpi/ic_launcher.png',
];
for (const f of required) {
  if (fs.existsSync(path.join(root, f))) ok(f);
  else bad(f + ' missing');
}

console.log('== launcher icon PNG signature ==');
const icon = path.join(root, 'app/src/main/res/mipmap-xxhdpi/ic_launcher.png');
if (fs.existsSync(icon)) {
  const buf = fs.readFileSync(icon);
  const sig = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]);
  if (buf.subarray(0, 8).equals(sig)) ok('valid PNG signature (' + buf.length + ' bytes)');
  else bad('ic_launcher.png is not a valid PNG');
}

console.log('== language-switch links ==');
for (const readme of ['README.md', 'README.en.md']) {
  const p = path.join(root, readme);
  if (!fs.existsSync(p)) continue;
  const txt = fs.readFileSync(p, 'utf8');
  const links = [...txt.matchAll(/href="([^"]+\.md)"/g)].map((m) => m[1]);
  const local = links.filter((l) => !/^https?:\/\//.test(l) && !l.startsWith('#'));
  if (local.length === 0) bad(readme + ': no local .md language link found');
  for (const l of local) {
    if (fs.existsSync(path.join(root, l))) ok(readme + ' -> ' + l);
    else bad(readme + ' -> ' + l + ' does not exist');
  }
}

if (failed) {
  console.error('\n' + failed + ' check(s) failed.');
  process.exit(1);
}
console.log('\nAll checks passed.');
