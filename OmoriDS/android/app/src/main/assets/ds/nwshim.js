/*
 * OMORI DS: a small stand-in for NW.js so OMORI runs in an Android WebView.
 *
 * Provides what the game actually uses: require(), process, Buffer, fs (backed by
 * window.__dsNative), path, os, crypto (aes-*-ctr), events, util, child_process,
 * nw.gui, a Greenworks (Steam) stub, and a virtual standard gamepad fed by Android.
 *
 * Virtual filesystem: "/game" is the OMORI folder (where OMORI.exe lives), so
 * process.mainModule.filename is "/game/www/index.html", as on PC.
 */
(function (global) {
    'use strict';

    var N = global.__dsNative;
    var CFG = global.__dsConfig || {};
    var ROOT = '/game';
    var WWW = ROOT + '/www';
    var APPDATA = ROOT + '/.appdata';

    function log() {
        var msg = Array.prototype.map.call(arguments, String).join(' ');
        try { N.log(msg); } catch (e) { console.log(msg); }
    }

    var warned = {};
    function warnOnce(what) {
        if (warned[what]) return;
        warned[what] = true;
        log('[shim] unimplemented: ' + what);
    }
    function noop() {}

    /** Wraps obj so unknown properties become no-op functions (logged once) instead of crashes. */
    function lenient(obj, name) {
        if (typeof Proxy === 'undefined') return obj;
        return new Proxy(obj, {
            get: function (t, k) {
                if (k in t) return t[k];
                if (typeof k === 'symbol' || k === 'then' || k === 'toJSON' || k === 'constructor') return undefined;
                warnOnce(name + '.' + String(k));
                return noop;
            }
        });
    }

    // ------------------------------------------------------------------ path (posix)

    function slashes(p) { return String(p).replace(/\\/g, '/'); }

    var path = {
        sep: '/',
        delimiter: ':',
        normalize: function (p) {
            p = slashes(p);
            if (p === '') return '.';
            var abs = p.charAt(0) === '/';
            var trailing = p.charAt(p.length - 1) === '/';
            var out = [];
            p.split('/').forEach(function (seg) {
                if (!seg || seg === '.') return;
                if (seg === '..') {
                    if (out.length && out[out.length - 1] !== '..') out.pop();
                    else if (!abs) out.push('..');
                } else out.push(seg);
            });
            var r = (abs ? '/' : '') + out.join('/');
            if (!r) r = abs ? '/' : '.';
            if (trailing && r !== '/') r += '/';
            return r;
        },
        isAbsolute: function (p) { return slashes(p).charAt(0) === '/'; },
        join: function () {
            var parts = Array.prototype.filter.call(arguments, function (s) { return s !== ''; }).map(String);
            return parts.length ? path.normalize(parts.join('/')) : '.';
        },
        resolve: function () {
            var r = '';
            for (var i = arguments.length - 1; i >= -1 && r.charAt(0) !== '/'; i--) {
                var s = i >= 0 ? slashes(arguments[i]) : process.cwd();
                if (!s) continue;
                r = r ? s + '/' + r : s;
            }
            r = path.normalize(r);
            if (r.length > 1 && r.charAt(r.length - 1) === '/') r = r.slice(0, -1);
            return r;
        },
        dirname: function (p) {
            p = slashes(p);
            if (p.length > 1 && p.charAt(p.length - 1) === '/') p = p.slice(0, -1);
            var i = p.lastIndexOf('/');
            if (i < 0) return '.';
            if (i === 0) return '/';
            return p.slice(0, i);
        },
        basename: function (p, ext) {
            p = slashes(p);
            if (p.length > 1 && p.charAt(p.length - 1) === '/') p = p.slice(0, -1);
            var b = p.slice(p.lastIndexOf('/') + 1);
            if (ext && b !== ext && b.slice(-ext.length) === ext) b = b.slice(0, -ext.length);
            return b;
        },
        extname: function (p) {
            var b = path.basename(p);
            var i = b.lastIndexOf('.');
            return i <= 0 ? '' : b.slice(i);
        },
        relative: function (from, to) {
            var a = path.resolve(from).split('/').filter(Boolean);
            var b = path.resolve(to).split('/').filter(Boolean);
            var i = 0;
            while (i < a.length && i < b.length && a[i] === b[i]) i++;
            return a.slice(i).map(function () { return '..'; }).concat(b.slice(i)).join('/');
        },
        parse: function (p) {
            var base = path.basename(p), ext = path.extname(p), dir = path.dirname(p);
            return { root: path.isAbsolute(p) ? '/' : '', dir: dir, base: base, ext: ext, name: ext ? base.slice(0, -ext.length) : base };
        },
        format: function (o) {
            var base = o.base || ((o.name || '') + (o.ext || ''));
            var dir = o.dir || o.root || '';
            return dir ? (dir === o.root ? dir + base : dir + '/' + base) : base;
        },
        toNamespacedPath: function (p) { return p; }
    };
    path.posix = path;
    path.win32 = path;

    // ------------------------------------------------------------------ Buffer

    var utf8Enc = new TextEncoder();
    var utf8Dec = new TextDecoder('utf-8', { ignoreBOM: true });

    function normEnc(enc) {
        enc = String(enc || 'utf8').toLowerCase();
        if (enc === 'utf-8') return 'utf8';
        if (enc === 'binary') return 'latin1';
        if (enc === 'ucs-2' || enc === 'ucs2' || enc === 'utf-16le') return 'utf16le';
        return enc;
    }

    function bytesToBinary(u8) {
        var s = '';
        for (var i = 0; i < u8.length; i += 0x8000) {
            s += String.fromCharCode.apply(null, u8.subarray(i, i + 0x8000));
        }
        return s;
    }

    class Buffer extends Uint8Array {
        static from(v, encOrOffset, length) {
            if (typeof v === 'string') return Buffer._fromString(v, encOrOffset);
            if (v instanceof ArrayBuffer) {
                var off = encOrOffset || 0;
                return new Buffer(v, off, length === undefined ? v.byteLength - off : length);
            }
            if (ArrayBuffer.isView(v)) {
                var copy = new Buffer(v.byteLength);
                copy.set(new Uint8Array(v.buffer, v.byteOffset, v.byteLength));
                return copy;
            }
            if (Array.isArray(v)) {
                var b = new Buffer(v.length);
                for (var i = 0; i < v.length; i++) b[i] = v[i] & 255;
                return b;
            }
            if (v && v.type === 'Buffer' && Array.isArray(v.data)) return Buffer.from(v.data);
            throw new TypeError('Buffer.from: unsupported argument');
        }

        static _fromString(s, enc) {
            enc = normEnc(enc);
            var b, i;
            switch (enc) {
                case 'utf8': {
                    var u = utf8Enc.encode(s);
                    return new Buffer(u.buffer, u.byteOffset, u.byteLength);
                }
                case 'base64': {
                    var bin = atob(String(s).replace(/[^A-Za-z0-9+/=_-]/g, '').replace(/-/g, '+').replace(/_/g, '/'));
                    b = new Buffer(bin.length);
                    for (i = 0; i < bin.length; i++) b[i] = bin.charCodeAt(i);
                    return b;
                }
                case 'hex': {
                    b = new Buffer(s.length >> 1);
                    for (i = 0; i < b.length; i++) b[i] = parseInt(s.substr(i * 2, 2), 16);
                    return b;
                }
                case 'latin1': case 'ascii': {
                    b = new Buffer(s.length);
                    for (i = 0; i < s.length; i++) b[i] = s.charCodeAt(i) & 255;
                    return b;
                }
                case 'utf16le': {
                    b = new Buffer(s.length * 2);
                    for (i = 0; i < s.length; i++) { var c = s.charCodeAt(i); b[i * 2] = c & 255; b[i * 2 + 1] = c >> 8; }
                    return b;
                }
            }
            throw new TypeError('Unknown encoding: ' + enc);
        }

        static alloc(n, fill) { var b = new Buffer(n); if (fill !== undefined) b.fill(typeof fill === 'string' ? fill.charCodeAt(0) : fill); return b; }
        static allocUnsafe(n) { return new Buffer(n); }
        static allocUnsafeSlow(n) { return new Buffer(n); }
        static isBuffer(x) { return x instanceof Buffer; }
        static isEncoding(e) { return ['utf8', 'base64', 'hex', 'latin1', 'ascii', 'utf16le'].indexOf(normEnc(e)) >= 0; }
        static byteLength(s, enc) {
            if (typeof s !== 'string') return s.byteLength;
            return Buffer._fromString(s, enc).length;
        }
        static concat(list, total) {
            if (total === undefined) total = list.reduce(function (n, b) { return n + b.length; }, 0);
            var out = new Buffer(total), pos = 0;
            for (var i = 0; i < list.length && pos < total; i++) {
                var b = list[i];
                var take = Math.min(b.length, total - pos);
                out.set(take === b.length ? b : b.subarray(0, take), pos);
                pos += take;
            }
            return out;
        }
        static compare(a, b) { return a.compare(b); }

        // Node's slice shares memory (it is subarray), unlike Uint8Array.prototype.slice.
        slice(start, end) { return this.subarray(start, end); }

        toString(enc, start, end) {
            var u = (start || end !== undefined) ? this.subarray(start || 0, end === undefined ? this.length : end) : this;
            switch (normEnc(enc)) {
                case 'utf8': return utf8Dec.decode(u);
                case 'base64': return btoa(bytesToBinary(u));
                case 'hex': {
                    var h = '';
                    for (var i = 0; i < u.length; i++) h += (u[i] < 16 ? '0' : '') + u[i].toString(16);
                    return h;
                }
                case 'latin1': return bytesToBinary(u);
                case 'ascii': return bytesToBinary(u.map(function (x) { return x & 127; }));
                case 'utf16le': {
                    var s = '';
                    for (var j = 0; j + 1 < u.length; j += 2) s += String.fromCharCode(u[j] | (u[j + 1] << 8));
                    return s;
                }
            }
            throw new TypeError('Unknown encoding: ' + enc);
        }

        toJSON() { return { type: 'Buffer', data: Array.prototype.slice.call(this) }; }
        equals(o) { if (this.length !== o.length) return false; for (var i = 0; i < this.length; i++) if (this[i] !== o[i]) return false; return true; }
        compare(o) {
            for (var i = 0; i < Math.min(this.length, o.length); i++) if (this[i] !== o[i]) return this[i] < o[i] ? -1 : 1;
            return this.length === o.length ? 0 : (this.length < o.length ? -1 : 1);
        }
        copy(target, tStart, sStart, sEnd) {
            tStart = tStart || 0; sStart = sStart || 0; sEnd = sEnd === undefined ? this.length : sEnd;
            var part = this.subarray(sStart, Math.min(sEnd, sStart + target.length - tStart));
            target.set(part, tStart);
            return part.length;
        }
        write(s, offset, len, enc) {
            if (typeof offset === 'string') { enc = offset; offset = 0; len = undefined; }
            var src = Buffer._fromString(s, enc);
            offset = offset || 0;
            var n = Math.min(src.length, len === undefined ? this.length - offset : len);
            this.set(src.subarray(0, n), offset);
            return n;
        }
        readUInt8(o) { return this[o]; }
        readInt8(o) { var v = this[o]; return v > 127 ? v - 256 : v; }
        readUInt16LE(o) { return this[o] | (this[o + 1] << 8); }
        readUInt16BE(o) { return (this[o] << 8) | this[o + 1]; }
        readUInt32LE(o) { return (this[o] | (this[o + 1] << 8) | (this[o + 2] << 16)) + this[o + 3] * 0x1000000; }
        readUInt32BE(o) { return this[o] * 0x1000000 + ((this[o + 1] << 16) | (this[o + 2] << 8) | this[o + 3]); }
        readInt16LE(o) { var v = this.readUInt16LE(o); return v > 32767 ? v - 65536 : v; }
        readInt32LE(o) { return this[o] | (this[o + 1] << 8) | (this[o + 2] << 16) | (this[o + 3] << 24); }
        writeUInt8(v, o) { this[o] = v; return o + 1; }
    }

    function b64ToBuffer(b64) { return Buffer._fromString(b64, 'base64'); }

    // ------------------------------------------------------------------ crypto: AES-CTR
    // Block cipher adapted from SJCL (BSD/GPL dual licence, Stanford JS Crypto Library).

    var AES_T = (function () {
        var enc = [new Int32Array(256), new Int32Array(256), new Int32Array(256), new Int32Array(256), new Uint8Array(256)];
        var sbox = enc[4], d = [], th = [], i, x, xInv, x2, x4, s, tEnc;
        for (i = 0; i < 256; i++) th[(d[i] = i << 1 ^ (i >> 7) * 283) ^ i] = i;
        for (x = xInv = 0; !sbox[x]; x ^= x2 || 1, xInv = th[xInv] || 1) {
            s = xInv ^ xInv << 1 ^ xInv << 2 ^ xInv << 3 ^ xInv << 4;
            s = s >> 8 ^ s & 255 ^ 99;
            sbox[x] = s;
            x4 = d[x2 = d[x]];
            tEnc = d[s] * 0x101 ^ s * 0x1010100;
            for (i = 0; i < 4; i++) enc[i][x] = tEnc = tEnc << 24 ^ tEnc >>> 8;
        }
        return enc;
    })();

    function AesKey(keyBytes) {
        var n = keyBytes.length / 4, sbox = AES_T[4], rcon = 1, i, tmp;
        var k = new Int32Array(4 * n + 28);
        for (i = 0; i < n; i++) {
            k[i] = keyBytes[i * 4] << 24 | keyBytes[i * 4 + 1] << 16 | keyBytes[i * 4 + 2] << 8 | keyBytes[i * 4 + 3];
        }
        for (i = n; i < 4 * n + 28; i++) {
            tmp = k[i - 1];
            if (i % n === 0 || (n === 8 && i % n === 4)) {
                tmp = sbox[tmp >>> 24] << 24 ^ sbox[tmp >> 16 & 255] << 16 ^ sbox[tmp >> 8 & 255] << 8 ^ sbox[tmp & 255];
                if (i % n === 0) {
                    tmp = tmp << 8 ^ tmp >>> 24 ^ rcon << 24;
                    rcon = rcon << 1 ^ (rcon >> 7) * 283;
                }
            }
            k[i] = k[i - n] ^ tmp;
        }
        this.k = k;
    }

    /** Encrypts one 16-byte block (input bytes -> out bytes). */
    AesKey.prototype.encryptBlock = function (inp, out) {
        var key = this.k, t0 = AES_T[0], t1 = AES_T[1], t2 = AES_T[2], t3 = AES_T[3], sbox = AES_T[4];
        var a = (inp[0] << 24 | inp[1] << 16 | inp[2] << 8 | inp[3]) ^ key[0];
        var b = (inp[4] << 24 | inp[5] << 16 | inp[6] << 8 | inp[7]) ^ key[1];
        var c = (inp[8] << 24 | inp[9] << 16 | inp[10] << 8 | inp[11]) ^ key[2];
        var d = (inp[12] << 24 | inp[13] << 16 | inp[14] << 8 | inp[15]) ^ key[3];
        var a2, b2, c2, i, ki = 4, rounds = key.length / 4 - 2;
        for (i = 0; i < rounds; i++) {
            a2 = t0[a >>> 24] ^ t1[b >> 16 & 255] ^ t2[c >> 8 & 255] ^ t3[d & 255] ^ key[ki];
            b2 = t0[b >>> 24] ^ t1[c >> 16 & 255] ^ t2[d >> 8 & 255] ^ t3[a & 255] ^ key[ki + 1];
            c2 = t0[c >>> 24] ^ t1[d >> 16 & 255] ^ t2[a >> 8 & 255] ^ t3[b & 255] ^ key[ki + 2];
            d = t0[d >>> 24] ^ t1[a >> 16 & 255] ^ t2[b >> 8 & 255] ^ t3[c & 255] ^ key[ki + 3];
            ki += 4; a = a2; b = b2; c = c2;
        }
        for (i = 0; i < 4; i++) {
            var w = sbox[a >>> 24] << 24 ^ sbox[b >> 16 & 255] << 16 ^ sbox[c >> 8 & 255] << 8 ^ sbox[d & 255] ^ key[ki++];
            out[i * 4] = w >>> 24; out[i * 4 + 1] = w >>> 16 & 255; out[i * 4 + 2] = w >>> 8 & 255; out[i * 4 + 3] = w & 255;
            a2 = a; a = b; b = c; c = d; d = a2;
        }
    };

    function toBytes(v, enc) {
        if (typeof v === 'string') return Buffer.from(v, enc || 'utf8');
        return v instanceof Uint8Array ? v : Buffer.from(v);
    }

    function CtrCipher(alg, key, iv) {
        var m = /^aes-(128|192|256)-ctr$/.exec(String(alg).toLowerCase());
        if (!m) throw new Error('OMORI DS: unsupported cipher ' + alg);
        var k = toBytes(key);
        if (k.length * 8 !== +m[1]) throw new RangeError('Invalid key length');
        this._aes = new AesKey(k);
        this._ctr = new Uint8Array(16);
        this._ctr.set(toBytes(iv).subarray(0, 16));
        this._ks = new Uint8Array(16);
        this._pos = 16;
    }
    CtrCipher.prototype.update = function (data, inEnc, outEnc) {
        var input = toBytes(data, inEnc);
        var out = Buffer.alloc(input.length);
        var ks = this._ks, ctr = this._ctr, pos = this._pos, aes = this._aes;
        for (var i = 0; i < input.length; i++) {
            if (pos === 16) {
                aes.encryptBlock(ctr, ks);
                for (var j = 15; j >= 0; j--) { ctr[j] = (ctr[j] + 1) & 255; if (ctr[j] !== 0) break; }
                pos = 0;
            }
            out[i] = input[i] ^ ks[pos++];
        }
        this._pos = pos;
        return outEnc ? out.toString(outEnc) : out;
    };
    CtrCipher.prototype.final = function (outEnc) { return outEnc ? '' : Buffer.alloc(0); };
    CtrCipher.prototype.setAutoPadding = function () { return this; };

    var crypto = lenient({
        createDecipheriv: function (alg, key, iv) { return new CtrCipher(alg, key, iv); },
        createCipheriv: function (alg, key, iv) { return new CtrCipher(alg, key, iv); },
        randomBytes: function (n) { var b = Buffer.alloc(n); global.crypto.getRandomValues(b); return b; },
        getRandomValues: function (a) { return global.crypto.getRandomValues(a); }
    }, 'crypto');

    // ------------------------------------------------------------------ fs

    function vpath(p) {
        if (p instanceof Uint8Array) p = Buffer.from(p).toString();
        if (p && typeof p === 'object' && p.pathname) p = decodeURIComponent(p.pathname);
        return path.resolve(slashes(p));
    }
    function fsError(code, syscall, p) {
        var msgs = { ENOENT: 'no such file or directory', EEXIST: 'file already exists', EIO: 'i/o error', ENOTDIR: 'not a directory' };
        var e = new Error(code + ': ' + (msgs[code] || 'error') + ', ' + syscall + " '" + p + "'");
        e.code = code; e.errno = code === 'ENOENT' ? -2 : -5; e.syscall = syscall; e.path = p;
        return e;
    }
    function encodingOf(o) { return typeof o === 'string' ? o : (o && o.encoding) || null; }
    function isUtf8(enc) { return normEnc(enc) === 'utf8'; }

    function Stats(s) {
        this.size = s.size;
        this.mtimeMs = this.atimeMs = this.ctimeMs = this.birthtimeMs = s.mtime;
        this.mtime = this.atime = this.ctime = this.birthtime = new Date(s.mtime);
        this.mode = s.dir ? 0x41ed : 0x81a4;
        this._f = s.file; this._d = s.dir;
    }
    Stats.prototype.isFile = function () { return this._f; };
    Stats.prototype.isDirectory = function () { return this._d; };
    Stats.prototype.isSymbolicLink = function () { return false; };

    var fs = {
        constants: { F_OK: 0, R_OK: 4, W_OK: 2, X_OK: 1 },
        existsSync: function (p) { try { return N.exists(vpath(p)); } catch (e) { return false; } },
        accessSync: function (p) { if (!N.exists(vpath(p))) throw fsError('ENOENT', 'access', vpath(p)); },
        readFileSync: function (p, o) {
            var v = vpath(p), enc = encodingOf(o);
            if (enc && isUtf8(enc)) {
                var t = N.readText(v);
                if (t === null || t === undefined) throw fsError('ENOENT', 'open', v);
                return t;
            }
            var b64 = N.readB64(v);
            if (b64 === null || b64 === undefined) throw fsError('ENOENT', 'open', v);
            var buf = b64ToBuffer(b64);
            return enc ? buf.toString(enc) : buf;
        },
        writeFileSync: function (p, data, o) {
            var v = vpath(p), ok;
            if (typeof data === 'string') {
                var enc = encodingOf(o) || 'utf8';
                ok = isUtf8(enc) ? N.writeText(v, data) : N.writeB64(v, Buffer.from(data, enc).toString('base64'));
            } else {
                ok = N.writeB64(v, Buffer.from(data).toString('base64'));
            }
            if (!ok) throw fsError('ENOENT', 'open', v);
        },
        appendFileSync: function (p, data, o) {
            var v = vpath(p);
            var text = typeof data === 'string' ? data : Buffer.from(data).toString('utf8');
            if (!N.appendText(v, text)) throw fsError('ENOENT', 'open', v);
        },
        mkdirSync: function (p, o) {
            var v = vpath(p), rec = !!(o && typeof o === 'object' && o.recursive);
            if (N.mkdir(v, rec)) return;
            if (N.exists(v)) { if (!rec) throw fsError('EEXIST', 'mkdir', v); return; }
            throw fsError('ENOENT', 'mkdir', v);
        },
        readdirSync: function (p, o) {
            var v = vpath(p), r = N.readdir(v);
            if (r === null || r === undefined) throw fsError('ENOENT', 'scandir', v);
            var names = JSON.parse(r);
            if (o && o.withFileTypes) {
                return names.map(function (n) {
                    var st = fs.statSync(v + '/' + n);
                    return { name: n, isFile: function () { return st.isFile(); }, isDirectory: function () { return st.isDirectory(); }, isSymbolicLink: function () { return false; } };
                });
            }
            return names;
        },
        statSync: function (p, o) {
            var v = vpath(p), r = N.stat(v);
            if (r === null || r === undefined) {
                if (o && o.throwIfNoEntry === false) return undefined;
                throw fsError('ENOENT', 'stat', v);
            }
            return new Stats(JSON.parse(r));
        },
        unlinkSync: function (p) { var v = vpath(p); if (!N.unlink(v)) throw fsError('ENOENT', 'unlink', v); },
        rmdirSync: function (p) { var v = vpath(p); if (!N.rmdir(v)) throw fsError('ENOENT', 'rmdir', v); },
        renameSync: function (a, b) { if (!N.rename(vpath(a), vpath(b))) throw fsError('ENOENT', 'rename', vpath(a)); },
        copyFileSync: function (a, b) { fs.writeFileSync(b, fs.readFileSync(a)); }
    };
    fs.lstatSync = fs.statSync;

    // Async versions: run the sync call on the next tick, Node-style callback.
    ['readFile', 'writeFile', 'appendFile', 'mkdir', 'readdir', 'stat', 'lstat', 'unlink', 'rmdir', 'rename', 'copyFile', 'access'].forEach(function (name) {
        var sync = fs[name + 'Sync'];
        fs[name] = function () {
            var args = Array.prototype.slice.call(arguments);
            var cb = typeof args[args.length - 1] === 'function' ? args.pop() : null;
            setTimeout(function () {
                var res, err = null;
                try { res = sync.apply(fs, args); } catch (e) { err = e; }
                if (cb) cb(err, res);
            }, 0);
        };
    });
    fs.exists = function (p, cb) { var r = fs.existsSync(p); setTimeout(function () { if (cb) cb(r); }, 0); };
    fs.promises = {};
    Object.keys(fs).forEach(function (name) {
        if (typeof fs[name + 'Sync'] !== 'function') return;
        var sync = fs[name + 'Sync'];
        fs.promises[name] = function () {
            var args = arguments;
            return new Promise(function (ok, fail) { setTimeout(function () { try { ok(sync.apply(fs, args)); } catch (e) { fail(e); } }, 0); });
        };
    });
    fs = lenient(fs, 'fs');

    // ------------------------------------------------------------------ events / util / os / child_process

    function EventEmitter() { this._ev = {}; }
    EventEmitter.prototype.on = EventEmitter.prototype.addListener = function (n, f) { (this._ev[n] = this._ev[n] || []).push(f); return this; };
    EventEmitter.prototype.prependListener = function (n, f) { (this._ev[n] = this._ev[n] || []).unshift(f); return this; };
    EventEmitter.prototype.once = function (n, f) { var self = this; function w() { self.off(n, w); f.apply(this, arguments); } w.listener = f; return this.on(n, w); };
    EventEmitter.prototype.off = EventEmitter.prototype.removeListener = function (n, f) {
        var l = this._ev[n]; if (!l) return this;
        this._ev[n] = l.filter(function (x) { return x !== f && x.listener !== f; });
        return this;
    };
    EventEmitter.prototype.removeAllListeners = function (n) { if (n === undefined) this._ev = {}; else delete this._ev[n]; return this; };
    EventEmitter.prototype.emit = function (n) {
        var l = this._ev[n]; if (!l || !l.length) return false;
        var args = Array.prototype.slice.call(arguments, 1);
        l.slice().forEach(function (f) { f.apply(this, args); }, this);
        return true;
    };
    EventEmitter.prototype.listeners = function (n) { return (this._ev[n] || []).slice(); };
    EventEmitter.prototype.listenerCount = function (n) { return (this._ev[n] || []).length; };
    EventEmitter.prototype.setMaxListeners = function () { return this; };
    EventEmitter.EventEmitter = EventEmitter;
    EventEmitter.defaultMaxListeners = 10;

    var util = lenient({
        inherits: function (ctor, sup) { ctor.super_ = sup; Object.setPrototypeOf(ctor.prototype, sup.prototype); },
        format: function (f) {
            var args = Array.prototype.slice.call(arguments, 1), i = 0;
            return String(f).replace(/%[sdj%]/g, function (m) { if (m === '%%') return '%'; var a = args[i++]; return m === '%j' ? JSON.stringify(a) : String(a); })
                + (i < args.length ? ' ' + args.slice(i).join(' ') : '');
        },
        inspect: function (o) { try { return JSON.stringify(o); } catch (e) { return String(o); } },
        deprecate: function (f) { return f; },
        promisify: function (f) { return function () { var a = Array.prototype.slice.call(arguments), self = this; return new Promise(function (ok, no) { f.apply(self, a.concat(function (e, r) { if (e) no(e); else ok(r); })); }); }; },
        isArray: Array.isArray,
        TextEncoder: TextEncoder,
        TextDecoder: TextDecoder
    }, 'util');

    var os = lenient({
        EOL: '\r\n',
        platform: function () { return 'win32'; },
        type: function () { return 'Windows_NT'; },
        arch: function () { return 'x64'; },
        release: function () { return '10.0.19045'; },
        hostname: function () { return 'ayn-thor'; },
        homedir: function () { return APPDATA; },
        tmpdir: function () { return APPDATA + '/Temp'; },
        endianness: function () { return 'LE'; },
        cpus: function () { return []; },
        totalmem: function () { return 8 * 1024 * 1024 * 1024; },
        freemem: function () { return 4 * 1024 * 1024 * 1024; },
        uptime: function () { return performance.now() / 1000; },
        userInfo: function () { return { username: 'player', homedir: APPDATA, shell: null, uid: -1, gid: -1 }; },
        networkInterfaces: function () { return {}; }
    }, 'os');

    function unsupportedProc() {
        var p = new EventEmitter();
        p.stdout = new EventEmitter(); p.stderr = new EventEmitter(); p.kill = noop;
        setTimeout(function () { p.emit('error', new Error('child_process is not available')); p.emit('exit', 1); }, 0);
        return p;
    }
    var child_process = lenient({
        exec: function (cmd, o, cb) { cb = typeof o === 'function' ? o : cb; log('[shim] exec ignored: ' + cmd); setTimeout(function () { if (cb) cb(new Error('child_process is not available'), '', ''); }, 0); return unsupportedProc(); },
        execFile: function () { var cb = arguments[arguments.length - 1]; setTimeout(function () { if (typeof cb === 'function') cb(new Error('child_process is not available'), '', ''); }, 0); return unsupportedProc(); },
        spawn: unsupportedProc,
        execSync: function () { throw new Error('child_process is not available'); }
    }, 'child_process');

    // ------------------------------------------------------------------ process

    var startTime = performance.now();
    var processObj = new EventEmitter();
    Object.assign(processObj, {
        platform: 'win32',
        arch: 'x64',
        pid: 1,
        title: 'OMORI',
        version: 'v14.0.0',
        versions: { node: '14.0.0', nw: '0.48.4', chromium: (navigator.userAgent.match(/Chrome\/([\d.]+)/) || [])[1] || '' },
        release: { name: 'node' },
        argv: [ROOT + '/OMORI.exe'].concat(CFG.argv || []),
        execPath: ROOT + '/OMORI.exe',
        env: {
            LOCALAPPDATA: APPDATA + '/Local',
            APPDATA: APPDATA + '/Roaming',
            USERPROFILE: APPDATA,
            HOME: APPDATA,
            TEMP: APPDATA + '/Temp',
            TMP: APPDATA + '/Temp',
            OS: 'Windows_NT'
        },
        mainModule: { filename: WWW + '/index.html', exports: {} },
        cwd: function () { return ROOT; },
        chdir: noop,
        exit: function () { quit(); },
        abort: function () { quit(); },
        nextTick: function (f) { var a = Array.prototype.slice.call(arguments, 1); Promise.resolve().then(function () { f.apply(null, a); }); },
        hrtime: function (prev) {
            var t = performance.now(), s = Math.floor(t / 1000), ns = Math.floor((t % 1000) * 1e6);
            if (prev) { s -= prev[0]; ns -= prev[1]; if (ns < 0) { s--; ns += 1e9; } }
            return [s, ns];
        },
        uptime: function () { return (performance.now() - startTime) / 1000; },
        memoryUsage: function () {
            var m = performance.memory || {};
            return { rss: m.totalJSHeapSize || 0, heapTotal: m.totalJSHeapSize || 0, heapUsed: m.usedJSHeapSize || 0, external: 0 };
        },
        stdout: { write: function (s) { log(s); return true; } },
        stderr: { write: function (s) { log(s); return true; } },
        umask: function () { return 0; },
        emitWarning: function (w) { log('[warning] ' + w); }
    });
    processObj.hrtime.bigint = function () { return BigInt(Math.floor(performance.now() * 1e6)); };

    // ------------------------------------------------------------------ nw.gui

    function quit() { try { N.quit(); } catch (e) { } }

    var nwWindow = new EventEmitter();
    Object.assign(nwWindow, {
        window: global,
        title: 'OMORI',
        x: 0, y: 0, width: 640, height: 480,
        zoomLevel: 0,
        isFullscreen: true,
        isKioskMode: false,
        isTransparent: false,
        menu: null,
        showDevTools: noop, closeDevTools: noop, isDevToolsOpen: function () { return false; },
        enterFullscreen: noop, leaveFullscreen: noop, toggleFullscreen: noop,
        enterKioskMode: noop, leaveKioskMode: noop, toggleKioskMode: noop,
        focus: noop, blur: noop, show: noop, hide: noop, maximize: noop, minimize: noop, restore: noop,
        resizeTo: noop, resizeBy: noop, moveTo: noop, moveBy: noop, setPosition: noop,
        setMinimumSize: noop, setMaximumSize: noop, setResizable: noop, setAlwaysOnTop: noop,
        setShowInTaskbar: noop, requestAttention: noop, setProgressBar: noop, setBadgeLabel: noop,
        close: function () { quit(); },
        reload: function () { location.reload(); },
        reloadIgnoringCache: function () { location.reload(); },
        capturePage: function (cb) { if (cb) cb(''); }
    });
    nwWindow = lenient(nwWindow, 'nw.Window');

    function MenuStub() { this.items = []; }
    MenuStub.prototype.append = function (i) { this.items.push(i); };
    MenuStub.prototype.insert = function (i, at) { this.items.splice(at, 0, i); };
    MenuStub.prototype.remove = function (i) { this.items = this.items.filter(function (x) { return x !== i; }); };
    MenuStub.prototype.removeAt = function (at) { this.items.splice(at, 1); };
    MenuStub.prototype.popup = noop;
    MenuStub.prototype.createMacBuiltin = noop;
    function MenuItemStub(o) { Object.assign(this, o || {}); }

    var screenObj = new EventEmitter();
    Object.assign(screenObj, {
        Init: noop,
        screens: [{ id: 0, scaleFactor: 1, isBuiltIn: true, bounds: { x: 0, y: 0, width: 1920, height: 1080 }, work_area: { x: 0, y: 0, width: 1920, height: 1080 } }],
        chooseDesktopMedia: noop
    });

    var clipboard = { _d: '', get: function () { return this._d; }, set: function (d) { this._d = d; }, clear: function () { this._d = ''; } };

    var nw = lenient({
        App: lenient({
            argv: (CFG.argv || []).slice(),
            fullArgv: (CFG.argv || []).slice(),
            filteredArgv: [],
            dataPath: APPDATA + '/Local/OMORI/User Data/Default',
            manifest: { name: 'OMORI', main: 'www/index.html', window: { width: 640, height: 480 } },
            quit: quit,
            closeAllWindows: quit,
            crashBrowser: noop, crashRenderer: noop,
            clearCache: noop,
            on: noop,
            registerGlobalHotKey: noop, unregisterGlobalHotKey: noop,
            setProxyConfig: noop
        }, 'nw.App'),
        Window: lenient({ get: function () { return nwWindow; }, open: function () { return nwWindow; }, getAll: function (cb) { if (cb) cb([nwWindow]); } }, 'nw.Window(static)'),
        Screen: lenient(screenObj, 'nw.Screen'),
        Shell: lenient({ openExternal: function (u) { try { N.openUrl(String(u)); } catch (e) { } }, openItem: noop, showItemInFolder: noop }, 'nw.Shell'),
        Clipboard: { get: function () { return clipboard; } },
        Menu: MenuStub,
        MenuItem: MenuItemStub,
        Tray: function () { },
        Shortcut: function () { }
    }, 'nw');

    // ------------------------------------------------------------------ Greenworks (Steam), offline
    // OMORI refuses to start without Steam ("Steam has not been detected."), so this acts as an
    // offline Steam: achievements are recorded locally in achievements.json for the app's Steam
    // layer to sync when the player is logged in. Steam Cloud calls go to a local folder.

    // Steam-style "Achievement unlocked" pop-up, bottom right, one at a time.
    var toastQueue = [], toastBusy = false;
    function achievementToast(a) {
        toastQueue.push(a);
        if (!toastBusy) nextToast();
    }
    function nextToast() {
        var a = toastQueue.shift();
        if (!a) { toastBusy = false; return; }
        toastBusy = true;
        var box = document.createElement('div');
        box.style.cssText = 'position:fixed;right:18px;bottom:18px;z-index:70;display:flex;align-items:center;gap:12px;' +
            'width:320px;padding:10px 14px 10px 10px;background:linear-gradient(135deg,#2a475e,#1b2838);color:#fff;' +
            'font:13px/1.3 Arial,Helvetica,sans-serif;box-shadow:0 4px 18px rgba(0,0,0,.6);border-radius:3px;' +
            'transform:translateY(140%);transition:transform .35s ease;';
        var icon = document.createElement('div');
        icon.style.cssText = 'flex:none;width:56px;height:56px;background:#000 center/cover no-repeat;border-radius:2px;' +
            (a.icon ? 'background-image:url(' + a.icon + ');' : '');
        var text = document.createElement('div');
        text.style.cssText = 'min-width:0';
        var head = document.createElement('div');
        head.textContent = 'Achievement unlocked';
        head.style.cssText = 'color:#8f98a0;font-size:12px;margin-bottom:2px';
        var title = document.createElement('div');
        title.textContent = a.name || '';
        title.style.cssText = 'font-weight:bold;font-size:15px;white-space:nowrap;overflow:hidden;text-overflow:ellipsis';
        var desc = document.createElement('div');
        desc.textContent = a.desc || '';
        desc.style.cssText = 'color:#c6d4df;font-size:12px;overflow:hidden;max-height:32px';
        text.appendChild(head); text.appendChild(title); if (a.desc) text.appendChild(desc);
        box.appendChild(icon); box.appendChild(text);
        document.body.appendChild(box);
        setTimeout(function () { box.style.transform = 'translateY(0)'; }, 30);
        setTimeout(function () { box.style.transform = 'translateY(140%)'; }, 5000);
        setTimeout(function () { box.remove(); nextToast(); }, 5500);
    }

    var ACH_FILE = APPDATA + '/achievements.json';
    var CLOUD_DIR = APPDATA + '/SteamCloud';
    function loadAch() { try { return JSON.parse(N.readText(ACH_FILE) || '{}') || {}; } catch (e) { return {}; } }
    function saveAch(a) { try { N.writeText(ACH_FILE, JSON.stringify(a)); } catch (e) { } }
    function later(f) { if (typeof f !== 'function') return; var a = Array.prototype.slice.call(arguments, 1); setTimeout(function () { f.apply(null, a); }, 0); }
    var steamUser = { screenName: 'Player', level: 0, accountId: 0, staticAccountId: '0', steamId: '0', type: { name: 'k_EAccountTypeIndividual', value: 1 }, isValid: function () { return 1; }, getRawSteamID: function () { return '0'; } };

    var greenworks = new EventEmitter();
    Object.assign(greenworks, {
        _version: 'omori-ds-offline',
        initAPI: function () { return true; },
        init: function () { return true; },
        isSteamRunning: function () { return true; },
        restartAppIfNecessary: function () { return false; },
        getAppId: function () { return 1150690; },
        getSteamId: function () { return steamUser; },
        getCurrentGameLanguage: function () { return 'english'; },
        getCurrentUILanguage: function () { return 'english'; },
        getCurrentGameInstallDir: function () { return ROOT; },
        activateAchievement: function (name, ok) {
            var a = loadAch();
            if (!a[name]) {
                a[name] = Date.now(); saveAch(a); log('[steam] achievement unlocked (local): ' + name);
                // Pushed to Steam by the app when the player is signed in (Steam.kt), and shown
                // like a Steam pop-up (unless Steam already had it).
                try {
                    var info = N.achievementUnlocked ? N.achievementUnlocked(String(name)) : '';
                    if (info) achievementToast(JSON.parse(info));
                } catch (e) { }
            }
            later(ok);
        },
        getAchievement: function (name, ok) { later(ok, !!loadAch()[name]); },
        clearAchievement: function (name, ok) { var a = loadAch(); delete a[name]; saveAch(a); later(ok); },
        getAchievementNames: function () { return Object.keys(loadAch()); },
        getNumberOfAchievements: function () { return Object.keys(loadAch()).length; },
        getStatInt: function () { return 0; }, getStatFloat: function () { return 0; },
        setStat: function () { return true; }, storeStats: function (ok) { later(ok); },
        isCloudEnabled: function () { return false; }, isCloudEnabledForUser: function () { return false; },
        enableCloud: noop,
        getCloudQuota: function (ok) { later(ok, 0, 0); },
        saveTextToFile: function (file, contents, ok, fail) {
            try { N.mkdir(CLOUD_DIR, true); if (!N.writeText(CLOUD_DIR + '/' + file, contents)) throw new Error('write failed'); later(ok); }
            catch (e) { later(fail, e.message); }
        },
        readTextFromFile: function (file, ok, fail) {
            var t = N.readText(CLOUD_DIR + '/' + file);
            if (t === null || t === undefined) later(fail, 'not found'); else later(ok, t);
        },
        getNumberOfPlayers: function (ok) { later(ok, 0); },
        activateGameOverlay: noop, activateGameOverlayToWebPage: noop,
        isGameOverlayEnabled: function () { return false; },
        isSubscribedApp: function () { return true; },
        isDLCInstalled: function () { return false; },
        runCallbacks: noop
    });
    greenworks = lenient(greenworks, 'greenworks');

    // ------------------------------------------------------------------ require()

    var builtins = {
        fs: fs, path: path, crypto: crypto, os: os, util: util, events: EventEmitter,
        child_process: child_process, buffer: { Buffer: Buffer },
        'nw.gui': nw,
        'pixi.js': undefined, // resolved lazily below
        ncp: function (src, dst, o, cb) { cb = typeof o === 'function' ? o : cb; if (cb) setTimeout(function () { cb(null); }, 0); }
    };

    var moduleCache = {};

    function isFile(p) { var s = N.stat(p); return !!s && JSON.parse(s).file; }

    function resolveModule(p) {
        if (isFile(p)) return p;
        if (isFile(p + '.js')) return p + '.js';
        if (isFile(p + '.json')) return p + '.json';
        var pkg = p + '/package.json';
        if (isFile(pkg)) {
            try {
                var main = JSON.parse(N.readText(pkg)).main;
                if (main) { var r = resolveModule(path.join(p, main)); if (r) return r; }
            } catch (e) { }
        }
        if (isFile(p + '/index.js')) return p + '/index.js';
        return null;
    }

    function loadModule(file) {
        var cached = moduleCache[file];
        if (cached) return cached.exports;
        var src = N.readText(file);
        var module = { id: file, filename: file, exports: {}, loaded: false, children: [], paths: [] };
        moduleCache[file] = module;
        try {
            if (/\.json$/i.test(file)) {
                module.exports = JSON.parse(src);
            } else {
                var dir = path.dirname(file);
                var fn = new Function('exports', 'require', 'module', '__filename', '__dirname',
                    src + '\n//# sourceURL=game://' + file);
                fn.call(module.exports, module.exports, makeRequire(dir), module, file, dir);
            }
        } catch (e) {
            delete moduleCache[file];
            throw e;
        }
        module.loaded = true;
        return module.exports;
    }

    function makeRequire(dir) {
        function req(id) {
            id = String(id);
            if (id.indexOf('node:') === 0) id = id.slice(5);
            if (id === 'pixi.js') return global.PIXI;
            if (Object.prototype.hasOwnProperty.call(builtins, id)) return builtins[id];
            if (/(^|\/)greenworks(\.js)?$/i.test(id)) return greenworks;
            if (id.charAt(0) === '.' || id.charAt(0) === '/') {
                var file = resolveModule(path.resolve(dir, id));
                if (file) return loadModule(file);
            }
            var e = new Error("Cannot find module '" + id + "'");
            e.code = 'MODULE_NOT_FOUND';
            throw e;
        }
        req.resolve = function (id) { return resolveModule(path.resolve(dir, id)) || id; };
        req.cache = moduleCache;
        req.main = processObj.mainModule;
        return req;
    }

    // ------------------------------------------------------------------ virtual gamepad
    // Android sends the Thor's controller state here (Pad.kt). Exposed as a standard
    // W3C gamepad, so RPG Maker and OMORI's own gamepad code and rebinding work unchanged.

    var padButtons = [];
    for (var bi = 0; bi < 17; bi++) padButtons.push({ pressed: false, touched: false, value: 0 });
    var pad = {
        id: 'Xbox 360 Controller (XInput STANDARD GAMEPAD)',
        index: 0,
        connected: true,
        mapping: 'standard',
        timestamp: 0,
        axes: [0, 0, 0, 0],
        buttons: padButtons,
        vibrationActuator: null
    };
    var padList = [pad, null, null, null];
    var padAnnounced = false;

    // A press shorter than one frame would be missed by the game's once-per-frame polling,
    // so a button stays "pressed" until getGamepads() has reported it at least once.
    var padSeen = 0;      // bits the game has observed while pressed
    var padHeld = 0;      // bits physically down
    var padPending = 0;   // released before the game saw them

    function applyMask(mask) {
        for (var i = 0; i < padButtons.length; i++) {
            var down = !!(mask & (1 << i));
            padButtons[i].pressed = down;
            padButtons[i].touched = down;
            padButtons[i].value = down ? 1 : 0;
        }
    }

    global.__dsPad = {
        state: pad,
        set: function (mask, axes, lt, rt) {
            var released = padHeld & ~mask;
            padPending |= released & ~padSeen;
            padSeen &= mask;
            padHeld = mask;
            applyMask(mask | padPending);
            padButtons[6].value = Math.max(padButtons[6].value, lt || 0);
            padButtons[7].value = Math.max(padButtons[7].value, rt || 0);
            padButtons[6].pressed = padButtons[6].pressed || padButtons[6].value > 0.5;
            padButtons[7].pressed = padButtons[7].pressed || padButtons[7].value > 0.5;
            pad.axes = axes || [0, 0, 0, 0];
            pad.timestamp = performance.now();
            if (!padAnnounced) {
                padAnnounced = true;
                try { var ev = new Event('gamepadconnected'); ev.gamepad = pad; global.dispatchEvent(ev); } catch (e) { }
            }
        }
    };
    function getGamepads() {
        if (padPending) {
            // Report pending taps on this poll, release them on the next one.
            var shown = padPending;
            padPending = 0;
            applyMask(padHeld | shown);
            padSeen |= padHeld;
            var list = padList;
            setTimeout(function () { applyMask(padHeld | padPending); }, 0);
            return list;
        }
        padSeen |= padHeld;
        return padList;
    }
    try {
        Object.defineProperty(Navigator.prototype, 'getGamepads', { value: getGamepads, configurable: true, writable: true });
    } catch (e) {
        navigator.getGamepads = getGamepads;
    }

    // ------------------------------------------------------------------ install globals

    global.global = global;
    global.process = processObj;
    global.Buffer = Buffer;
    global.require = makeRequire(WWW);
    global.nw = nw;
    global.close = function () { quit(); };
    global.setImmediate = global.setImmediate || function (f) { var a = Array.prototype.slice.call(arguments, 1); return setTimeout(function () { f.apply(null, a); }, 0); };
    global.clearImmediate = global.clearImmediate || clearTimeout;

    global.addEventListener('error', function (e) {
        log('[error] ' + (e.message || e) + ' @ ' + (e.filename || '?') + ':' + (e.lineno || '?') + (e.error && e.error.stack ? '\n' + e.error.stack : ''));
    });
    global.addEventListener('unhandledrejection', function (e) {
        log('[unhandled rejection] ' + (e.reason && (e.reason.stack || e.reason)));
    });

    // Game-written files go under the game folder: make sure the app-data dirs exist.
    try {
        [APPDATA, APPDATA + '/Local', APPDATA + '/Roaming', APPDATA + '/Temp', APPDATA + '/Local/OMORI'].forEach(function (d) { N.mkdir(d, true); });
        // OMORI's "seen cutscenes" file (%LOCALAPPDATA%/OMORI/CUTSCENE.json). The game reads it at
        // startup and throws if it is missing, so start with an empty one, like a played PC install.
        var cutscenes = APPDATA + '/Local/OMORI/CUTSCENE.json';
        if (!N.exists(cutscenes)) N.writeText(cutscenes, '{}');
    } catch (e) { }

    log('[shim] OMORI DS ' + (CFG.version || '') + ' ready');
})(window);
