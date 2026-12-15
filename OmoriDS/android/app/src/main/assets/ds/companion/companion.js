/*
 * OMORI DS bottom-screen menu. Receives game state via window.onGameState and the room picture
 * via window.onGameMap (pushed by companion-game.js through Android), sends actions with
 * __dsCompanion.action(json). Drawn with the game's own UI art (decrypted on the fly).
 */
(function () {
    'use strict';
    var bridge = window.__dsCompanion;
    var $ = function (id) { return document.getElementById(id); };
    var DPR = window.devicePixelRatio || 1;

    var state = null;
    var mapData = null;        // {mapId, cols, rows, image}
    var mapImage = null;       // ImageBitmap of the room
    var tab = 'map';   // opens on the map
    var selActor = null;
    var selKey = null;
    var replace = null;        // {actorId, slot} while choosing a skill for a slot
    var imageKey = null;
    var actionSeq = 0;

    // ------------------------------------------------------------ settings

    var SETTINGS_KEY = 'omorids.companion';
    var settings = { sound: true, big: false, partyTop: false, follow: true, battleBottom: true };
    try { Object.assign(settings, JSON.parse(localStorage.getItem(SETTINGS_KEY) || '{}')); } catch (e) { }
    function saveSettings() { localStorage.setItem(SETTINGS_KEY, JSON.stringify(settings)); applySettings(); }
    function applySettings() {
        document.body.classList.toggle('big', !!settings.big);
        document.body.classList.toggle('party-top', !!settings.partyTop);
    }
    applySettings();

    // ------------------------------------------------------------ talking to the game

    function send(a) {
        a.id = ++actionSeq;
        if (bridge) bridge.action(JSON.stringify(a));
    }
    function sound(name) { if (settings.sound) send({ type: 'sound', name: name }); }

    // ------------------------------------------------------------ game images

    var images = {};
    function keyBytes() {
        var out = [];
        for (var i = 0; i < 32 && imageKey; i += 2) out.push(parseInt(imageKey.substr(i, 2), 16));
        return out;
    }
    /** Loads img/<folder>/<name> from the game, decrypting .rpgmvp like RPG Maker does. */
    var atlasMap = {};   // 'system/Name' -> [atlasName, x, y, w, h] (from the game's Atlas data)
    function loadImage(folder, name) {
        var id = folder + '/' + name;
        if (images[id]) return images[id];
        var at = atlasMap[id];
        if (at) {
            // Same as the game: this image lives inside a packed atlas; crop it out.
            images[id] = loadImage('atlases', at[0]).then(function (atlas) {
                return createImageBitmap(atlas, at[1], at[2], at[3], at[4]);
            });
            images[id].catch(function () { delete images[id]; });
            return images[id];
        }
        var enc = !!imageKey;
        var url = '/www/img/' + folder + '/' + encodeURIComponent(name) + (enc ? '.rpgmvp' : '.png');
        images[id] = fetch(url).then(function (r) {
            if (!r.ok) throw new Error(id + ' ' + r.status);
            return r.arrayBuffer();
        }).then(function (buf) {
            var bytes = new Uint8Array(buf);
            if (enc) {
                bytes = bytes.slice(16);
                var k = keyBytes();
                for (var i = 0; i < 16; i++) bytes[i] ^= k[i];
            }
            return createImageBitmap(new Blob([bytes], { type: 'image/png' }));
        });
        images[id].catch(function () { delete images[id]; });
        return images[id];
    }

    // The OMORI logo from the title screen atlas (white "black space" version, with its bulb and
    // cable), laid out the way Omori Title Screen.js does it.
    var logoDrawn = false;
    function drawLogo() {
        if (logoDrawn || !uiLoaded) return;
        logoDrawn = true;
        loadImage('atlases', 'Omori_TitleScreen').then(function (atlas) {
            var cable = 70;
            var cv = $('logo');
            var s = 3;
            cv.width = 277 * s; cv.height = (cable + 150) * s;
            var ctx = cv.getContext('2d');
            ctx.imageSmoothingEnabled = false;
            ctx.scale(s, s);
            ctx.drawImage(atlas, 1399, 151, 65, 20, 120, 0, 65, cable + 18);      // OMO_STRING_BS, stretched
            ctx.drawImage(atlas, 1399, 170, 65, 150, 120, cable - 2, 65, 150);   // OMO_BULB_BS
            ctx.drawImage(atlas, 918, 150, 277, 150, 0, cable, 277, 150);        // OMO_TITLE_BS
        }).catch(function () { logoDrawn = false; });
    }

    var ui = {};
    function loadUi() {
        var wanted = { box: 'newtagmenud', states: 'faceset_states', heart: 'hp_icon' };
        Object.keys(wanted).forEach(function (k) {
            loadImage('system', wanted[k]).then(function (img) { ui[k] = img; drawCards(); drawMaps(); }).catch(function () { });
        });
        loadImage('system', 'cursor_menu').then(function (img) {
            var c = document.createElement('canvas');
            c.width = img.width; c.height = img.height;
            c.getContext('2d').drawImage(img, 0, 0);
            document.documentElement.style.setProperty('--cursor', 'url(' + c.toDataURL() + ')');
        }).catch(function () { });
    }

    // ------------------------------------------------------------ party status boxes

    var CARD_W = 155, FACE_H = 106, BOX_H = 109, CARD_H = FACE_H + BOX_H;
    var faceFrame = 0;
    setInterval(function () { faceFrame = (faceFrame + 1) % 3; drawCards(); }, 200);

    function outlinedText(ctx, text, x, y, align) {
        ctx.textAlign = align || 'left';
        ctx.lineWidth = 3; ctx.strokeStyle = '#000'; ctx.lineJoin = 'round';
        ctx.strokeText(text, x, y);
        ctx.fillStyle = '#fff';
        ctx.fillText(text, x, y);
    }

    function drawCard(cv, a, face) {
        var cssW = cv.clientWidth || 130;
        var pw = Math.round(cssW * DPR), ph = Math.round(pw * CARD_H / CARD_W);
        if (cv.width !== pw || cv.height !== ph) { cv.width = pw; cv.height = ph; }
        var s = pw / CARD_W;
        var ctx = cv.getContext('2d');
        ctx.setTransform(1, 0, 0, 1, 0, 0);
        ctx.clearRect(0, 0, pw, ph);
        ctx.setTransform(s, 0, 0, s, 0, 0);
        ctx.imageSmoothingEnabled = false;
        // Emotion background behind the face. Toast (knocked out) is just the animated toast face,
        // without the static background.
        var toast = a.dead || a.emotion === 'TOAST';
        if (ui.states && !toast) ctx.drawImage(ui.states, (a.back % 4) * 100, Math.floor(a.back / 4) * 100, 100, 100, 27, 4, 100, 100);
        if (face && a.face) {
            var f = a.face, col = faceFrame % (f.frames || 1);
            ctx.drawImage(face, col * f.w, f.row * f.h, f.w, f.h, (CARD_W - 106) / 2, 0, 106, 106);
        }
        var y0 = FACE_H;
        if (ui.box) ctx.drawImage(ui.box, 0, 0, CARD_W, BOX_H, 0, y0, CARD_W, BOX_H);
        else { ctx.fillStyle = '#000'; ctx.fillRect(0, y0, CARD_W, BOX_H); }
        if (a.exp > 0) {
            var g = ctx.createLinearGradient(2, 0, 2 + 151 * a.exp, 0);
            g.addColorStop(0, 'rgb(51, 0, 196)'); g.addColorStop(1, 'rgb(254, 145, 246)');
            ctx.fillStyle = g;
            ctx.fillRect(2, y0 + 30, 151 * a.exp, 15);
        }
        var hpw = a.mhp > 0 ? Math.round(116 * a.hp / a.mhp) : 0;
        var mpw = a.mmp > 0 ? Math.round(116 * a.mp / a.mmp) : 0;
        if (ui.box && hpw > 0) ctx.drawImage(ui.box, 0, 109, hpw, 14, 29, y0 + 56, hpw, 14);
        if (ui.box && mpw > 0) ctx.drawImage(ui.box, 0, 123, mpw, 14, 29, y0 + 84, mpw, 14);
        ctx.textBaseline = 'middle';
        ctx.font = '20px OmoriGame';
        ctx.fillStyle = '#000';
        ctx.textAlign = 'left';
        ctx.fillText(a.name, 9, y0 + 15);
        ctx.font = '16px OmoriGame';
        outlinedText(ctx, 'LVL. ' + a.level, 10, y0 + 38);
        outlinedText(ctx, a.hp + '/' + a.mhp, 142, y0 + 63, 'right');
        outlinedText(ctx, a.mp + '/' + a.mmp, 142, y0 + 91, 'right');
    }

    function drawCardsIn(root) {
        if (!state || !state.party) return;
        state.party.forEach(function (a) {
            var cv = root.querySelector('.member[data-actor="' + a.id + '"] canvas');
            if (!cv) return;
            if (!a.face) { drawCard(cv, a, null); return; }
            loadImage('faces', a.face.name).then(function (img) { drawCard(cv, a, img); }, function () { drawCard(cv, a, null); });
        });
    }
    function drawCards() {
        drawCardsIn($('party'));
        if (!$('picker').classList.contains('hidden')) drawCardsIn($('pickerCards'));
    }

    function renderParty() {
        var inBattle = battleActive();
        var showSel = !inBattle && (tab === 'skills' || tab === 'equip');
        var turn = inBattle && battle.actorId && ['actor', 'skill', 'item', 'target'].indexOf(battle.mode) >= 0 ? battle.actorId : 0;
        // Picking a friend as the target: the hand points at the friend being targeted.
        if (inBattle && battle.mode === 'target' && battle.targetKind === 'ally') turn = battle.allyId;
        var html = state.party.map(function (a) {
            return '<button class="member' + (showSel && a.id === selActor ? ' sel' : '') + (a.id === turn ? ' turn' : '') +
                '" data-actor="' + a.id + '"><canvas></canvas></button>';
        }).join('');
        var el = $('party');
        if (el._html !== html) { el.innerHTML = html; el._html = html; }
        drawCards();
    }

    // ------------------------------------------------------------ item icons

    function drawIcon(cv, icon) {
        if (!icon) return;
        loadImage('system', icon.sheet).then(function (img) {
            var cw = img.width / icon.cols, ch = img.height / icon.rows;
            var sx = (icon.index % icon.cols) * cw, sy = Math.floor(icon.index / icon.cols) * ch;
            var size = Math.round((cv.clientWidth || 30) * DPR);
            cv.width = size; cv.height = size;
            var ctx = cv.getContext('2d');
            ctx.drawImage(img, sx, sy, cw, ch, 0, 0, size, size);
        }).catch(function () { });
    }
    function drawListIcons() {
        Array.prototype.forEach.call(document.querySelectorAll('canvas[data-icon]'), function (cv) {
            if (cv._drawn === cv.dataset.icon) return;
            cv._drawn = cv.dataset.icon;
            drawIcon(cv, JSON.parse(cv.dataset.icon));
        });
    }

    // ------------------------------------------------------------ lists

    function esc(s) {
        return String(s == null ? '' : s).replace(/[&<>"']/g, function (c) { return { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]; });
    }
    function iconAttr(icon) { return icon ? ' data-icon="' + esc(JSON.stringify(icon)) + '"' : ''; }
    function actorById(id) { return (state.party || []).filter(function (a) { return a.id === id; })[0] || null; }
    function currentActor() { return actorById(selActor) || state.party[0]; }

    function rowsFor() {
        if (tab === 'snacks' || tab === 'toys' || tab === 'important') {
            return (state.items[tab] || []).map(function (it) {
                return { key: tab + ':' + it.id, name: it.name, right: 'x' + it.count, desc: it.desc, icon: it.icon, item: it };
            });
        }
        var actor = currentActor();
        if (!actor) return [];
        var rows = [];
        if (tab === 'skills') {
            if (replace && replace.actorId === actor.id) {
                var cur = actor.skillSlots[replace.slot].skill;
                rows.push({ section: 'REPLACE ' + (cur ? cur.name : '-----') + ' WITH...' });
                actor.learned.forEach(function (sk) {
                    rows.push({ key: 'cand:' + sk.id, name: sk.name, right: sk.cost ? sk.cost + ' JUICE' : '', desc: sk.desc, pick: sk.id });
                });
                rows.push({ key: 'cand:0', name: '-----', desc: 'Leave this slot empty.', pick: 0 });
                return rows;
            }
            actor.skillSlots.forEach(function (s) {
                var sk = s.skill;
                rows.push({ key: 'slot:' + actor.id + ':' + s.slot, name: sk ? sk.name : '-----', tag: s.locked ? 'LOCKED' : '',
                    right: sk && sk.cost ? sk.cost + ' JUICE' : '', desc: sk ? sk.desc : 'Empty slot.', slot: s, actor: actor });
            });
            return rows;
        }
        actor.equips.forEach(function (e) {
            rows.push({ section: e.kind + (e.locked ? ' (LOCKED)' : '') });
            rows.push({ key: 'eq:' + actor.id + ':' + e.slot, name: e.name || '-----', tag: 'ON', icon: e.icon,
                desc: e.desc || 'Nothing equipped.', equipSlot: e, actor: actor });
            e.candidates.forEach(function (c) {
                rows.push({ key: 'gear:' + actor.id + ':' + e.slot + ':' + c.id, name: c.name, right: 'x' + c.count, icon: c.icon,
                    desc: c.desc, candidate: c, equipSlot: e, actor: actor });
            });
        });
        return rows;
    }

    function button(label, act) { return '<button data-act="' + act + '">' + esc(label) + '</button>'; }

    /** Buttons under the description for the selected row. */
    function actionsFor(row) {
        if (tab === 'skills' && replace) {
            return (row && row.pick !== undefined ? button('EQUIP', 'pick') : '') + button('CANCEL', 'cancelReplace');
        }
        if (!row) return '';
        var blocked = !state.canAct && (row.item || row.slot || row.equipSlot);
        if (blocked) return '<span class="why">' + (state.inBattle ? 'Not during battle.' : 'Can\'t do that right now.') + '</span>';
        var html = '';
        if (row.item && tab === 'snacks') html += button('USE', 'useItem');
        if (row.slot) {
            if (row.slot.skill && row.slot.skill.field) html += button('USE', 'useSkill');
            if (!row.slot.locked) html += button('REPLACE', 'replace');
        }
        if (row.equipSlot && !row.equipSlot.locked) {
            if (row.candidate) html += button('EQUIP', 'equip');
            else if (row.equipSlot.name) html += button('TAKE OFF', 'takeOff');
        }
        return html;
    }

    var currentRows = [];
    function selectedRow() { return currentRows.filter(function (r) { return r.key === selKey; })[0] || null; }

    function renderList() {
        var rows = currentRows = rowsFor();
        var head = '';
        if ((tab === 'skills' || tab === 'equip') && !replace) {
            var actor = currentActor();
            head = '<div class="section">' + esc(actor ? actor.name : '') + ' - tap a friend below to switch</div>';
        }
        var html = head + (rows.length ? rows.map(function (r) {
            if (r.section) return '<div class="section">' + esc(r.section) + '</div>';
            return '<button class="row' + (r.key === selKey ? ' cursor' : '') + '" data-key="' + esc(r.key) + '">' +
                (r.icon ? '<canvas class="icon"' + iconAttr(r.icon) + '></canvas>' : '') +
                '<span class="name">' + esc(r.name) + (r.tag ? '<span class="tag">' + r.tag + '</span>' : '') + '</span>' +
                (r.right ? '<span class="right">' + esc(r.right) + '</span>' : '') + '</button>';
        }).join('') : '<div class="empty">Nothing here.</div>');
        var el = $('list');
        if (el._html !== html) { el.innerHTML = html; el._html = html; drawListIcons(); }
        renderDetail();
    }

    function renderDetail() {
        var row = selectedRow();
        var head = row ? (row.icon ? '<canvas' + iconAttr(row.icon) + '></canvas>' : '') + '<span>' + esc(row.name) + '</span>' : '';
        var h = $('detailHead');
        if (h._html !== head) { h.innerHTML = head; h._html = head; drawListIcons(); }
        var desc = row ? (row.desc || '...') : (tab === 'skills' && replace ? 'Choose a skill for this slot.' : 'Tap something to read about it.');
        $('desc').textContent = desc;
        var actions = actionsFor(row);
        var el = $('actions');
        if (el._html !== actions) { el.innerHTML = actions; el._html = actions; }
    }

    function doAction(act) {
        var row = selectedRow();
        var actor = currentActor();
        switch (act) {
            case 'useItem':
                openPicker('USE ' + row.name + ' ON...', function (targetId) {
                    send({ type: 'useItem', itemId: row.item.id, actorId: targetId });
                });
                break;
            case 'useSkill': {
                var sk = row.slot.skill;
                if (sk.scope === 7 || sk.scope === 9) {
                    openPicker(sk.name + ' ON...', function (targetId) {
                        send({ type: 'useSkill', actorId: row.actor.id, skillId: sk.id, targetId: targetId });
                    });
                } else {
                    send({ type: 'useSkill', actorId: row.actor.id, skillId: sk.id });
                }
                break;
            }
            case 'replace':
                sound('ok');
                replace = { actorId: row.actor.id, slot: row.slot.slot };
                selKey = null;
                render();
                break;
            case 'pick':
                send({ type: 'equipSkill', actorId: replace.actorId, slot: replace.slot, skillId: row.pick });
                replace = null; selKey = null;
                break;
            case 'cancelReplace':
                sound('cancel');
                replace = null; selKey = null;
                render();
                break;
            case 'equip':
                send({ type: 'equipItem', actorId: actor.id, slot: row.equipSlot.slot, itemId: row.candidate.id });
                selKey = null;
                break;
            case 'takeOff':
                send({ type: 'equipItem', actorId: actor.id, slot: row.equipSlot.slot, itemId: 0 });
                break;
        }
    }

    // ------------------------------------------------------------ target picker

    var pickerCallback = null;

    function openPicker(title, cb) {
        sound('ok');
        pickerCallback = cb;
        $('pickerTitle').textContent = title;
        var html = state.party.map(function (a) {
            return '<button class="member" data-pick="' + a.id + '" data-actor="' + a.id + '"><canvas></canvas></button>';
        }).join('');
        var cards = $('pickerCards');
        cards.innerHTML = html;
        $('picker').classList.remove('hidden');
        drawCardsIn(cards);
        // Slide each card up from where it sits in the party row.
        Array.prototype.forEach.call(cards.children, function (el) {
            var from = $('party').querySelector('.member[data-actor="' + el.dataset.actor + '"]');
            if (!from) return;
            var a = from.getBoundingClientRect(), b = el.getBoundingClientRect();
            el.style.transition = 'none';
            el.style.transform = 'translate(' + (a.left - b.left) + 'px,' + (a.top - b.top) + 'px) scale(' + (a.width / b.width) + ')';
            el.style.transformOrigin = '0 0';
        });
        cards.getBoundingClientRect();
        Array.prototype.forEach.call(cards.children, function (el) { el.style.transition = ''; el.style.transform = ''; });
    }

    function closePicker() {
        $('picker').classList.add('hidden');
        pickerCallback = null;
    }

    // ------------------------------------------------------------ maps (pan / pinch / tap)

    // Smooth player position: the game sends positions 20x a second while moving; glide the
    // short gap between updates so the marker keeps up without stepping.
    var posFrom = null, posTo = null, posTime = 0, POS_MS = 60;
    var START_ZOOM = 2;
    function setPositions(p) {
        if (!p) return;
        var now = performance.now();
        // Snap instead of gliding on room changes and long jumps.
        var jump = !posTo || posTo.mapId !== p.mapId || Math.abs(posTo.x - p.x) + Math.abs(posTo.y - p.y) > 4;
        posFrom = jump ? p : currentPositions();
        posTo = p;
        posTime = now;
    }
    function currentPositions() {
        if (!posTo) return null;
        var t = Math.min(1, (performance.now() - posTime) / POS_MS);
        if (!posFrom || t >= 1) return posTo;
        function lerp(a, b) { return a + (b - a) * t; }
        return {
            x: lerp(posFrom.x, posTo.x), y: lerp(posFrom.y, posTo.y),
            followers: posTo.followers.map(function (f, i) {
                var o = posFrom.followers[i] || f;
                return [lerp(o[0], f[0]), lerp(o[1], f[1])];
            })
        };
    }

    function MapView(canvas, onTap, lockButton) {
        this.canvas = canvas;
        this.onTap = onTap;
        this.lockButton = lockButton;
        this.zoom = START_ZOOM; // 1 = whole room fits
        this.center = null;     // image coords used when not locked on
        this.locked = true;
        this.pointers = {};
        var self = this;
        new ResizeObserver(function () { self.draw(); }).observe(canvas.parentElement);
        canvas.addEventListener('pointerdown', function (e) { self.down(e); });
        canvas.addEventListener('pointermove', function (e) { self.move(e); });
        canvas.addEventListener('pointerup', function (e) { self.up(e); });
        canvas.addEventListener('pointercancel', function (e) { self.up(e, true); });
    }

    MapView.prototype.layout = function () {
        var w = Math.round(this.canvas.clientWidth * DPR), h = Math.round(this.canvas.clientHeight * DPR);
        if (this.canvas.width !== w || this.canvas.height !== h) { this.canvas.width = w; this.canvas.height = h; }
        if (!mapImage) return null;
        var fit = Math.min(w / mapImage.width, h / mapImage.height);
        var scale = fit * this.zoom;
        var c = this.center;
        var pos = currentPositions();
        if (this.locked && pos && mapData) {
            var tile = mapImage.width / mapData.cols;
            c = { x: (pos.x + 0.5) * tile, y: (pos.y + 0.5) * tile };
        } else if (!c) {
            c = { x: mapImage.width / 2, y: mapImage.height / 2 };
        }
        // Keep the picture covering the view when zoomed in.
        var halfW = w / 2 / scale, halfH = h / 2 / scale;
        var cx = mapImage.width <= halfW * 2 ? mapImage.width / 2 : Math.min(mapImage.width - halfW, Math.max(halfW, c.x));
        var cy = mapImage.height <= halfH * 2 ? mapImage.height / 2 : Math.min(mapImage.height - halfH, Math.max(halfH, c.y));
        return { w: w, h: h, scale: scale, ox: w / 2 - cx * scale, oy: h / 2 - cy * scale, cx: cx, cy: cy };
    };

    MapView.prototype.draw = function () {
        var cv = this.canvas;
        if (!cv.clientWidth || !cv.clientHeight) return;
        var L = this.layout();
        var ctx = cv.getContext('2d');
        ctx.setTransform(1, 0, 0, 1, 0, 0);
        ctx.clearRect(0, 0, cv.width, cv.height);
        if (!L || !state || !posTo || !mapData || mapData.mapId !== state.mapId) {
            ctx.fillStyle = '#888';
            ctx.font = Math.round(16 * DPR) + 'px OmoriGame';
            ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
            ctx.fillText('Drawing the map...', cv.width / 2, cv.height / 2);
            return;
        }
        ctx.imageSmoothingEnabled = L.scale < 1;
        ctx.drawImage(mapImage, L.ox, L.oy, mapImage.width * L.scale, mapImage.height * L.scale);
        var tile = mapImage.width / mapData.cols * L.scale;
        function at(x, y) { return [L.ox + (x + 0.5) * tile, L.oy + (y + 0.5) * tile]; }
        var pos = currentPositions();
        if (this.lockButton) this.lockButton.classList.toggle('hidden', this.locked || this.zoom <= 1);
        pos.followers.forEach(function (f) {
            var p = at(f[0], f[1]);
            ctx.beginPath(); ctx.arc(p[0], p[1], Math.max(3 * DPR, tile * 0.28), 0, Math.PI * 2);
            ctx.fillStyle = '#fff'; ctx.fill(); ctx.lineWidth = DPR * 1.5; ctx.strokeStyle = '#000'; ctx.stroke();
        });
        var me = at(pos.x, pos.y);
        var hs = Math.max(14 * DPR, tile * 1.1);
        if (ui.heart) { ctx.imageSmoothingEnabled = false; ctx.drawImage(ui.heart, me[0] - hs / 2, me[1] - hs / 2, hs, hs); }
        else { ctx.beginPath(); ctx.arc(me[0], me[1], hs / 2, 0, Math.PI * 2); ctx.fillStyle = '#e8414a'; ctx.fill(); }
    };

    // Each room (and opening the big map) starts zoomed in a bit and locked on you.
    MapView.prototype.reset = function () { this.zoom = START_ZOOM; this.center = null; this.locked = true; };
    MapView.prototype.lockOn = function () { this.locked = true; this.center = null; this.draw(); };
    MapView.prototype.unlock = function (L) {
        if (!this.locked && this.center) return;
        this.locked = false;
        this.center = { x: L.cx, y: L.cy };
    };

    MapView.prototype.down = function (e) {
        this.canvas.setPointerCapture(e.pointerId);
        this.pointers[e.pointerId] = { x: e.clientX, y: e.clientY };
        var ids = Object.keys(this.pointers);
        if (ids.length === 1) { this.gesture = { tap: true, t: Date.now(), x: e.clientX, y: e.clientY, wasLocked: this.locked }; }
        if (ids.length === 2) {
            var a = this.pointers[ids[0]], b = this.pointers[ids[1]];
            var L = this.layout();
            var wasLocked = this.gesture ? this.gesture.wasLocked : this.locked;
            // A pinch never unlocks: undo any unlock the first finger caused before the second landed.
            if (wasLocked && !this.locked) { this.locked = true; this.center = null; }
            this.gesture = { tap: false, pinch: true, pinched: true, wasLocked: wasLocked,
                dist: Math.hypot(a.x - b.x, a.y - b.y), zoom: this.zoom, cx: L ? L.cx : 0, cy: L ? L.cy : 0 };
        }
    };

    MapView.prototype.move = function (e) {
        var p = this.pointers[e.pointerId];
        if (!p || !this.gesture) return;
        var dx = e.clientX - p.x, dy = e.clientY - p.y;
        p.x = e.clientX; p.y = e.clientY;
        var g = this.gesture, L = this.layout();
        if (!L) return;
        var ids = Object.keys(this.pointers);
        if (g.pinch && ids.length === 2) {
            var a = this.pointers[ids[0]], b = this.pointers[ids[1]];
            var d = Math.hypot(a.x - b.x, a.y - b.y);
            this.zoom = Math.max(1, Math.min(8, g.zoom * d / g.dist));
            // Locked on: zoom around you. Otherwise let the pinch move the view too.
            if (!this.locked) {
                if (!this.center) this.center = { x: L.cx, y: L.cy };
                this.center.x -= dx / 2 * DPR / L.scale;
                this.center.y -= dy / 2 * DPR / L.scale;
            }
            this.draw();
            return;
        }
        // After a pinch, the finger left on the screen doesn't drag (until all fingers lift).
        if (g.pinched) return;
        if (Math.abs(e.clientX - g.x) + Math.abs(e.clientY - g.y) > 10) g.tap = false;
        if (!g.tap && this.zoom > 1 && Math.abs(e.clientX - g.x) + Math.abs(e.clientY - g.y) > 20) {
            this.unlock(L);   // dragging = looking around
            this.center.x -= dx * DPR / L.scale;
            this.center.y -= dy * DPR / L.scale;
            this.draw();
        }
    };

    MapView.prototype.up = function (e, cancelled) {
        delete this.pointers[e.pointerId];
        var g = this.gesture;
        if (Object.keys(this.pointers).length === 0) {
            this.gesture = null;
            if (!cancelled && g && g.tap && Date.now() - g.t < 450) this.onTap();
        } else if (g) g.tap = false;
    };

    var miniMap = new MapView($('mapCanvas'), function () {
        sound('ok');
        $('mapFullName').textContent = $('mapName').textContent;
        $('mapFull').classList.remove('hidden');
        bigMap.reset();
        requestAnimationFrame(function () { bigMap.draw(); });
    }, $('lockMini'));
    var bigMap = new MapView($('mapFullCanvas'), function () {
        sound('cancel');
        $('mapFull').classList.add('hidden');
        requestAnimationFrame(function () { miniMap.draw(); });
    }, $('lockFull'));

    function mapsVisible() { return (state && state.playing) && (tab === 'map' || !$('mapFull').classList.contains('hidden')); }
    function drawMaps() {
        if (tab === 'map') miniMap.draw();
        if (!$('mapFull').classList.contains('hidden')) bigMap.draw();
    }
    // Redraw every frame while a map is on screen so you glide smoothly.
    (function loop() {
        if (mapsVisible() && mapImage) drawMaps();
        requestAnimationFrame(loop);
    })();

    // ------------------------------------------------------------ battle

    var battle = null;   // from onBattle: {mode, energy, art, actorId, index, commands | list, kind}
    function battleActive() { return !!(battle && settings.battleBottom && state && state.playing); }

    // Command art: crop the game's command images (same frames the game uses).
    function drawCommandArt(cv, art, i, cols, rows) {
        loadImage('system', art).then(function (img) {
            var sw = img.width / cols, sh = img.height / rows;
            var sx = (i % cols) * sw, sy = Math.floor(i / cols) * sh;
            var cssW = cv.clientWidth || 150;
            cv.width = Math.round(cssW * DPR); cv.height = Math.round(cv.width * sh / sw);
            var ctx = cv.getContext('2d');
            ctx.imageSmoothingEnabled = false;
            ctx.drawImage(img, sx, sy, sw, sh, 0, 0, cv.width, cv.height);
        }).catch(function () { });
    }

    // Energy bar: background row by energy, the EKG line row for the energy, and the number.
    function drawEnergy() {
        var cv = $('energy');
        if (!battle || battle.stressShown === false) { cv.classList.add('hidden'); return; }
        cv.classList.remove('hidden');
        var a = battle.art, e = battle.energy;
        var key = a.stress + ':' + a.ekg + ':' + e;
        if (cv._key === key) return;
        cv._key = key;
        Promise.all([loadImage('system', a.stress), loadImage('system', a.ekg)]).then(function (imgs) {
            var bg = imgs[0], ekg = imgs[1];
            var rowH = bg.height / a.stressRows;
            var row = a.stressRows === 4 ? (e > 6 ? 2 : e > 3 ? 1 : 0) : Math.min(Math.max(Math.floor(e / 2), 0), 4);
            var s = 3;
            cv.width = 360 * s; cv.height = Math.round(rowH * s);
            var ctx = cv.getContext('2d');
            ctx.imageSmoothingEnabled = false;
            ctx.setTransform(s, 0, 0, s, 0, 0);
            ctx.clearRect(0, 0, 360, rowH);
            ctx.drawImage(bg, 0, row * rowH, 360, rowH, 0, 0, 360, rowH);
            ctx.drawImage(ekg, 0, e * 28, Math.min(290, ekg.width), 28, 20, 8, Math.min(290, ekg.width), 28);
            ctx.font = '28px OmoriGame';
            ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
            ctx.lineWidth = 4; ctx.strokeStyle = '#000'; ctx.strokeText(String(e).padStart(2, '0'), 336, 22);
            ctx.fillStyle = '#fff'; ctx.fillText(String(e).padStart(2, '0'), 336, 22);
        }).catch(function () { });
    }

    function renderBattle() {
        drawEnergy();
        var b = battle, html = '', key = b.mode;
        var actor = actorById(b.actorId);
        if (b.mode === 'party' || b.mode === 'actor') {
            var isParty = b.mode === 'party';
            var cols = isParty ? 1 : b.art.actorCols;
            key += ':' + b.index + ':' + JSON.stringify(b.commands) + ':' + b.art.actor;
            html = (isParty ? '' : '<div class="battle-title">WHAT WILL ' + esc(actor ? actor.name : '') + ' DO?</div>') +
                '<div class="bcmds' + (isParty ? ' party' : '') + '" style="grid-template-columns:repeat(' + cols + ', 1fr)">' +
                b.commands.map(function (c, i) {
                    return '<button class="bcmd' + (i === b.index ? ' sel' : '') + (c.enabled ? '' : ' off') + '" data-bcmd="' + i + '">' +
                        '<canvas style="width:' + (isParty ? 420 : 200) + 'px" data-art="' + i + '"></canvas></button>';
                }).join('') + '</div>';
        } else if (b.mode === 'skill' || b.mode === 'item') {
            var sel = b.list[b.index];
            key += ':' + b.index + ':' + JSON.stringify(b.list);
            html = '<div class="battle-lists"><section class="win list bgrid" style="grid-template-columns:repeat(' + (b.cols || 1) + ', minmax(0, 1fr))">' +
                (b.list.length ? b.list.map(function (r, i) {
                    var right = b.mode === 'skill' ? (r.cost ? r.cost + ' JUICE' : '') : (r.count !== undefined ? 'x' + r.count : '');
                    return '<button class="row' + (i === b.index ? ' cursor' : '') + (r.enabled ? '' : ' off') + '" data-brow="' + i + '">' +
                        (r.icon ? '<canvas class="icon"' + iconAttr(r.icon) + '></canvas>' : '') +
                        '<span class="name">' + esc(r.name) + '</span>' + (right ? '<span class="right">' + esc(right) + '</span>' : '') + '</button>';
                }).join('') : '<div class="empty">Nothing here.</div>') +
                '</section><section class="win detail">' +
                '<div class="detail-head"><span>' + esc(sel ? sel.name : '') + '</span></div>' +
                '<div class="desc">' + esc(sel ? sel.desc || '' : '') + '</div>' +
                '<div class="actions">' + (sel ? '<button data-bact="use">USE</button>' : '') + '<button data-bact="back">BACK</button></div>' +
                '</section></div>';
        } else if (b.mode === 'target' && b.targetKind === 'enemy') {
            key += ':' + b.index + ':' + JSON.stringify(b.targets);
            html = '<div class="battle-title">CHOOSE A TARGET</div><div class="targets">' +
                b.targets.map(function (t, i) {
                    return '<button class="win target' + (i === b.index ? ' sel' : '') + '" data-btarget="' + i + '">' +
                        '<span class="tname">' + esc(t.name) + '</span>' +
                        '<span class="thp"><i style="width:' + Math.round(Math.max(0, Math.min(1, t.hp)) * 100) + '%"></i></span>' +
                        (t.emotion && t.emotion !== 'NEUTRAL' ? '<span class="temo">' + esc(t.emotion) + '</span>' : '') + '</button>';
                }).join('') + '</div><div class="battle-hint">TAP AGAIN TO CONFIRM</div><button class="battle-back" data-bact="back">BACK</button>';
        } else if (b.mode === 'target') {
            key += ':' + b.index;
            html = '<div class="battle-title">CHOOSE A FRIEND BELOW</div><div class="battle-hint">TAP AGAIN TO CONFIRM</div><button class="battle-back" data-bact="back">BACK</button>';
        } else {
            html = '';
        }
        var el = $('battleMain');
        if (el._key === key) return;
        el._key = key;
        var listScroll = el.querySelector('.list') ? el.querySelector('.list').scrollTop : 0;
        el.innerHTML = html;
        var list = el.querySelector('.list');
        if (list) {
            list.scrollTop = listScroll;
            var cur = list.querySelector('.row.cursor');
            if (cur) cur.scrollIntoView({ block: 'nearest' });
        }
        Array.prototype.forEach.call(el.querySelectorAll('canvas[data-art]'), function (cv) {
            var i = +cv.dataset.art;
            if (b.mode === 'party') drawCommandArt(cv, b.art.party, i, 1, b.art.partyRows);
            else drawCommandArt(cv, b.art.actor, i, b.art.actorCols, 2);
        });
        drawListIcons();
    }

    function battleTap(t) {
        var b = battle;
        if (t.dataset.btarget !== undefined) {
            var ti = +t.dataset.btarget;
            send({ type: 'battle', op: ti === b.index ? 'ok' : 'select', win: 'enemy', index: ti });
        } else if (t.dataset.actor !== undefined && b.mode === 'target' && b.targetKind === 'ally') {
            var id = +t.dataset.actor;
            send({ type: 'battle', op: id === b.allyId ? 'ok' : 'select', win: 'ally', actorId: id });
        } else if (t.dataset.bcmd !== undefined) {
            send({ type: 'battle', op: 'ok', win: b.mode, index: +t.dataset.bcmd });
        } else if (t.dataset.brow !== undefined) {
            var i = +t.dataset.brow;
            // First tap points at it (and shows what it does), second tap uses it.
            send({ type: 'battle', op: i === b.index ? 'ok' : 'select', win: b.mode, index: i });
        } else if (t.dataset.bact === 'use') {
            send({ type: 'battle', op: 'ok', win: b.mode, index: b.index });
        } else if (t.dataset.bact === 'back') {
            send({ type: 'battle', op: 'cancel' });
        }
    }

    // ------------------------------------------------------------ settings (press and hold the cog)

    // Steam achievements (from the app: Steam's list + what was unlocked on this device).
    function showAchievements() {
        var d;
        try { d = JSON.parse(bridge.achievements()); } catch (e) { d = { list: [], unlocked: 0, total: 0 }; }
        $('achSummary').textContent = d.total
            ? d.unlocked + ' OF ' + d.total + ' UNLOCKED' + (d.fromSteam ? '' : ' (SIGN IN TO STEAM IN THE LAUNCHER FOR THE FULL LIST)')
            : 'SIGN IN TO STEAM IN THE LAUNCHER TO SEE ALL ACHIEVEMENTS.';
        var list = d.list.slice().sort(function (a, b) { return (b.unlocked - a.unlocked) || (b.time - a.time); });
        $('achList').innerHTML = list.map(function (a) {
            var secret = a.hidden && !a.unlocked;
            var icon = a.unlocked ? a.icon : (a.iconGray || a.icon);
            return '<div class="ach-row' + (a.unlocked ? ' got' : '') + '">' +
                '<span class="ach-icon"' + (icon ? ' style="background-image:url(' + esc(icon) + ')"' : '') + '></span>' +
                '<span class="ach-text"><span class="ach-name">' + esc(secret ? 'Hidden achievement' : a.name) + '</span>' +
                '<span class="ach-desc">' + esc(secret ? 'Keep playing to find out.' : (a.desc || '')) + '</span></span>' +
                '<span class="ach-when">' + (a.unlocked ? (a.time ? esc(new Date(a.time).toLocaleDateString()) : 'UNLOCKED') : 'LOCKED') + '</span></div>';
        }).join('');
        $('settings').classList.add('hidden');
        $('achievements').classList.remove('hidden');
        $('achList').scrollTop = 0;
    }

    var SETTING_ROWS = [
        { key: 'sound', label: 'SOUNDS', values: [true, false], names: ['ON', 'OFF'] },
        { key: 'big', label: 'TEXT SIZE', values: [false, true], names: ['NORMAL', 'BIG'] },
        { key: 'partyTop', label: 'PARTY', values: [false, true], names: ['BOTTOM', 'TOP'] },
        { key: 'battleBottom', label: 'BATTLE MENU', values: [true, false], names: ['BOTTOM', 'TOP'] }
    ];

    function renderSettings() {
        // SCREEN lives in the game (it changes the game's resolution), so it reads the game's state.
        var screenRow = state && state.wide !== null && state.wide !== undefined
            ? '<button class="set-row" data-set="screen"><span>SCREEN</span><span class="val">' + (state.wide ? 'WIDE' : '4:3') + '</span></button>' : '';
        var achRow = bridge && bridge.achievements
            ? '<button class="set-row" data-set="achievements"><span class="label-only">ACHIEVEMENTS</span><span></span></button>' : '';
        var bugRow = bridge && bridge.reportBug
            ? '<button class="set-row" data-set="bug"><span class="label-only">REPORT A BUG</span><span></span></button>' : '';
        var quitRow = bridge && gameRunning()
            ? '<button class="set-row danger" data-set="quit"><span class="label-only">QUIT TO LAUNCHER</span><span></span></button>' : '';
        $('settingsRows').innerHTML = screenRow + SETTING_ROWS.map(function (r) {
            var i = r.values.indexOf(settings[r.key]);
            return '<button class="set-row" data-set="' + r.key + '"><span>' + r.label + '</span><span class="val">' + r.names[Math.max(0, i)] + '</span></button>';
        }).join('') + achRow + bugRow + quitRow;
    }

    // Cogs: one in the status line, one on the "waiting for game" screen. Both need a hold.
    setupCog($('cog'), $('cogFill'));
    setupCog($('cogIdle'), $('cogIdle').querySelector('i'));

    function setupCog(cog, fill) {
        var timer = 0, opened = false;
        function reset() {
            clearTimeout(timer);
            fill.style.transition = 'none';
            fill.style.clipPath = 'inset(100% 0 0 0)';
        }
        cog.addEventListener('pointerdown', function (e) {
            e.preventDefault();
            opened = false;
            reset();
            fill.getBoundingClientRect();
            fill.style.transition = 'clip-path 0.8s linear';
            fill.style.clipPath = 'inset(0 0 0 0)';
            timer = setTimeout(function () {
                opened = true;
                reset();
                sound('ok');
                renderSettings();
                $('settings').classList.remove('hidden');
            }, 800);
        });
        ['pointerup', 'pointercancel', 'pointerleave'].forEach(function (ev) {
            cog.addEventListener(ev, function () {
                if (!opened && ev === 'pointerup') toast('Hold to open settings');
                opened = true; // only one hint per press
                reset();
            });
        });
    }

    function gameRunning() {
        try { return JSON.parse(bridge.launcherInfo()).inGame; } catch (e) { return !!(state && state.playing); }
    }

    function askConfirm(text, yes) {
        $('confirmText').textContent = text;
        $('confirm').classList.remove('hidden');
        $('confirmYes').onclick = function () { $('confirm').classList.add('hidden'); yes(); };
        $('confirmNo').onclick = function () { sound('cancel'); $('confirm').classList.add('hidden'); };
    }

    // ------------------------------------------------------------ page

    // Before/without a running game (launcher), get the art key from Android so the logo shows.
    function ensureIdleArt() {
        if (uiLoaded || !bridge || !bridge.launcherInfo) return;
        try {
            var info = JSON.parse(bridge.launcherInfo());
            if (info.imageKey !== null && info.imageKey !== undefined) {
                imageKey = info.imageKey || null;
                uiLoaded = true;
                loadUi();
            }
        } catch (e) { }
    }

    function showIdle(text) {
        ensureIdleArt();
        $('idleText').textContent = text;
        $('idle').classList.remove('hidden');
        $('app').classList.add('hidden');
        closePicker();
        $('mapFull').classList.add('hidden');
        drawLogo();
    }

    function render() {
        // During cutscenes the menu stays up; actions are blocked by canAct, like when paused.
        if (!state || !state.playing) { showIdle('WAITING FOR GAME'); return; }
        $('idle').classList.add('hidden');
        $('app').classList.remove('hidden');
        if (selActor === null || !actorById(selActor)) selActor = state.party.length ? state.party[0].id : null;
        if (replace && (!actorById(replace.actorId) || replace.actorId !== selActor)) replace = null;
        var where = state.location || state.map || '';
        $('where').textContent = where;
        $('clams').textContent = state.clams;
        $('mapName').textContent = where;
        $('mapFullName').textContent = where;
        syncTabs();
        renderParty();
        var inBattle = battleActive();
        $('tabs').classList.toggle('hidden', inBattle);
        $('content').classList.toggle('hidden', inBattle);
        $('battle').classList.toggle('hidden', !inBattle);
        if (inBattle) { renderBattle(); return; }
        var isMap = tab === 'map';
        $('list').classList.toggle('hidden', isMap);
        $('detail').classList.toggle('hidden', isMap);
        $('mapview').classList.toggle('hidden', !isMap);
        if (isMap) drawMaps(); else renderList();
        if (!$('mapFull').classList.contains('hidden')) bigMap.draw();
    }

    function syncTabs() {
        Array.prototype.forEach.call(document.querySelectorAll('.tabs button'), function (b) {
            var on = b.dataset.tab === tab;
            b.classList.toggle('on', on);
        });
    }

    document.addEventListener('click', function (e) {
        var t = e.target.closest('button');

        if (!$('settings').classList.contains('hidden')) {
            if (t && t.dataset.set === 'quit') {
                sound('ok');
                askConfirm('QUIT TO THE LAUNCHER?\nAnything since your last save will be lost.', function () {
                    sound('cancel');
                    $('settings').classList.add('hidden');
                    bridge.quitToLauncher();
                });
            } else if (t && t.dataset.set === 'bug') {
                sound('ok');
                bridge.reportBug();
            } else if (t && t.dataset.set === 'achievements') {
                sound('ok');
                showAchievements();
            } else if (t && t.dataset.set === 'screen') {
                sound('cursor');
                send({ type: 'screen', wide: !state.wide });
                setTimeout(renderSettings, 600);
            } else if (t && t.dataset.set) {
                var r = SETTING_ROWS.filter(function (x) { return x.key === t.dataset.set; })[0];
                var i = r.values.indexOf(settings[r.key]);
                settings[r.key] = r.values[(i + 1) % r.values.length];
                saveSettings();
                hello();
                sound('cursor');
                renderSettings();
                $('party')._html = null;
                render();
            } else if (t && t.id === 'settingsDone') {
                sound('cancel');
                $('settings').classList.add('hidden');
            }
            return;
        }

        if (!$('achievements').classList.contains('hidden')) {
            if (t && t.id === 'achDone') { sound('cancel'); $('achievements').classList.add('hidden'); }
            return;
        }

        if (!$('picker').classList.contains('hidden')) {
            if (t && t.dataset.pick && pickerCallback) {
                var cb = pickerCallback;
                closePicker();
                cb(+t.dataset.pick);
            } else {
                sound('cancel');
                closePicker();
            }
            return;
        }

        if (!t || t.disabled || t.id === 'cog') return;
        if (battleActive() && (t.closest('#battle') || (t.dataset.actor && battle.mode === 'target' && battle.targetKind === 'ally'))) { battleTap(t); return; }
        if (t.id === 'lockMini' || t.id === 'lockFull') {
            sound('cursor');
            (t.id === 'lockMini' ? miniMap : bigMap).lockOn();
            return;
        }
        if (t.dataset.act) { doAction(t.dataset.act); return; }
        if (t.dataset.tab) {
            if (tab !== t.dataset.tab) sound('cursor');
            tab = t.dataset.tab; selKey = null; replace = null;
            $('party')._html = null;
            render();
            if (tab === 'map') requestAnimationFrame(function () { miniMap.draw(); });
        } else if (t.dataset.actor) {
            sound('cursor');
            selActor = +t.dataset.actor;
            if (tab !== 'skills' && tab !== 'equip') tab = 'skills';
            selKey = null; replace = null;
            $('party')._html = null;
            render();
        } else if (t.dataset.key) {
            sound('cursor');
            selKey = selKey === t.dataset.key ? null : t.dataset.key;
            render();
        }
    });

    var toastTimer = 0;
    function toast(msg) {
        var el = $('toast');
        el.textContent = msg;
        el.classList.remove('hidden');
        clearTimeout(toastTimer);
        toastTimer = setTimeout(function () { el.classList.add('hidden'); }, 1800);
    }

    // ------------------------------------------------------------ from the game

    var uiLoaded = false;
    window.onGameState = function (s) {
        if (s.atlas) atlasMap = s.atlas;
        if (s.imageKey !== undefined) {
            imageKey = s.imageKey || null;
            if (!uiLoaded) { uiLoaded = true; loadUi(); }
        }
        state = s;
        render();
    };
    window.onPlayerPos = function (p) { setPositions(p); };
    window.onBattle = function (b) {
        var was = battleActive();
        battle = b;
        if (was !== battleActive()) { $('party')._html = null; render(); }
        else if (battleActive()) { renderBattle(); renderParty(); }
    };

    // Tell the game we're here (it only hides its battle menus while we are) + the setting.
    function hello() { send({ type: 'hello', battleBottom: settings.battleBottom }); }
    setInterval(hello, 1500);
    hello();
    window.onGameMap = function (m) {
        mapData = m;
        mapImage = null;
        miniMap.reset(); bigMap.reset();
        var img = new Image();
        img.onload = function () {
            createImageBitmap(img).then(function (bmp) { if (mapData === m) { mapImage = bmp; drawMaps(); } });
        };
        img.src = m.image;
    };
    window.onActionResult = function (r) { if (r && r.message) toast(r.message); };
    window.addEventListener('resize', function () { $('party')._html = null; render(); });

    if (document.fonts) document.fonts.load('20px OmoriGame').then(function () { drawCards(); render(); });
    if (bridge) { bridge.ready(); bridge.action(JSON.stringify({ type: 'resend' })); }
})();
