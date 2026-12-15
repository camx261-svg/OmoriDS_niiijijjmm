// Desktop stand-in for the Android side (GameServer.kt + NodeBridge.kt), to boot the exact
// same page in desktop Chrome:  node tools/dev-server.js [OMORI folder] [key file] [port]
// then open http://localhost:8686/www/index.html. Game logs print here.
'use strict';
const http = require('http');
const nfs = require('fs');
const npath = require('path');

const gameDir = npath.resolve(process.argv[2] || 'OMORI');
const key = nfs.readFileSync(process.argv[3] || 'dev/omori.key', 'utf8').trim();
const port = +(process.argv[4] || 8686);
const assets = npath.join(__dirname, '../android/app/src/main/assets/ds');

// Same rules as GameFs.kt
function resolve(v) {
    const parts = [];
    for (const s of String(v).replace(/\\/g, '/').split('/')) {
        if (!s || s === '.') continue;
        if (s === '..') parts.pop(); else parts.push(s);
    }
    if (parts[0] !== 'game') return null;
    let cur = gameDir;
    for (let i = 1; i < parts.length; i++) {
        let names = [];
        try { names = nfs.readdirSync(cur); } catch (e) { }
        const real = names.includes(parts[i]) ? parts[i] : names.find(n => n.toLowerCase() === parts[i].toLowerCase());
        if (real) { cur = npath.join(cur, real); continue; }
        return npath.join(cur, ...parts.slice(i));
    }
    return cur;
}
const isFile = f => { try { return nfs.statSync(f).isFile(); } catch (e) { return false; } };

const native = {
    exists: p => { const f = resolve(p); return !!f && nfs.existsSync(f); },
    readB64: p => { const f = resolve(p); return isFile(f) ? nfs.readFileSync(f).toString('base64') : null; },
    readText: p => { const f = resolve(p); return isFile(f) ? nfs.readFileSync(f, 'utf8') : null; },
    stat: p => { const f = resolve(p); try { const s = nfs.statSync(f); return JSON.stringify({ file: s.isFile(), dir: s.isDirectory(), size: s.size, mtime: s.mtimeMs }); } catch (e) { return null; } },
    readdir: p => { const f = resolve(p); try { return JSON.stringify(nfs.readdirSync(f).sort()); } catch (e) { return null; } },
    writeText: (p, t) => { try { nfs.writeFileSync(resolve(p), t); return true; } catch (e) { return false; } },
    writeB64: (p, b) => { try { nfs.writeFileSync(resolve(p), Buffer.from(b, 'base64')); return true; } catch (e) { return false; } },
    appendText: (p, t) => { try { nfs.appendFileSync(resolve(p), t); return true; } catch (e) { return false; } },
    mkdir: (p, r) => { const f = resolve(p); try { if (nfs.existsSync(f)) return r; nfs.mkdirSync(f, { recursive: r }); return true; } catch (e) { return false; } },
    unlink: p => { try { nfs.unlinkSync(resolve(p)); return true; } catch (e) { return false; } },
    rmdir: p => { try { nfs.rmdirSync(resolve(p)); return true; } catch (e) { return false; } },
    rename: (a, b) => { try { nfs.renameSync(resolve(a), resolve(b)); return true; } catch (e) { return false; } },
    log: m => { console.log('[game]', m); return null; },
    quit: () => { console.log('[game] quit()'); return null; },
    openUrl: u => { console.log('[game] openUrl', u); return null; },
    achievementUnlocked: n => { console.log('[game] achievement', n); return null; },
    companionState: () => null, companionBattle: () => null, companionPos: () => null, companionMap: () => null, companionResult: () => null,
};
// Never touch the real save files from the desktop test: writes are logged and dropped
// unless DS_WRITABLE=1.
if (!process.env.DS_WRITABLE) {
    for (const op of ['writeText', 'writeB64', 'appendText', 'mkdir', 'unlink', 'rmdir', 'rename']) {
        native[op] = (p) => { console.log(`[write skipped] ${op} ${p}`); return true; };
    }
}

// In the page, __dsNative calls become synchronous XHRs to /__native (like the Android JS bridge).
const bridgeJs = `window.__dsNative = new Proxy({}, { get: function (_, op) { return function () {
  var x = new XMLHttpRequest(); x.open('POST', '/__native/' + op, false);
  x.send(JSON.stringify(Array.prototype.slice.call(arguments))); return JSON.parse(x.responseText).r; }; } });
console.log = (function (orig) { return function () { orig.apply(console, arguments); try { __dsNative.log('[console] ' + Array.prototype.join.call(arguments, ' ')); } catch (e) {} }; })(console.log);
console.error = (function (orig) { return function () { orig.apply(console, arguments); try { __dsNative.log('[console.error] ' + Array.prototype.join.call(arguments, ' ')); } catch (e) {} }; })(console.error);
console.warn = (function (orig) { return function () { orig.apply(console, arguments); try { __dsNative.log('[console.warn] ' + Array.prototype.join.call(arguments, ' ')); } catch (e) {} }; })(console.warn);
`;

const mime = { html: 'text/html', js: 'application/javascript', json: 'application/json', css: 'text/css', png: 'image/png', ogg: 'audio/ogg', webm: 'video/webm', ttf: 'font/ttf', otf: 'font/otf', txt: 'text/plain' };
const mimeFor = f => mime[npath.extname(f).slice(1).toLowerCase()] || 'application/octet-stream';

http.createServer((req, res) => {
    const url = new URL(req.url, 'http://x');
    // Same as GameServer.lenientDecode: OMORI has files like "$DW_OMORI_RUN%(8).rpgmvp".
    const p = url.pathname.replace(/(%[0-9a-fA-F]{2})+/g, m => { try { return decodeURIComponent(m); } catch (e) { return m; } });
    if (req.method === 'POST' && p.startsWith('/__native/')) {
        let body = '';
        req.setEncoding('utf8');
        req.on('data', c => body += c);
        req.on('end', () => {
            const op = p.slice('/__native/'.length);
            let r = null;
            try { r = native[op](...JSON.parse(body || '[]')); } catch (e) { console.log('[native error]', op, e.message); }
            res.writeHead(200, { 'Content-Type': 'application/json' });
            res.end(JSON.stringify({ r: r === undefined ? null : r }));
        });
        return;
    }
    const send = (code, type, data) => { res.writeHead(code, { 'Content-Type': type, 'Cache-Control': 'no-store' }); res.end(data); };
    if (p === '/www/' || p === '/www/index.html') {
        const html = nfs.readFileSync(npath.join(assets, 'boot.html'), 'utf8')
            .replace('<script src="/__ds/config.js"></script>', '<script src="/__ds/bridge.js"></script><script src="/__ds/config.js"></script>');
        return send(200, 'text/html', html);
    }
    if (p === '/__ds/bridge.js') return send(200, 'application/javascript', bridgeJs);
    if (p === '/__ds/config.js') return send(200, 'application/javascript', `window.__dsConfig = ${JSON.stringify({ argv: ['--' + key], version: 'dev' })};`);
    if (p.startsWith('/__ds/')) {
        const f = npath.join(assets, p.slice(6));
        return isFile(f) ? send(200, mimeFor(f), nfs.readFileSync(f)) : send(404, 'text/plain', '');
    }
    if (p.startsWith('/www/')) {
        const f = resolve('/game' + p);
        if (isFile(f)) return send(200, mimeFor(f), nfs.readFileSync(f));
        console.log('[404]', p);
        return send(404, 'text/plain', '');
    }
    send(404, 'text/plain', '');
}).listen(port, () => console.log(`OMORI DS dev server: http://localhost:${port}/www/index.html  (game: ${gameDir})`));
