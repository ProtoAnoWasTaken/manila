import { copyFile } from 'node:fs/promises';
import { dirname, resolve, basename, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { bundle } from './bundle.mjs';

const root = resolve(dirname(fileURLToPath(import.meta.url)), '../..');
const result = await bundle(root);
const destination = join(root, 'test version', basename(result.output));
await copyFile(result.output, destination);
console.log(JSON.stringify({ ...result, destination }, null, 4));
