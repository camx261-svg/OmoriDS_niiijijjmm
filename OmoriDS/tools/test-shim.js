// Runs android/app/src/main/assets/ds/nwshim.js in Node against the real game folder and
// checks it against Node's own crypto/path/Buffer. Usage:
//   node tools/test-shim.js <OMORI folder> <key file>
'use strict';
const vm = require('vm');
const nfs = require('fs');
const npath = require('path');
const ncrypto = require('crypto');
const assert = require('assert');

const gameDir = npath.resolve(process.argv[2] || 'OMORI');
const key = nfs.readFileSync(process.argv[3] || 'dev/omori.key', 'utf8').trim();
const shimSrc = nfs.readFileSync(npath.join(__dirname, '../android/app/src/main/assets/ds/nwshim.js'), 'utf8');

// Same resolution rules as GameFs.kt (case-insensitive, /game root).
function resolve(v) {
    const parts = [];
    for (const s of v.replace(/\\/g, '/').split('/')) {
        if (!s || s === '.') continue;
        if (s === '..') parts.pop(); else parts.push(s);
    }
    if (parts[0] !== 'game') return null;
    let cur = gameDir;
    for (let i = 1; i < parts.length; i++) {
        const exact = npath.join(cur, parts[i]);
        if (nfs.existsSync(exact) && nfs.readdirSync(cur).includes(parts[i])) { cur = exact; continue; }
        let names = [];
        try { names = nfs.readdirSync(cur); } catch (e) { }
        const real = names.find(n => n.toLowerCase() === parts[i].toLowerCase());
        if (real) { cur = npath.join(cur, real); continue; }
        return npath.join(cur, ...parts.slice(i));
    }
    return cur;
}
const written = [];
const native = {
    exists: p => { const f = resolve(p); return !!f && nfs.existsSync(f); },
    readB64: p => { const f = resolve(p); try { return nfs.statSync(f).isFile() ? nfs.readFileSync(f).toString('base64') : null; } catch (e) { return null; } },
    readText: p => { const f = resolve(p); try { return nfs.statSync(f).isFile() ? nfs.readFileSync(f, 'utf8') : null; } catch (e) { return null; } },
    stat: p => { const f = resolve(p); try { const s = nfs.statSync(f); return JSON.stringify({ file: s.isFile(), dir: s.isDirectory(), size: s.size, mtime: s.mtimeMs }); } catch (e) { return null; } },
    readdir: p => { const f = resolve(p); try { return JSON.stringify(nfs.readdirSync(f).sort()); } catch (e) { return null; } },
    writeText: (p, t) => { const f = resolve(p); try { nfs.writeFileSync(f, t); written.push(f); return true; } catch (e) { return false; } },
    writeB64: (p, b) => { const f = resolve(p); try { nfs.writeFileSync(f, Buffer.from(b, 'base64')); written.push(f); return true; } catch (e) { return false; } },
    appendText: (p, t) => { const f = resolve(p); try { nfs.appendFileSync(f, t); return true; } catch (e) { return false; } },
    mkdir: (p, r) => { const f = resolve(p); try { if (nfs.existsSync(f)) return r; nfs.mkdirSync(f, { recursive: r }); written.push(f); return true; } catch (e) { return false; } },
    unlink: p => { const f = resolve(p); try { nfs.unlinkSync(f); return true; } catch (e) { return false; } },
    rmdir: p => { const f = resolve(p); try { nfs.rmdirSync(f); return true; } catch (e) { return false; } },
    rename: (a, b) => { try { nfs.renameSync(resolve(a), resolve(b)); return true; } catch (e) { return false; } },
    log: m => { if (process.env.VERBOSE) console.log('  [native]', m); },
    quit: () => { }, openUrl: () => { },
};

class Navigator { get userAgent() { return "Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/120.0.0.0 Safari/537.36"; } }
const listeners = {};
const win = {
    __dsNative: native,
    __dsConfig: { argv: ['--' + key], version: 'test' },
    TextEncoder, TextDecoder, atob, btoa, performance, Promise, BigInt, Proxy, JSON, Math, Date, Error, RangeError, TypeError,
    Uint8Array, Int32Array, ArrayBuffer, Array, Object, String, Number, Boolean, RegExp, Function, Symbol, console,
    setTimeout, clearTimeout, decodeURIComponent,
    crypto: ncrypto.webcrypto,
    Navigator, navigator: new Navigator(), location: { reload() { } },
    Event: class { constructor(t) { this.type = t; } },
    addEventListener: (t, f) => { (listeners[t] = listeners[t] || []).push(f); },
    dispatchEvent: e => { (listeners[e.type] || []).forEach(f => f(e)); },
};
win.window = win;
const ctx = vm.createContext(win);
vm.runInContext(shimSrc, ctx, { filename: 'nwshim.js' });
const W = ctx;

let passed = 0;
function test(name, fn) {
    try { fn(); passed++; console.log('ok   ' + name); }
    catch (e) { console.log('FAIL ' + name + '\n     ' + (e.stack || e)); process.exitCode = 1; }
}
const nodeDecrypt = (buf) => {
    const d = ncrypto.createDecipheriv('aes-256-ctr', key, buf.slice(0, 16));
    return Buffer.concat([d.update(buf.slice(16)), d.final()]);
};
const run = (code) => vm.runInContext(code, ctx);

test('globals look like NW.js (Utils.isNwjs)', () => {
    assert.strictEqual(run("typeof require === 'function' && typeof process === 'object'"), true);
    assert.strictEqual(run('process.mainModule.filename'), '/game/www/index.html');
    assert.strictEqual(run('String(window.nw.App.argv).replace("--", "")'), key);
});

test('path matches node posix', () => {
    const cases = [['join', '/game/www', 'save/'], ['join', 'a', '../b', './c'], ['dirname', '/game/www/index.html'],
        ['basename', '/a/b/c.HERO', '.HERO'], ['extname', 'x/y.tar.gz'], ['resolve', 'steam_appid.txt'],
        ['resolve', '/game/www', '../x'], ['normalize', '/a//b/../c/.'], ['relative', '/a/b/c', '/a/d']];
    for (const [fn, ...args] of cases) {
        let expect = npath.posix[fn](...args);
        if (fn === 'resolve' && !args[0].startsWith('/')) expect = npath.posix.resolve('/game', ...args);
        assert.strictEqual(run(`require('path').${fn}(${args.map(a => JSON.stringify(a)).join(',')})`), expect, fn + ' ' + args);
    }
});

test('Buffer encodings round-trip', () => {
    run(`(function(){
        var s = 'héllo ✓ OMORI';
        if (Buffer.from(s).toString() !== s) throw new Error('utf8');
        var b = Buffer.from([0,1,2,250,255,128]);
        if (Buffer.from(b.toString('base64'), 'base64').toString('hex') !== '000102faff80') throw new Error('b64/hex');
        if (Buffer.concat([Buffer.from('ab'), Buffer.from('cd')]).toString() !== 'abcd') throw new Error('concat');
        var sl = b.slice(1, 3); sl[0] = 9; if (b[1] !== 9) throw new Error('slice must share memory');
        if (!Buffer.isBuffer(sl)) throw new Error('slice type');
    })()`);
    assert.strictEqual(run("Buffer.from('EpicGamerMoment!').toString('base64')"), Buffer.from('EpicGamerMoment!').toString('base64'));
});

test('AES-256-CTR equals node crypto (multi-chunk, counter carry)', () => {
    const iv = Buffer.from('ffffffffffffffffffffffffffffff00', 'hex');
    const data = ncrypto.randomBytes(5000);
    const c = ncrypto.createCipheriv('aes-256-ctr', key, iv);
    const expect = Buffer.concat([c.update(data), c.final()]).toString('hex');
    W.__t = { data: new Uint8Array(data), iv: new Uint8Array(iv), key };
    const got = run(`(function(){ var c = require('crypto').createCipheriv('aes-256-ctr', __t.key, Buffer.from(__t.iv));
        var d = Buffer.from(__t.data); return Buffer.concat([c.update(d.slice(0,17)), c.update(d.slice(17,4000)), c.update(d.slice(4000)), c.final()]).toString('hex'); })()`);
    assert.strictEqual(got, expect);
});

test('game Encryption.decrypt path on System.KEL (fs + crypto)', () => {
    const t0 = Date.now();
    const got = run(`(function(){
        const crypto = require("crypto"), fs = require('fs'), path = require('path');
        var base = path.dirname(process.mainModule.filename);
        var encrypted = fs.readFileSync(base + '/data/System.KEL');
        const iv = encrypted.slice(0,16); encrypted = encrypted.slice(16);
        const d = crypto.createDecipheriv("aes-256-ctr", String(window.nw.App.argv).replace("--", ""), iv);
        return JSON.parse(Buffer.concat([d.update(encrypted), d.final()]).toString()).gameTitle;
    })()`);
    const expect = JSON.parse(nodeDecrypt(nfs.readFileSync(npath.join(gameDir, 'www/data/System.KEL'))).toString()).gameTitle;
    assert.strictEqual(got, expect);
    console.log('     gameTitle =', JSON.stringify(got), `(${Date.now() - t0} ms)`);
});

test('largest data file decrypts identically (Enemies.KEL)', () => {
    const t0 = Date.now();
    const got = run(`(function(){ var b = require('fs').readFileSync('/game/www/data/Enemies.KEL');
        var d = require('crypto').createDecipheriv('aes-256-ctr', String(nw.App.argv).replace('--',''), b.slice(0,16));
        return Buffer.concat([d.update(b.slice(16)), d.final()]).toString('base64'); })()`);
    assert.strictEqual(got, nodeDecrypt(nfs.readFileSync(npath.join(gameDir, 'www/data/Enemies.KEL'))).toString('base64'));
    console.log(`     ${Date.now() - t0} ms for 1.8 MB`);
});

test('plugin .OMORI decrypts to valid JS', () => {
    const src = run(`(function(){ var b = require('fs').readFileSync('/game/www/js/plugins/GTP_OmoriFixes.OMORI');
        var d = require('crypto').createDecipheriv('aes-256-ctr', String(nw.App.argv).replace('--',''), b.slice(0,16));
        return Buffer.concat([d.update(b.slice(16)), d.final()]).toString(); })()`);
    new Function(src); // syntax check
    assert.ok(src.includes('Gamefall.Encryption'));
});

test("require('./js/libs/js-yaml-master') + Languages (case-insensitive) + .HERO", () => {
    const n = run(`(function(){
        const fs = require('fs'), path = require('path'), yaml = require('./js/libs/js-yaml-master');
        var base = path.dirname(process.mainModule.filename);
        var filePath = base + "/Languages/en/";
        var list = fs.readdirSync(filePath), count = 0;
        for (var f of list) {
            if (path.extname(f) !== '.HERO') continue;
            var b = fs.readFileSync(filePath + '/' + f);
            var d = require('crypto').createDecipheriv('aes-256-ctr', String(nw.App.argv).replace('--',''), b.slice(0,16));
            var doc = yaml.safeLoad(Buffer.concat([d.update(b.slice(16)), d.final()]).toString());
            if (doc && typeof doc === 'object') count++;
        }
        return count;
    })()`);
    assert.ok(n > 10, 'parsed ' + n + ' language files');
    console.log('     parsed', n, 'language files');
});

test('Atlas.PLUTO yaml (passes a Buffer straight to safeLoad)', () => {
    const keys = run(`(function(){ var b = require('fs').readFileSync('/game/www/data/Atlas.PLUTO');
        var d = require('crypto').createDecipheriv('aes-256-ctr', String(nw.App.argv).replace('--',''), b.slice(0,16));
        return Object.keys(require('./js/libs/js-yaml-master').safeLoad(Buffer.concat([d.update(b.slice(16)), d.final()]))).length; })()`);
    assert.ok(keys > 0);
});

test('async fs.readFile calls back with a Buffer', (done) => {
    run(`require('fs').readFile('/game/www/data/System.KEL', function(err, b){ window.__asyncResult = err ? 'err' : b.length; })`);
});

test('save round-trip (write, exists, read, unlink) + readdir on missing dir throws ENOENT', () => {
    run(`(function(){
        var fs = require('fs'); var dir = '/game/.appdata/dstest';
        if (!fs.existsSync(dir)) fs.mkdirSync(dir, { recursive: true });
        fs.writeFileSync(dir + '/file1.rpgsave', 'N4IgzgnmAuCmC2IBcoD6YCGA3WBRAdhgEYA2sAJstAE4CusANCK');
        if (fs.readFileSync(dir + '/file1.rpgsave', { encoding: 'utf8' }) !== 'N4IgzgnmAuCmC2IBcoD6YCGA3WBRAdhgEYA2sAJstAE4CusANCK') throw new Error('read back');
        fs.unlinkSync(dir + '/file1.rpgsave'); fs.rmdirSync(dir);
        try { fs.readdirSync('/game/nope'); throw new Error('no throw'); } catch (e) { if (e.code !== 'ENOENT') throw e; }
    })()`);
});

test('greenworks / nw.gui / os stubs', () => {
    assert.strictEqual(run(`require("./js/libs/greenworks").initAPI()`), true);
    assert.strictEqual(run(`require("os").platform()`), 'win32');
    run(`var w = require('nw.gui').Window.get(); w.on('minimize', function(){}); w.someUnknownCall(); require('nw.gui').Screen.Init();`);
    assert.strictEqual(run(`typeof process.env.LOCALAPPDATA`), 'string');
});

test('virtual gamepad', () => {
    run(`__dsPad.set((1<<0)|(1<<13), [0,-1,0,0], 0, 1)`);
    const s = run(`(function(){ var g = navigator.getGamepads()[0]; return [g.connected, g.buttons[0].pressed, g.buttons[13].pressed, g.buttons[1].pressed, g.buttons[7].pressed, g.axes[1]].join(','); })()`);
    assert.strictEqual(s, 'true,true,true,false,true,-1');
});

test('sub-frame tap is held until the game polls once', () => {
    run(`__dsPad.set(0, [0,0,0,0], 0, 0); navigator.getGamepads();`);
    run(`__dsPad.set(1<<1, [0,0,0,0], 0, 0); __dsPad.set(0, [0,0,0,0], 0, 0);`); // tap B within one frame
    assert.strictEqual(run(`navigator.getGamepads()[0].buttons[1].pressed`), true);
    W.__tapCheck = () => run(`navigator.getGamepads()[0].buttons[1].pressed`);
});

setTimeout(() => {
    test('tapped button releases on the next poll', () => assert.strictEqual(W.__tapCheck(), false));
    test('async readFile result', () => assert.ok(W.__asyncResult > 1000, String(W.__asyncResult)));
    console.log(`\n${passed} passed${process.exitCode ? ', some FAILED' : ''}`);
}, 50);
