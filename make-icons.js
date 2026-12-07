'use strict';

/* 生成 PWA 图标：与 favicon 同款，深色圆角方块里嵌一块白 */

const fs = require('fs');
const path = require('path');
const zlib = require('zlib');

function roundRect(x, y, w, h, left, top, r) {
  const right = left + w;
  const bottom = top + h;
  if (x < left || x > right || y < top || y > bottom) return false;
  const dx = Math.min(Math.max(left + r - x, 0), Math.max(x - (right - r), 0));
  const dy = Math.min(Math.max(top + r - y, 0), Math.max(y - (bottom - r), 0));
  return dx * dx + dy * dy <= r * r;
}

function make(size) {
  const SS = 4;
  const ink = [39, 49, 59];
  const paper = [255, 255, 255];
  const pad = size * 0.09;
  const side = size - pad * 2;
  const radius = side * 0.24;
  const inner = side * 0.43;
  const innerOff = pad + (side - inner) / 2;

  const raw = Buffer.alloc(size * size * 4);
  for (let y = 0; y < size; y++) {
    for (let x = 0; x < size; x++) {
      let r = 0, g = 0, b = 0, a = 0;
      for (let sy = 0; sy < SS; sy++) {
        for (let sx = 0; sx < SS; sx++) {
          const px = x + (sx + 0.5) / SS;
          const py = y + (sy + 0.5) / SS;
          if (!roundRect(px, py, side, side, pad, pad, radius)) continue;
          const c = roundRect(px, py, inner, inner, innerOff, innerOff, inner * 0.2) ? paper : ink;
          r += c[0]; g += c[1]; b += c[2]; a += 1;
        }
      }
      const n = SS * SS;
      const i = (y * size + x) * 4;
      raw[i] = Math.round(r / Math.max(a, 1));
      raw[i + 1] = Math.round(g / Math.max(a, 1));
      raw[i + 2] = Math.round(b / Math.max(a, 1));
      raw[i + 3] = Math.round((a / n) * 255);
    }
  }
  return raw;
}

function crc32(buf) {
  let c = ~0;
  for (let i = 0; i < buf.length; i++) {
    c ^= buf[i];
    for (let k = 0; k < 8; k++) c = (c >>> 1) ^ (0xEDB88320 & -(c & 1));
  }
  return ~c >>> 0;
}

function chunk(type, data) {
  const len = Buffer.alloc(4);
  len.writeUInt32BE(data.length, 0);
  const body = Buffer.concat([Buffer.from(type, 'ascii'), data]);
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(body), 0);
  return Buffer.concat([len, body, crc]);
}

function png(size) {
  const raw = make(size);
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(size, 0);
  ihdr.writeUInt32BE(size, 4);
  ihdr[8] = 8;
  ihdr[9] = 6;
  const rows = [];
  for (let y = 0; y < size; y++) {
    rows.push(Buffer.from([0]));
    rows.push(raw.subarray(y * size * 4, (y + 1) * size * 4));
  }
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A]),
    chunk('IHDR', ihdr),
    chunk('IDAT', zlib.deflateSync(Buffer.concat(rows), { level: 9 })),
    chunk('IEND', Buffer.alloc(0))
  ]);
}

[192, 512].forEach((size) => {
  const out = path.join(__dirname, 'icon-' + size + '.png');
  fs.writeFileSync(out, png(size));
  console.log('icon-' + size + '.png', fs.statSync(out).size, 'bytes');
});
