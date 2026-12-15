/*
 * Launcher (top screen). Native side: window.__dsLauncher (LauncherActivity.kt); native pushes
 * events through window.onNative (Steam sign-in, QR codes, download progress, updates).
 * Controller: the D-pad moves the hand, A picks, B goes back (Android feeds window.__dsPad).
 */
(function () {
    'use strict';
    var L = window.__dsLauncher;
    var $ = function (id) { return document.getElementById(id); };
    var status = {};
    var stack = [];            // open panels, top last; empty = main menu
    var focus = 0;
    var afterLogin = null;     // 'download' when signing in to download the game
    var afterStorage = null;   // 'folder' | 'download': continue once the game location is chosen
    var unlockDismissed = false, lastKeyState = '';

    function top() { return stack.length ? stack[stack.length - 1] : null; }
    function steam() { return status.steam || {}; }

    // ------------------------------------------------------------ game art & sounds (when available)

    var imageKey = null, artLoaded = false;
    function keyBytes() { var o = []; for (var i = 0; i < 32; i += 2) o.push(parseInt(imageKey.substr(i, 2), 16)); return o; }
    function loadGameFile(path) {
        // RPG Maker's image/audio encryption: 16-byte header, first 16 bytes XORed with the key.
        return fetch('/www/' + path).then(function (r) { if (!r.ok) throw new Error(path); return r.arrayBuffer(); })
            .then(function (buf) {
                var b = new Uint8Array(buf);
                if (imageKey) { b = b.slice(16); var k = keyBytes(); for (var i = 0; i < 16; i++) b[i] ^= k[i]; }
                return b;
            });
    }
    function loadArt() {
        if (artLoaded || imageKey === null) return;
        artLoaded = true;
        var ext = imageKey ? '.rpgmvp' : '.png';
        loadGameFile('img/atlases/Omori_TitleScreen' + ext).then(function (b) { return createImageBitmap(new Blob([b])); }).then(function (atlas) {
            var cable = 40, s = 3, cv = $('logo');
            cv.width = 277 * s; cv.height = (cable + 150) * s;
            var ctx = cv.getContext('2d');
            ctx.imageSmoothingEnabled = false;
            ctx.scale(s, s);
            ctx.drawImage(atlas, 1399, 151, 65, 20, 120, 0, 65, cable + 18);     // cable
            ctx.drawImage(atlas, 1399, 170, 65, 150, 120, cable - 2, 65, 150);  // bulb
            ctx.drawImage(atlas, 918, 150, 277, 150, 0, cable, 277, 150);       // OMORI (white)
            cv.classList.remove('hidden');
            $('logoText').classList.add('hidden');
        }).catch(function () { });
        loadGameFile('img/system/cursor_menu' + ext).then(function (b) { return createImageBitmap(new Blob([b])); }).then(function (img) {
            var c = document.createElement('canvas'); c.width = img.width; c.height = img.height;
            c.getContext('2d').drawImage(img, 0, 0);
            document.documentElement.style.setProperty('--cursor', 'url(' + c.toDataURL() + ')');
            document.body.classList.add('has-cursor');
        }).catch(function () { });
        loadSounds(imageKey ? '.rpgmvo' : '.ogg');
    }

    var audio = null, sounds = {};
    function loadSounds(ext) {
        try { audio = new AudioContext(); } catch (e) { return; }
        var files = { cursor: 'sys_cursor1', ok: 'SYS_select', cancel: 'sys_cancel', buzzer: 'sys_buzzer' };
        Object.keys(files).forEach(function (k) {
            loadGameFile('audio/se/' + files[k] + ext)
                .then(function (b) { return audio.decodeAudioData(b.buffer.slice(b.byteOffset, b.byteOffset + b.byteLength)); })
                .then(function (buf) { sounds[k] = buf; }).catch(function () { });
        });
    }
    function sound(k) {
        if (!audio || !sounds[k]) return;
        if (audio.state === 'suspended') audio.resume();
        var src = audio.createBufferSource(), g = audio.createGain();
        g.gain.value = 0.9;
        src.buffer = sounds[k]; src.connect(g); g.connect(audio.destination); src.start();
    }

    // ------------------------------------------------------------ helpers

    function setVal(id, text, cls) {
        var el = $(id); el.textContent = text; el.className = 'val' + (cls ? ' ' + cls : '');
    }
    function show(id, on) { $(id).classList.toggle('hidden', !on); }
    function gb(b) { return (b / 1073741824).toFixed(1) + ' GB'; }
    function mb(b) { return Math.round(b / 1048576) + ' MB'; }
    function size(b) { return b >= 1073741824 ? gb(b) : mb(b); }
    function pct(f) { return Math.max(0, Math.min(100, Math.round(f * 100))) + '%'; }
    function bar(id, f) { $(id).style.width = pct(f); }

    var dlBusy = function () { var s = (steam().dl || {}).state; return s === 'preparing' || s === 'downloading' || s === 'verifying'; };

    // ------------------------------------------------------------ status -> screen

    window.refresh = function () {
        try { status = JSON.parse(L.status()); } catch (e) { return; }
        var st = steam(), dl = st.dl || {}, key = st.key || {}, upd = status.update || {};
        var ready = status.game && status.keyWorks;

        // main menu values
        setVal('filesVal', status.importing ? 'COPYING...' : dlBusy() ? 'DOWNLOADING...' : status.game ? 'READY' : status.partialDownload ? 'NOT FINISHED' : 'NOT FOUND',
            status.game ? 'good' : 'bad');
        setVal('steamVal', st.login === 'signed_in' ? 'SIGNED IN' : st.login === 'offline' ? 'OFFLINE' : st.login === 'signing_in' ? '...' : 'OPTIONAL',
            st.login === 'signed_in' ? 'good' : '');
        var on = (status.mods || []).filter(function (m) { return m.enabled; }).length;
        setVal('modsVal', status.game ? on + ' ON' : '-');
        setVal('updatesVal', upd.state === 'available' ? 'v' + upd.version + ' READY' : '', upd.state === 'available' ? 'good' : '');
        setVal('playVal', ready ? '' : 'NOT READY');
        $('play').disabled = !ready;
        $('version').textContent = 'v' + status.version;
        $('hint').textContent = !status.game ? 'Get the game in to start.'
            : !status.keyWorks ? (key.state === 'fetching' ? 'Unlocking the game files...' : 'Finish setup to start.')
            : 'Ready.';
        if (status.imageKey !== null && status.imageKey !== undefined && !artLoaded) { imageKey = status.imageKey; loadArt(); }

        autoLayers(ready, key, dl);
        renderAll();
        render();
    };

    /** Opens/closes panels the situation calls for (first start, key lookup, done). */
    var updatePrompted = false;   // the "new version" window opens by itself once per launch

    var wasReady = null;   // null until the first status

    function autoLayers(ready, key, dl) {
        // The game just became playable (download or copy finished): start fresh so the logo,
        // sounds and the bottom screen load from the new files.
        if (wasReady === false && ready) {
            wasReady = true;
            sound('ok');
            setTimeout(function () { L.reloadScreens(); }, 1200);
            return;
        }
        wasReady = ready;
        var t = top();
        var upd = status.update || {};
        if (!updatePrompted && upd.state === 'available' && ready && !t) {
            updatePrompted = true;
            openLayer('updateLayer');
            sound('ok');
            return;
        }
        if (key.state === 'fetching' && lastKeyState !== 'fetching') unlockDismissed = false;
        lastKeyState = key.state;
        if (ready && t && (t.id === 'unlockLayer' || t.id === 'setupLayer' || (t.id === 'dlLayer' && dl.state === 'done'))) {
            stack.forEach(function (l) { l.classList.add('hidden'); });
            stack = []; focus = 0; sound('ok');
            $('hint').textContent = 'Ready. Press PLAY!';
            return;
        }
        if (!status.game && !status.importing && !dlBusy() && !stack.length) openLayer('setupLayer');
        if (status.game && !status.keyWorks && (key.state === 'fetching' || key.state === 'error') && !unlockDismissed &&
            t !== $('unlockLayer') && !isLoginLayer(t)) openLayer('unlockLayer');
    }
    function isLoginLayer(l) { return l && (l.id === 'qrLayer' || l.id === 'passLayer' || l.id === 'guardLayer'); }

    function renderAll() {
        var st = steam(), dl = st.dl || {}, key = st.key || {};
        var signedIn = st.login === 'signed_in', offline = st.login === 'offline';

        // setup
        setVal('setupSteamVal', status.partialDownload ? 'RESUME' : signedIn ? 'SIGNED IN' : '');

        // files
        $('pickBtn').disabled = status.importing || dlBusy();
        $('pickBtn').textContent = status.game ? 'USE A DIFFERENT FOLDER' : 'CHOOSE FOLDER';
        var sto = status.storage || {};
        show('moveBtn', !!sto.canMove);
        $('moveBtn').disabled = status.importing || dlBusy();
        if (!status.importing) $('filesText').textContent = status.game
            ? 'OMORI is set up and ready to play. Game files: ' + (sto.where || 'inside the app') + '. ' +
              (sto['public'] ? 'Your saves are in OMORI/www/save and mods go in OMORI/www/mods. ' : (sto.canMove ? 'Move them to a visible folder to manage saves and mods yourself. ' : '')) +
              'To swap in a different copy of OMORI, choose its folder: your saves on this device are backed up first.'
            : 'Copy the OMORI folder from your PC onto this device (for example into Download), then choose it here: the folder with OMORI.exe and www in it. It gets copied into the app (about 2 GB).';
        $('setupNet').textContent = status.online ? '' : "No internet connection right now. You can still copy your folder in, but setup finishes only once you're online.";

        // storage choice
        $('storageMsg').textContent = sto.mode === 'public' && !sto.access
            ? 'Folder access isn’t allowed yet. Allow it in the screen Android opens, or keep the game hidden.' : '';
        if (top() === $('storageLayer') && afterStorage && (sto.mode === 'private' || (sto.mode === 'public' && sto.access))) {
            var next = afterStorage; afterStorage = null;
            closeLayer(true);
            if (next === 'folder') openLayer('filesLayer'); else goDownload();
        }

        // unlock
        $('unlockText').textContent = key.state === 'fetching'
            ? 'Unlocking the game files with Steam. This happens once and needs an internet connection...'
            : key.state === 'error' ? key.message || 'Couldn\'t unlock the game files.'
            : status.keyWorks ? 'All set!' : 'Waiting...';
        $('retryKeyBtn').disabled = key.state === 'fetching';

        // steam
        show('steamOut', !signedIn && !offline);
        show('steamIn', signedIn || offline);
        show('steamOutBtns', !signedIn && !offline);
        // Signing in to download the game: only the sign-in choices. (Achievements once there's a game.)
        show('achOutBtn', !!status.game && afterLogin !== 'download');
        show('steamInBtns', signedIn || offline);
        $('steamWho').textContent = (signedIn ? 'Signed in as ' : 'Signed in (offline) as ') + (st.account || '');
        var a = st.ach || {};
        var achText = a.steam >= 0 && a.total ? a.steam + ' of ' + a.total + ' achievements unlocked'
            : (a.local || 0) + ' achievement' + (a.local === 1 ? '' : 's') + ' unlocked';
        if (a.state === 'syncing') achText += ' (syncing...)';
        if (a.message) achText += '. ' + a.message;
        $('steamAch').textContent = achText;
        $('steamMsg').textContent = st.loginMessage || '';
        $('syncBtn').disabled = !signedIn || a.state === 'syncing';
        show('reconnectBtn', offline);
        show('syncBtn', signedIn);
        show('steamDownloadBtn', !status.game);
        $('steamDownloadBtn').disabled = !signedIn || status.importing;

        // QR / password / guard
        $('qrMsg').textContent = st.login === 'signing_in' ? 'Waiting for you to approve it in the Steam app...' : (st.loginMessage || '');
        show('qrRetryBtn', st.login !== 'signing_in');
        $('passMsg').textContent = st.login === 'signing_in' ? 'Signing in...' : (st.loginMessage || '');
        $('signInBtn').disabled = st.login === 'signing_in';
        renderGuard(st);

        // download
        renderDownload(dl);

        // updates
        renderUpdate(status.update || {});

        if (top() === $('modsLayer')) renderMods();
    }

    function renderGuard(st) {
        var g = st.guard;
        var confirmOnly = g === 'confirm';
        $('guardText').textContent = g === 'email'
            ? 'Steam sent a code to your email' + (st.guardHint ? ' (' + st.guardHint + ')' : '') + '. Enter it here.'
            : g === 'device' ? 'Enter the code from the Steam Guard screen in your Steam app.'
            : confirmOnly ? 'Open the Steam app on your phone and approve this sign-in.'
            : 'Checking...';
        show('guardCode', !confirmOnly);
        show('guardSubmitBtn', !confirmOnly);
        $('guardMsg').textContent = st.guardWrong ? 'That code didn\'t work. Try again.' : '';
    }

    function renderDownload(dl) {
        var s = dl.state;
        var text = '', sub = '', showBar = false, f = 0;
        if (s === 'preparing') text = 'Checking your Steam account and the space on this device...';
        else if (s === 'ready' || (s === 'idle' && dl.install)) {
            text = 'OMORI (English): ' + size(dl.total) + ' to download, ' + size(dl.install) + ' on this device.';
            sub = dl.note || ('Free space: ' + size(dl.free) + '. You can keep using the device; the download keeps going in the background.');
        } else if (s === 'downloading') {
            showBar = true; f = dl.total ? dl.done / dl.total : 0;
            text = 'Downloading OMORI...';
            sub = dl.note || (size(dl.done) + ' of about ' + size(dl.total));
        } else if (s === 'verifying') {
            showBar = true; f = dl.verify || 0;
            text = 'Checking every file...';
            sub = pct(f);
        } else if (s === 'done') {
            showBar = true; f = 1;
            text = 'OMORI is downloaded!';
            sub = 'Unlocking the game files...';
        } else if (s === 'error') {
            text = dl.message || 'The download stopped.';
            sub = dl.space ? 'Needs ' + size(dl.need) + ' free · this device has ' + size(dl.free) : '';
        } else {
            text = 'Checking...';
        }
        $('dlText').textContent = text;
        $('dlSub').textContent = sub;
        show('dlProgress', showBar);
        bar('dlBar', f);
        show('dlStartBtn', s === 'ready' || s === 'error' || s === 'idle');
        $('dlStartBtn').textContent = s === 'error' ? 'TRY AGAIN' : (status.partialDownload ? 'CONTINUE' : 'DOWNLOAD');
        show('dlPauseBtn', s === 'downloading' || s === 'verifying');
    }

    function renderUpdate(u) {
        var s = u.state, text = '';
        if (s === 'checking') text = 'Checking for updates...';
        else if (s === 'available') text = 'Version ' + u.version + ' is ready to install. You have ' + u.current + '.';
        else if (s === 'downloading') text = 'Downloading version ' + u.version + '...';
        else if (s === 'installing') text = 'Installing... confirm on the screen that pops up.';
        else if (s === 'needs_permission') text = 'Allow this app to install updates, then come back here.';
        else if (s === 'up_to_date') text = 'You have the latest version (' + u.current + ').';
        else if (s === 'failed') text = 'Version ' + u.current + '.';
        else text = 'Version ' + u.current + '.';
        $('updText').textContent = text;
        $('updNotes').textContent = (s === 'available' || s === 'downloading') ? (u.notes || '') : '';
        $('updMsg').textContent = u.message || '';
        show('updProgress', s === 'downloading');
        bar('updBar', u.progress || 0);
        show('updInstallBtn', s === 'available' || s === 'needs_permission' || (s === 'failed' && !!u.version));
        $('updBackBtn').textContent = s === 'available' ? 'LATER' : 'BACK';
        $('updCheckBtn').disabled = s === 'checking' || s === 'downloading' || s === 'installing';
    }

    // ------------------------------------------------------------ focus / cursor

    function items() {
        var root = top() || $('menu');
        return Array.prototype.filter.call(root.querySelectorAll('.item'), function (b) {
            return !b.disabled && b.offsetParent !== null;
        });
    }
    function render() {
        var list = items();
        if (focus >= list.length) focus = list.length - 1;
        if (focus < 0) focus = 0;
        Array.prototype.forEach.call(document.querySelectorAll('.item'), function (b) { b.classList.remove('cursor'); });
        if (list[focus]) { list[focus].classList.add('cursor'); list[focus].scrollIntoView({ block: 'nearest' }); }
    }
    function move(d) {
        var list = items();
        if (!list.length) return;
        focus = (focus + d + list.length) % list.length;
        if (document.activeElement && document.activeElement.tagName === 'INPUT') document.activeElement.blur();
        sound('cursor');
        render();
    }

    function openLayer(id) {
        var l = $(id);
        if (top() === l) return;
        var i = stack.indexOf(l);
        if (i >= 0) { stack.splice(i, 1); }
        stack.push(l);
        l.classList.remove('hidden');
        // keep panels in open order on screen
        l.parentNode.appendChild(l);
        focus = 0;
        renderAll();
        render();
    }
    function closeLayer(force) {
        var l = top();
        if (!l) return false;
        if (l.dataset.modal && !force) return false;
        stack.pop();
        l.classList.add('hidden');
        if (l.id === 'unlockLayer') unlockDismissed = true;
        blurInputs();
        var order = { filesLayer: 1, steamLayer: 2, modsLayer: 3, updateLayer: 4 };
        focus = stack.length ? 0 : (order[l.id] || 0);
        render();
        return true;
    }
    function closeTo(id) {
        while (top() && top().id !== id) closeLayer(true);
    }
    function blurInputs() {
        Array.prototype.forEach.call(document.querySelectorAll('input'), function (i) { i.blur(); });
    }

    // ------------------------------------------------------------ actions

    function renderAchievements() {
        var d;
        try { d = JSON.parse(L.achievements()); } catch (e) { d = { list: [], unlocked: 0, total: 0 }; }
        $('achSummary').textContent = d.total
            ? d.unlocked + ' of ' + d.total + ' unlocked' + (d.fromSteam ? '' : ' on this device. Sign in to Steam to see the full list.')
            : (d.fromSteam ? 'No achievements found.' : "Sign in to Steam to see OMORI's achievements. Ones you unlock while playing show up here.");
        var list = d.list.slice().sort(function (a, b) { return (b.unlocked - a.unlocked) || (b.time - a.time); });
        $('achList').innerHTML = list.map(function (a) {
            var secret = a.hidden && !a.unlocked;
            var icon = a.unlocked ? a.icon : (a.iconGray || a.icon);
            var when = a.unlocked ? (a.time ? new Date(a.time).toLocaleDateString() : 'UNLOCKED') : 'LOCKED';
            return '<button class="item ach' + (a.unlocked ? ' got' : '') + '" data-act="ach">' +
                '<span class="ach-icon"' + (icon ? ' style="background-image:url(' + esc(icon) + ')"' : '') + '></span>' +
                '<span class="ach-text"><span class="ach-name">' + esc(secret ? 'Hidden achievement' : a.name) + '</span>' +
                '<span class="ach-desc">' + esc(secret ? 'Keep playing to find out.' : (a.desc || '')) + '</span></span>' +
                '<span class="val' + (a.unlocked ? ' good' : '') + '">' + esc(when) + '</span></button>';
        }).join('');
    }

    function renderMods() {
        var mods = status.mods || [];
        $('modList').innerHTML = mods.length ? mods.map(function (m) {
            return '<button class="item" data-mod="' + esc(m.id) + '"><span>' + esc(m.name) + '</span><span class="val ' + (m.enabled ? 'good' : '') + '">' + (m.enabled ? 'ON' : 'OFF') + '</span></button>';
        }).join('') : '<div class="text small">No mods installed.</div>';
    }
    function esc(s) { return String(s).replace(/[&<>"]/g, function (c) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]; }); }

    /** Download path: needs a Steam sign-in first. */
    function goDownload() {
        var st = steam();
        if (st.login !== 'signed_in') {
            afterLogin = 'download';
            if (st.login === 'offline') { L.steamReconnect(); }
            openLayer('steamLayer');
            return;
        }
        afterLogin = null;
        var s = (st.dl || {}).state;
        if (s !== 'downloading' && s !== 'verifying' && s !== 'preparing') L.downloadPrepare();
        openLayer('dlLayer');
    }

    function activate(el) {
        if (!el || el.disabled) { sound('buzzer'); return; }
        if (el.tagName === 'INPUT') { el.focus(); return; }
        if (el.dataset.mod) {
            var m = (status.mods || []).filter(function (x) { return x.id === el.dataset.mod; })[0];
            if (m) { L.setMod(m.id, !m.enabled); sound('cursor'); refresh(); }
            return;
        }
        switch (el.dataset.act) {
            case 'play': sound('ok'); L.play(); break;
            case 'files': sound('ok'); openLayer('filesLayer'); break;
            case 'steam': sound('ok'); afterLogin = null; openLayer('steamLayer'); break;
            case 'mods':
                if (!status.game) { sound('buzzer'); break; }
                sound('ok'); renderMods(); openLayer('modsLayer'); break;
            case 'updates': sound('ok'); openLayer('updateLayer'); if ((status.update || {}).state !== 'available') L.updateCheck(); break;
            case 'bug': sound('ok'); L.reportBug(); break;
            case 'exit': sound('cancel'); setTimeout(function () { L.exit(); }, 150); break;

            case 'setupFolder': case 'setupSteam': case 'steamDownload':
                sound('ok');
                var action = el.dataset.act === 'setupFolder' ? 'folder' : 'download';
                var st0 = status.storage || {};
                // First time: choose where the game goes (visible folder or hidden).
                if (!status.game && (!st0.mode || (st0.mode === 'public' && !st0.access))) { afterStorage = action; openLayer('storageLayer'); break; }
                if (action === 'folder') openLayer('filesLayer'); else goDownload();
                break;
            case 'storagePublic': sound('ok'); L.chooseStorage('public'); break;
            case 'storagePrivate': sound('ok'); L.chooseStorage('private'); break;
            case 'moveGame': sound('ok'); L.moveToPublic(); break;

            case 'pick': sound('ok'); L.pickFolder(); break;
            case 'retryKey': sound('ok'); unlockDismissed = false; L.retryKey(); break;

            case 'qr': sound('ok'); clearQr(); openLayer('qrLayer'); L.steamQr(); break;
            case 'qrRetry': sound('ok'); clearQr(); L.steamQr(); break;
            case 'password': sound('ok'); $('pass').value = ''; openLayer('passLayer'); setTimeout(function () { $('user').focus(); }, 50); break;
            case 'signIn':
                sound('ok'); blurInputs();
                L.steamLogin($('user').value, $('pass').value);
                $('pass').value = '';           // don't keep it in the page
                break;
            case 'guardSubmit':
                var code = $('guardCode').value.trim();
                if (!code) { sound('buzzer'); break; }
                sound('ok'); blurInputs(); L.steamGuard(code); $('guardCode').value = '';
                if (top() === $('guardLayer')) closeLayer(true);
                break;
            case 'cancelLogin':
                sound('cancel'); L.steamCancel(); $('pass').value = ''; $('guardCode').value = '';
                closeTo('steamLayer'); if (!top()) openLayer('steamLayer');
                break;
            case 'sync': sound('ok'); L.steamSync(); break;
            case 'achievements': sound('ok'); renderAchievements(); openLayer('achLayer'); break;
            case 'ach': sound('cursor'); break;
            case 'reconnect': sound('ok'); L.steamReconnect(); break;
            case 'signOut': sound('cancel'); L.steamSignOut(); break;

            case 'dlStart': sound('ok'); L.downloadStart(); break;
            case 'dlPause': sound('cancel'); L.downloadCancel(); break;

            case 'updInstall': sound('ok'); L.updateInstall(); break;
            case 'updCheck': sound('ok'); L.updateCheck(); break;

            case 'close': sound('cancel'); closeLayer(); break;
        }
        refresh();
    }

    document.addEventListener('click', function (e) {
        var t = e.target.closest('.item');
        if (!t) return;
        var list = items(), i = list.indexOf(t);
        if (i >= 0) { focus = i; render(); }
        activate(t);
    });
    $('pass').addEventListener('keydown', function (e) { if (e.key === 'Enter') activate($('signInBtn')); });
    $('user').addEventListener('keydown', function (e) { if (e.key === 'Enter') $('pass').focus(); });
    $('guardCode').addEventListener('keydown', function (e) { if (e.key === 'Enter') activate($('guardSubmitBtn')); });

    // ------------------------------------------------------------ native events

    function clearQr() { var c = $('qr'); c.width = c.width; c.classList.add('empty'); }
    function drawQr(n, bits) {
        var c = $('qr'), px = Math.max(2, Math.floor(220 / n));
        c.width = c.height = n * px;
        var g = c.getContext('2d');
        g.fillStyle = '#fff'; g.fillRect(0, 0, c.width, c.height);
        g.fillStyle = '#000';
        for (var y = 0; y < n; y++) for (var x = 0; x < n; x++) if (bits.charCodeAt(y * n + x) === 49) g.fillRect(x * px, y * px, px, px);
        c.classList.remove('empty');
    }

    window.onNative = function (e) {
        if (!e) return;
        if (e.type === 'qr') drawQr(e.size, e.bits);
        if (e.type === 'guard') { refresh(); openLayer('guardLayer'); if (steam().guard !== 'confirm') setTimeout(function () { $('guardCode').focus(); }, 50); return; }
        if (e.type === 'login') {
            refresh();
            if (e.ok) {
                sound('ok');
                closeTo('steamLayer');
                if (afterLogin === 'download') { closeLayer(true); goDownload(); }
            } else {
                sound('buzzer');
                if (top() === $('guardLayer')) closeLayer(true);
            }
            return;
        }
        refresh();
    };

    // Copy progress from the native side.
    window.onImport = function (o) {
        var barEl = $('progress'), txt = $('progressText');
        barEl.classList.remove('hidden');
        if (o.state === 'counting') { txt.textContent = 'Looking at the folder...'; bar('progressBar', 0); }
        else if (o.state === 'copying') {
            bar('progressBar', o.done / o.total);
            txt.textContent = 'Copying ' + o.done + ' / ' + o.total + ' files (' + o.mb + ' MB)';
        } else if (o.state === 'done') {
            bar('progressBar', 1);
            txt.textContent = o.message || ('Done! Copied ' + o.total + ' files (' + o.mb + ' MB).');
            sound('ok');
        } else if (o.state === 'error') {
            barEl.classList.add('hidden');
            txt.textContent = o.message;
            sound('buzzer');
        }
        refresh();
    };

    // ------------------------------------------------------------ controller

    var held = 0, repeatAt = 0, repeatDir = 0;
    window.__dsPad = {
        set: function (mask, axes) {
            var ax = axes || [0, 0];
            // D-pad up/down/left/right (12-15) or the left stick. Left/up = previous, right/down = next
            // (panel buttons sit side by side, menus stack up and down).
            var down = mask | (ax[1] < -0.5 ? 1 << 12 : 0) | (ax[1] > 0.5 ? 1 << 13 : 0) |
                (ax[0] < -0.5 ? 1 << 14 : 0) | (ax[0] > 0.5 ? 1 << 15 : 0);
            var pressed = down & ~held;
            held = down;
            var PREV = (1 << 12) | (1 << 14), NEXT = (1 << 13) | (1 << 15);
            if (pressed & PREV) { move(-1); repeatDir = -1; repeatAt = Date.now() + 380; }
            else if (pressed & NEXT) { move(1); repeatDir = 1; repeatAt = Date.now() + 380; }
            if (!(down & (PREV | NEXT))) repeatDir = 0;
            if (pressed & 1) activate(items()[focus]);                                  // A
            if (pressed & 2) {                                                          // B
                var t = top();
                if (t && isLoginLayer(t)) activate(t.querySelector('[data-act="cancelLogin"]'));
                else if (t && closeLayer()) sound('cancel');
            }
            if (pressed & (1 << 9) && !top()) activate($('play'));                      // START = play
        }
    };
    setInterval(function () {
        if (repeatDir && Date.now() >= repeatAt) { move(repeatDir); repeatAt = Date.now() + 110; }
    }, 30);

    refresh();
    render();
})();
