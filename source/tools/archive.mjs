import { inflateRawSync, deflateRawSync } from 'node:zlib';
import assert from 'node:assert/strict';

export function readArchive(data) {
    let end = data.length - 22;
    while (end >= 0 && data.readUInt32LE(end) !== 0x06054b50) {
        end--;
    }
    assert(end >= 0, 'Missing ZIP directory');
    const result = new Map();
    const count = data.readUInt16LE(end + 10);
    let offset = data.readUInt32LE(end + 16);
    for (let index = 0; index < count; index++) {
        assert.equal(data.readUInt32LE(offset), 0x02014b50);
        const method = data.readUInt16LE(offset + 10);
        const size = data.readUInt32LE(offset + 20);
        const nameLength = data.readUInt16LE(offset + 28);
        const extraLength = data.readUInt16LE(offset + 30);
        const commentLength = data.readUInt16LE(offset + 32);
        const local = data.readUInt32LE(offset + 42);
        const name = data.subarray(offset + 46, offset + 46 + nameLength).toString();
        const start = local + 30 + data.readUInt16LE(local + 26) + data.readUInt16LE(local + 28);
        const compressed = data.subarray(start, start + size);
        assert(method === 0 || method === 8, 'Unsupported ZIP compression');
        assert(!result.has(name), 'Duplicate ZIP entry');
        result.set(name, method === 8 ? inflateRawSync(compressed) : compressed);
        offset += 46 + nameLength + extraLength + commentLength;
    }
    return result;
}

function crc32(data) {
    let value = 0xFFFFFFFF;
    for (const byte of data) {
        value ^= byte;
        for (let bit = 0; bit < 8; bit++) {
            value = (value >>> 1) ^ ((value & 1) ? 0xEDB88320 : 0);
        }
    }
    return (value ^ 0xFFFFFFFF) >>> 0;
}

export function writeArchive(entries) {
    const localParts = [];
    const centralParts = [];
    let offset = 0;
    for (const [name, raw] of [...entries].sort(([left], [right]) => left.localeCompare(right))) {
        const content = Buffer.isBuffer(raw) ? raw : Buffer.from(raw);
        const nameBytes = Buffer.from(name);
        const compressed = deflateRawSync(content, { level: 9 });
        const checksum = crc32(content);
        const local = Buffer.alloc(30);
        local.writeUInt32LE(0x04034b50, 0);
        local.writeUInt16LE(20, 4);
        local.writeUInt16LE(0x800, 6);
        local.writeUInt16LE(8, 8);
        local.writeUInt16LE(0x21, 12);
        local.writeUInt32LE(checksum, 14);
        local.writeUInt32LE(compressed.length, 18);
        local.writeUInt32LE(content.length, 22);
        local.writeUInt16LE(nameBytes.length, 26);
        const central = Buffer.alloc(46);
        central.writeUInt32LE(0x02014b50, 0);
        central.writeUInt16LE(20, 4);
        central.writeUInt16LE(20, 6);
        central.writeUInt16LE(0x800, 8);
        central.writeUInt16LE(8, 10);
        central.writeUInt16LE(0x21, 14);
        central.writeUInt32LE(checksum, 16);
        central.writeUInt32LE(compressed.length, 20);
        central.writeUInt32LE(content.length, 24);
        central.writeUInt16LE(nameBytes.length, 28);
        central.writeUInt32LE(offset, 42);
        localParts.push(local, nameBytes, compressed);
        centralParts.push(central, nameBytes);
        offset += local.length + nameBytes.length + compressed.length;
    }
    const directory = Buffer.concat(centralParts);
    const end = Buffer.alloc(22);
    end.writeUInt32LE(0x06054b50, 0);
    end.writeUInt16LE(entries.size, 8);
    end.writeUInt16LE(entries.size, 10);
    end.writeUInt32LE(directory.length, 12);
    end.writeUInt32LE(offset, 16);
    return Buffer.concat([...localParts, directory, end]);
}
