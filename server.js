'use strict';

/* Rifle 后台提醒服务
   页面在 https 上打开时注册 Service Worker 并订阅推送；
   这个进程替她记着时间，页面关掉也能把消息推到手机。 */

const http = require('http');
const fs = require('fs');
const path = require('path');
const crypto = require('crypto');

const ROOT = __dirname;
const PORT = Number(process.env.PORT) || 3000;
const DATA_DIR = path.join(ROOT, 'data');
const DATA_FILE = path.join(DATA_DIR, 'state.json');

let webpush = null;
try { webpush = require('web-push'); } catch (e) { console.error('[rifle] web-push 未安装，推送不可用'); }

/* ---------- 状态 ---------- */

let state = {
  vapid: null,
  subs: [],
  plan: null,
  book: { day: '', away: false, late: false, due: {} }
};

function load() {
  try {
    const raw = JSON.parse(fs.readFileSync(DATA_FILE, 'utf8'));
    if (raw && typeof raw === 'object') state = Object.assign(state, raw);
  } catch (e) {}
  if (!state.vapid && webpush) {
    state.vapid = webpush.generateVAPIDKeys();
    save();
  }
  if (state.vapid && webpush) {
    webpush.setVapidDetails('mailto:rifle@local', state.vapid.publicKey, state.vapid.privateKey);
  }
  state.book = state.book || { day: '', away: false, late: false, due: {} };
}

let saveTimer = 0;
function save() {
  if (saveTimer) return;
  saveTimer = setTimeout(() => {
    saveTimer = 0;
    try {
      fs.mkdirSync(DATA_DIR, { recursive: true });
      fs.writeFileSync(DATA_FILE, JSON.stringify(state), 'utf8');
    } catch (e) {}
  }, 200);
}

/* ---------- 时间 ---------- */

const pad2 = (n) => String(n).padStart(2, '0');
const dayKey = (d) => d.getFullYear() + '-' + pad2(d.getMonth() + 1) + '-' + pad2(d.getDate());
function toMin(hhmm) {
  const m = /^(\d{1,2}):(\d{2})$/.exec(String(hhmm || ''));
  if (!m) return null;
  const h = Number(m[1]);
  const mi = Number(m[2]);
  if (h > 23 || mi > 59) return null;
  return h * 60 + mi;
}

/* ---------- 决定要不要说话 ---------- */

function decide(now) {
  const plan = state.plan;
  if (!plan || plan.notify !== true) return null;
  if (Date.now() - (Number(plan.seenAt) || 0) < 120000) return null;   /* 页面开着，交给页面自己弹 */

  const day = dayKey(now);
  if (state.book.day !== day) state.book = { day: day, away: false, late: false, due: {} };

  const mins = now.getHours() * 60 + now.getMinutes();
  const pending = Array.isArray(plan.pending) ? plan.pending.filter((t) => t && t.title) : [];
  const away = Math.max(
    Number(plan.awayDays) || 0,
    Math.floor((Date.now() - (Number(plan.lastVisit) || Date.now())) / 86400000)
  );

  if (away >= 2 && !state.book.away) {
    state.book.away = true;
    save();
    return {
      body: away >= 4
        ? '你已经 ' + away + ' 天没来了。日程堆在那儿，我也没处问。'
        : '两天没见你。忙归忙，别把自己排太满。',
      tag: 'away'
    };
  }

  if (plan.date !== day && pending.length && !state.book.late) {
    state.book.late = true;
    save();
    return { body: '昨天的「' + pending[0].title + '」还留着。今天接着做吗？', tag: 'stale' };
  }

  for (const t of pending) {
    const at = toMin(t.at);
    if (at === null) continue;
    const gap = at - mins;
    if (gap > 0 && gap <= 5) {
      const key = String(t.id || t.title);
      if (!state.book.due[key]) {
        state.book.due[key] = 1;
        save();
        return {
          body: gap <= 1 ? '「' + t.title + '」到点了。' : '「' + t.title + '」' + gap + ' 分钟后开始。',
          tag: 'due-' + key
        };
      }
    }
  }

  if (mins >= 20 * 60 && pending.length && !state.book.late) {
    state.book.late = true;
    save();
    return {
      body: pending.length === 1
        ? '「' + pending[0].title + '」还没做。你是不是忘了。'
        : '今天还剩 ' + pending.length + ' 件没做完，最晚的一件是「' + pending[0].title + '」。',
      tag: 'late'
    };
  }
  return null;
}

/* ---------- 推送 ---------- */

function sendAll(payload) {
  if (!webpush) return Promise.resolve({ sent: 0, failed: 0, reason: 'no web-push' });
  const body = JSON.stringify(payload);
  let sent = 0;
  let failed = 0;
  const dead = [];
  return Promise.all(state.subs.map((sub) => webpush.sendNotification(sub, body, { TTL: 3600 })
    .then(() => { sent++; })
    .catch((err) => {
      failed++;
      if (err && (err.statusCode === 404 || err.statusCode === 410)) dead.push(sub.endpoint);
    }))).then(() => {
    if (dead.length) {
      state.subs = state.subs.filter((s) => dead.indexOf(s.endpoint) < 0);
      save();
    }
    return { sent: sent, failed: failed };
  });
}

function tick() {
  const out = decide(new Date());
  if (!out) return;
  sendAll({ title: 'Rifle', body: out.body, tag: out.tag }).then((r) => {
    console.log('[rifle] push', out.tag, r.sent, 'ok', r.failed, 'fail');
  });
}

/* ---------- HTTP ---------- */

const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'text/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.png': 'image/png',
  '.webmanifest': 'application/manifest+json; charset=utf-8',
  '.ico': 'image/x-icon',
  '.json': 'application/json; charset=utf-8'
};

function send(res, code, data, headers) {
  const h = Object.assign({ 'Cache-Control': 'no-store' }, headers || {});
  if (typeof data === 'object' && data !== null && !Buffer.isBuffer(data)) {
    res.writeHead(code, Object.assign({ 'Content-Type': 'application/json; charset=utf-8' }, h));
    res.end(JSON.stringify(data));
  } else {
    res.writeHead(code, h);
    res.end(data);
  }
}

function readBody(req, limit) {
  return new Promise((resolve) => {
    let size = 0;
    const chunks = [];
    req.on('data', (c) => {
      size += c.length;
      if (size > (limit || 200000)) { req.destroy(); resolve(null); return; }
      chunks.push(c);
    });
    req.on('end', () => {
      try { resolve(JSON.parse(Buffer.concat(chunks).toString('utf8') || 'null')); }
      catch (e) { resolve(null); }
    });
    req.on('error', () => resolve(null));
  });
}

function serveFile(res, rel, extra) {
  const full = path.join(ROOT, rel);
  if (!full.startsWith(ROOT)) return send(res, 403, 'forbidden');
  fs.readFile(full, (err, buf) => {
    if (err) return send(res, 404, 'not found');
    send(res, 200, buf, Object.assign({ 'Content-Type': MIME[path.extname(full)] || 'application/octet-stream' }, extra || {}));
  });
}

const server = http.createServer(async (req, res) => {
  const url = new URL(req.url, 'http://' + (req.headers.host || 'localhost'));
  const p = url.pathname;

  if (p === '/api/key') {
    return send(res, 200, { key: state.vapid ? state.vapid.publicKey : '', count: state.subs.length });
  }

  if (p === '/api/sub' && req.method === 'POST') {
    const body = await readBody(req);
    if (!body || !body.endpoint) return send(res, 400, { ok: false, error: 'endpoint?' });
    const exists = state.subs.some((s) => s.endpoint === body.endpoint);
    if (!exists) state.subs.push({ endpoint: body.endpoint, keys: body.keys || {}, at: Date.now() });
    state.subs = state.subs.slice(-5);
    save();
    return send(res, 200, { ok: true, count: state.subs.length });
  }

  if (p === '/api/off' && req.method === 'POST') {
    const body = await readBody(req);
    if (body && body.endpoint) state.subs = state.subs.filter((s) => s.endpoint !== body.endpoint);
    save();
    return send(res, 200, { ok: true, count: state.subs.length });
  }

  if (p === '/api/plan' && req.method === 'POST') {
    const body = await readBody(req);
    if (!body) return send(res, 400, { ok: false });
    state.plan = Object.assign({}, body, { seenAt: Date.now() });
    save();
    return send(res, 200, { ok: true });
  }

  if (p === '/api/test' && req.method === 'POST') {
    const r = await sendAll({ title: 'Rifle', body: '这条是测试。关掉页面也收得到。', tag: 'test' });
    return send(res, 200, Object.assign({ ok: true, subs: state.subs.length }, r));
  }

  if (p === '/api/status') {
    return send(res, 200, {
      subs: state.subs.length,
      notify: !!(state.plan && state.plan.notify),
      planAge: state.plan ? Math.round((Date.now() - (state.plan.seenAt || 0)) / 1000) : null,
      pending: state.plan && state.plan.pending ? state.plan.pending.length : 0,
      now: new Date().toTimeString().slice(0, 5)
    });
  }

  if (p === '/sw.js') return serveFile(res, 'sw.js', { 'Service-Worker-Allowed': '/' });
  if (p === '/manifest.webmanifest') return serveFile(res, 'manifest.webmanifest');
  if (p === '/icon-192.png') return serveFile(res, 'icon-192.png');
  if (p === '/icon-512.png') return serveFile(res, 'icon-512.png');

  if (p === '/' || p === '/index.html') return serveFile(res, 'index.html');
  return send(res, 404, 'not found');
});

load();
if (require.main === module) {
  setInterval(tick, 30000);
  server.listen(PORT, '0.0.0.0', () => {
    console.log('[rifle] listening on ' + PORT + (webpush ? '' : ' (no push)'));
  });
}
module.exports = { decide: decide, state: state, tick: tick, load: load };
