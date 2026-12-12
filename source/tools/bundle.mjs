import { readFile, writeFile, mkdir } from 'node:fs/promises';
import { join, dirname } from 'node:path';
import { createHash } from 'node:crypto';
import assert from 'node:assert/strict';
import { readArchive, writeArchive } from './archive.mjs';

export async function bundle(root, selectedVersions) {
    const matrix = JSON.parse(await readFile(join(root, 'source/compatibility.json'), 'utf8'));
    const targets = selectedVersions ? matrix.targets.filter(target => selectedVersions.includes(target.minecraft)) : matrix.targets;
    assert(targets.length > 0);
    if (selectedVersions) {
        assert.equal(targets.length, selectedVersions.length);
    }
    const entries = new Map();
    const nested = [];
    const inventory = [];
    for (const target of targets) {
        assert(target.adapter, 'Missing adapter for ' + target.minecraft);
        const name = 'manila-fb' + target.minecraft + '-b' + matrix.build + '.jar';
        const original = await readFile(join(root, 'test version', name));
        const archive = readArchive(original);
        const metadata = JSON.parse(archive.get('fabric.mod.json'));
        assert.equal(metadata.id, 'manila');
        assert.equal(metadata.environment, 'client');
        assert.equal(metadata.depends.minecraft, target.minecraft);
        assert.deepEqual(metadata.authors, ['ProtoAno']);
        assert.equal(metadata.license, 'LGPL-3.0-only');
        metadata.id = 'manila_adapter';
        metadata.name = 'Manila adapter for ' + target.minecraft;
        metadata.version = '0.' + matrix.build + '.' + matrix.targets.indexOf(target);
        metadata.depends.manila = '0.1.0+b' + matrix.build;
        archive.set('fabric.mod.json', Buffer.from(JSON.stringify(metadata, null, 4) + '\n'));
        const packaged = writeArchive(archive);
        const nestedPath = 'META-INF/jars/' + name;
        entries.set(nestedPath, packaged);
        nested.push({ file: nestedPath });
        inventory.push({
            minecraft: target.minecraft,
            adapter: target.adapter,
            file: nestedPath,
            sha256: createHash('sha256').update(packaged).digest('hex')
        });
    }
    const metadata = {
        schemaVersion: 1,
        id: 'manila',
        version: '0.1.0+b' + matrix.build,
        name: 'Manila',
        description: 'Configurable world-creation tabs with automatically selected version adapters.',
        authors: ['ProtoAno'],
        license: 'LGPL-3.0-only',
        environment: 'client',
        icon: 'assets/manila/icon.png',
        depends: {
            fabricloader: '>=0.20.1',
            minecraft: targets.map(target => target.minecraft),
            java: '>=17',
            'fabric-api': '*',
            manila_adapter: '*'
        },
        jars: nested
    };
    entries.set('fabric.mod.json', JSON.stringify(metadata, null, 4) + '\n');
    entries.set('manila-compatibility.json', JSON.stringify(inventory, null, 4) + '\n');
    for (const name of ['LICENSE', 'COPYING', 'NOTICE']) {
        entries.set(name, await readFile(join(root, name)));
    }
    entries.set('assets/manila/icon.png', await readFile(join(root, 'icon.png')));
    const outputName = 'manila-fb.uni-b' + matrix.build + '.jar';
    const output = join(root, 'build/universal', outputName);
    await mkdir(dirname(output), { recursive: true });
    await writeFile(output, writeArchive(entries));
    return { output, inventory };
}
