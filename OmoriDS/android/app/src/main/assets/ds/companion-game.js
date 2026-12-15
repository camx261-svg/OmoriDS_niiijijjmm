/*
 * OMORI DS: game side of the bottom-screen companion.
 * Sends a snapshot of what the menu shows (party, bag, skills, equipment) a few times a
 * second when it changes, and runs actions the companion asks for (window.__dsCompanionAction).
 */
(function () {
    'use strict';
    var N = window.__dsNative;
    if (!N || !N.companionState) return;

    var lastJson = '';
    var keySent = false;

    function clean(text) {
        // Strip RPG Maker escape codes like \c[3], \i[12], \n<...> for plain display.
        return String(text || '')
            .replace(/<br\s*\/?>/gi, '\n')
            .replace(/\\[A-Za-z]+\[[^\]]*\]/g, '').replace(/\\[{}.|!><^$]/g, '')
            .replace(/[ \t]*\n[ \t]*/g, '\n').replace(/\n{2,}/g, '\n').trim();
    }

    function faceOf(actor) {
        var name = actor.battleStatusFaceName ? actor.battleStatusFaceName() : null;
        var row = 0;
        try { row = actor.statusFaceIndex ? actor.statusFaceIndex() : 0; } catch (e) { }
        if (name) return { name: name, w: 106, h: 106, row: row || 0, frames: 3 };
        var menuName = actor.menuStatusFaceName ? actor.menuStatusFaceName() : null;
        if (menuName) return { name: menuName, w: 124, h: 124, row: 0, frames: 3 };
        return null;
    }

    function emotionOf(actor) {
        // OMORI emotions are states (HAPPY, ECSTATIC, SAD, DEPRESSED, ANGRY, ENRAGED, ...).
        var names = actor.states().map(function (s) { return String(s.name || '').toUpperCase(); });
        var known = ['MANIC', 'ECSTATIC', 'HAPPY', 'MISERABLE', 'DEPRESSED', 'SAD', 'FURIOUS', 'ENRAGED', 'ANGRY', 'AFRAID', 'STRESSED', 'TOAST'];
        for (var i = 0; i < known.length; i++) if (names.indexOf(known[i]) >= 0) return known[i];
        return actor.isDead() ? 'TOAST' : 'NEUTRAL';
    }

    function iconOf(item) {
        try {
            var d = DataManager.getItemIconGraphicsData(item);
            return d && d.name ? { sheet: d.name, index: d.index || 0, rows: d.rows, cols: d.columns } : null;
        } catch (e) { return null; }
    }

    function expRateOf(actor) {
        try {
            var base = actor.currentLevelExp();
            var next = actor.nextLevelExp() - base;
            return next > 0 ? Math.min(1, Math.max(0, (actor.currentExp() - base) / next)) : 1;
        } catch (e) { return 0; }
    }

    // Skills that make sense outside battle: healing HEART or JUICE on friends.
    var ALLY_SCOPES = [7, 8, 9, 10, 11];
    function isEngineHeal(skill) {
        if (skill.damage && (skill.damage.type === 3 || skill.damage.type === 4)) return true;
        return (skill.effects || []).some(function (e) { return e.code === 11 || e.code === 12; });
    }

    // Some heals (TEA TIME, FAST FOOD) heal in their battle action sequence ("HP +40%: target")
    // rather than with a damage formula. Read those percentages so they work outside battle too.
    var seqCache = {};
    function sequenceHeal(skill) {
        if (seqCache[skill.id] !== undefined) return seqCache[skill.id];
        var m = /<target action>([\s\S]*?)<\/target action>/i.exec(skill.note || '');
        var out = null;
        if (m) {
            var hp = /HP\s*\+\s*(\d+)%\s*:\s*target/i.exec(m[1]);
            var mp = /MP\s*\+\s*(\d+)%\s*:\s*target/i.exec(m[1]) || /target\.gainMp\(\s*Math\.ceil\(\s*target\.mmp\s*\*\s*(0?\.\d+)\s*\)\s*\)/i.exec(m[1]);
            var hpPct = hp ? Number(hp[1]) / 100 : 0;
            var mpPct = mp ? (mp[1].indexOf('.') >= 0 ? Number(mp[1]) : Number(mp[1]) / 100) : 0;
            if (hpPct || mpPct) out = { hp: hpPct, mp: mpPct };
        }
        seqCache[skill.id] = out;
        return out;
    }

    function isFieldSkill(skill) {
        if (!skill || ALLY_SCOPES.indexOf(skill.scope) < 0) return false;
        return isEngineHeal(skill) || !!sequenceHeal(skill);
    }

    function skillInfo(actor, s) {
        return { id: s.id, name: clean(s.name), cost: actor.skillMpCost ? actor.skillMpCost(s) : s.mpCost, desc: clean(s.description),
            field: isFieldSkill(s), scope: s.scope };
    }

    function skillSlotsOf(actor) {
        var slots = actor._equippedSkills || [];
        var out = [];
        for (var i = 0; i < 4; i++) {
            var s = $dataSkills[slots[i]];
            var info = s ? skillInfo(actor, s) : null;
            out.push({ slot: i, skill: info, locked: actor.isEquipSkillSlotLocked ? !!actor.isEquipSkillSlotLocked(i) : false });
        }
        return out;
    }

    function learnedOf(actor) {
        var list = actor.equipableSkills ? actor.equipableSkills() : [];
        return list.filter(Boolean).map(function (s) { return skillInfo(actor, s); });
    }

    function skillsOf(actor) {
        var equipped = (actor._equippedSkills || []).filter(Boolean);
        return actor.skills().filter(function (s) { return s && s.name && !s.meta.HideInMenu; }).map(function (s) {
            return { id: s.id, name: clean(s.name), cost: s.mpCost, desc: clean(s.description), equipped: equipped.indexOf(s.id) >= 0 };
        });
    }

    function equipsOf(actor) {
        var slots = actor.equipSlots();
        var equips = actor.equips();
        return slots.map(function (etype, index) {
            var e = equips[index];
            var candidates = $gameParty.equipItems().filter(function (item) {
                return item && item.etypeId === etype && actor.canEquip(item);
            }).map(function (item) {
                return { id: item.id, name: clean(item.name), desc: clean(item.description), icon: iconOf(item), count: $gameParty.numItems(item) };
            });
            var locked = (actor.isEquipTypeLocked && actor.isEquipTypeLocked(index + 1)) || !actor.isEquipChangeOk(index);
            return {
                slot: index, kind: index === 0 ? 'WEAPON' : 'CHARM',
                name: e ? clean(e.name) : '', desc: e ? clean(e.description) : '', icon: e ? iconOf(e) : null,
                locked: !!locked, candidates: candidates
            };
        });
    }

    function itemsOf(kind) {
        return $gameParty.items().filter(function (item) {
            if (!item || item.meta.HideInMenu) return false;
            if (kind === 'snacks') return DataManager.isConsumableItem(item);
            if (kind === 'toys') return DataManager.isToyItem(item);
            return DataManager.isKeyItem(item);
        }).sort(function (a, b) {
            var ia = a.meta.ListIndex === undefined ? a.id : Number(a.meta.ListIndex);
            var ib = b.meta.ListIndex === undefined ? b.id : Number(b.meta.ListIndex);
            return ia - ib;
        }).map(function (item) {
            return { id: item.id, name: clean(item.name), count: $gameParty.numItems(item), desc: clean(item.description), icon: iconOf(item) };
        });
    }

    // Same heal sounds OMORI's own item menu plays (by the item's/skill's animation).
    function playHealSound(obj) {
        var name = obj && obj.animationId === 213 ? 'BA_heal_juice' : 'BA_Heart_Heal';
        AudioManager.playSe({ name: name, volume: 90, pitch: 100, pan: 0 });
    }

    function canAct() {
        var s = SceneManager._scene;
        return !!s && s.constructor === Scene_Map && !$gameMap.isEventRunning() && !$gameMessage.isBusy() && !SceneManager.isSceneChanging();
    }

    function snapshot() {
        var scene = SceneManager._scene;
        var playing = !!(scene && window.$gameParty && $gameParty.members && $gameParty.members().length && window.$gameMap && $gameMap.mapId() > 0);
        var state = { scene: scene ? scene.constructor.name : '', playing: playing };
        state.wide = window.OmoriDS && OmoriDS.wide ? OmoriDS.wide.enabled : null; // null = no widescreen
        // Bottom screen background matches the top: white during the OMOCAT/caution splash.
        state.bg = scene && scene.constructor.name === 'Scene_SplashScreens' ? 'white' : 'black';
        if (!keySent && window.$dataSystem && $dataSystem.encryptionKey) {
            state.imageKey = $dataSystem.hasEncryptedImages ? $dataSystem.encryptionKey : '';
            // Images the game takes from packed atlases (e.g. battle art): where to crop them.
            var src = window.$atlasData && $atlasData.source, atlas = {};
            if (src) Object.keys(src).forEach(function (k) {
                var m = /^img\/(system|faces)\/(.+)\.png$/.exec(k), r = src[k] && src[k].sourceRect;
                if (m && r) atlas[m[1] + '/' + m[2]] = [src[k].atlasName, r.x, r.y, r.width, r.height];
            });
            state.atlas = atlas;
        }
        if (!playing) return state;
        state.inBattle = $gameParty.inBattle();
        state.canAct = canAct();
        state.map = clean(($dataMapInfos[$gameMap.mapId()] || {}).name || $gameMap.displayName() || '');
        state.location = clean($gameMap.displayName() || '');
        state.clams = $gameParty.gold();
        state.playtime = $gameSystem.playtimeText();
        state.party = $gameParty.members().map(function (a) {
            return {
                id: a.actorId(), name: clean(a.name()), level: a.level,
                hp: a.hp, mhp: a.mhp, mp: a.mp, mmp: a.mmp,
                emotion: emotionOf(a), face: faceOf(a), dead: a.isDead(),
                back: a.statusBackIndex ? a.statusBackIndex() : 0, exp: expRateOf(a),
                skills: skillsOf(a), equips: equipsOf(a), skillSlots: skillSlotsOf(a), learned: learnedOf(a)
            };
        });
        state.items = { snacks: itemsOf('snacks'), toys: itemsOf('toys'), important: itemsOf('important') };
        state.mapId = $gameMap.mapId();
        return state;
    }

    // ------------------------------------------------------------------ battle menus
    // The command menu (FIGHT/RUN, ATTACK/SKILL/SNACK/TOY), skill/snack/toy lists and the
    // energy bar are shown on the bottom screen. The real windows keep working (controller
    // still drives them); while the companion is connected they're just not drawn up top.

    var companionSeen = 0;          // last 'hello' from the bottom screen
    var battleOnBottom = true;      // companion setting
    function companionConnected() { return battleOnBottom && Date.now() - companionSeen < 4000; }

    function worldArt() {
        var w = $gameVariables.value(22);
        var actor = { 1: 'BattleCommands_DreamWorld', 2: 'BattleCommands_Faraway', 3: 'BattleCommands_BlackSpace', 4: 'BattleCommands_BlackSpace', 5: 'BattleCommands_BlackSpace' }[w] || 'BattleCommands_DreamWorld';
        var party = { 1: 'PartyCommands_DreamWorld', 2: 'PartyCommands_Faraway', 3: 'PartyCommands_BlackSpace', 4: 'PartyCommands_BlackSpace', 5: 'PartyCommands_FinalBattle' }[w] || 'PartyCommands_DreamWorld';
        var finalParty = w === 5 || ($gameVariables.value(1220) >= 5 && $gameTroop._troopId === 891);
        if (finalParty) party = 'PartyCommands_FinalBattle';
        var black = w === 3 || w === 4;
        return {
            actor: actor, actorCols: [3, 4, 5].indexOf(w) >= 0 ? 1 : 2,
            party: party, partyRows: finalParty ? 1 : 2,
            stress: black ? 'StressBar_BlackSpace' : 'StressBar_DreamWorld', stressRows: black ? 4 : 5,
            ekg: w === 1 ? 'energy_dw_line' : 'energy_stress_ekg_line'
        };
    }

    function battleWindows(scene) {
        return { party: scene._partyCommandWindow, actor: scene._actorCommandWindow, skill: scene._skillWindow,
            item: scene._itemWindow, enemy: scene._enemyWindow, ally: scene._actorWindow };
    }

    function battleSnapshot() {
        var scene = SceneManager._scene;
        if (!(scene instanceof Scene_Battle) || !scene._actorCommandWindow) return null;
        var w = battleWindows(scene);
        var open = function (win) { return win && win.active && win.isOpen && win.isOpen(); };
        var mode = open(w.party) ? 'party' : open(w.actor) ? 'actor' : open(w.skill) ? 'skill' : open(w.item) ? 'item'
            : (open(w.enemy) || (w.ally && w.ally.active)) ? 'target' : 'busy';
        var energy = $gameParty.stressEnergyCount || 0;
        if ($gameParty.actorIsAffectedByState && ($gameParty.actorIsAffectedByState(1, 20) || $gameParty.actorIsAffectedByState(8, 20))) energy = 10;
        var actor = BattleManager.actor();
        var b = { mode: mode, energy: Math.max(0, Math.min(10, energy)), art: worldArt(), actorId: actor ? actor.actorId() : 0,
            stressShown: scene._stressBar ? scene._stressBar.visible : true };
        if (mode === 'party' || mode === 'actor') {
            var win = w[mode];
            b.index = win.index();
            b.commands = (win._list || []).map(function (c, i) {
                var enabled = c.enabled && !(mode === 'actor' && win._actor && win._actor.isBattleCommandDisabled && win._actor.isBattleCommandDisabled(i));
                return { name: clean(c.name), enabled: !!enabled };
            });
        } else if (mode === 'target') {
            if (w.enemy && w.enemy.active) {
                b.targetKind = 'enemy';
                b.index = w.enemy.index();
                b.targets = (w.enemy._enemies || []).map(function (e) {
                    return { name: clean(e.name()), hp: e.mhp ? e.hp / e.mhp : 0, emotion: emotionOf(e) };
                });
            } else {
                b.targetKind = 'ally';
                b.index = w.ally ? w.ally.index() : -1;
                var mem = $gameParty.battleMembers();
                b.allyId = mem[b.index] ? mem[b.index].actorId() : 0;
            }
        } else if (mode === 'skill' || mode === 'item') {
            var lw = w[mode];
            b.index = lw.index();
            b.cols = lw.maxCols ? lw.maxCols() : 1;   // same grid as the game, so the D-pad matches
            b.kind = mode === 'item' ? lw._category : 'skills';
            b.list = (lw._data || []).map(function (it) {
                if (!it) return { name: '-----', enabled: false };
                var row = { id: it.id, name: clean(it.name), desc: clean(it.description), enabled: !!lw.isEnabled(it) };
                if (mode === 'skill') row.cost = actor ? actor.skillMpCost(it) : it.mpCost;
                else { row.count = $gameParty.numItems(it); row.icon = iconOf(it); }
                return row;
            });
        }
        return b;
    }

    var lastBattle = '';
    function pushBattle(force) {
        if (!N.companionBattle) return;
        try {
            var b = battleSnapshot();
            var json = JSON.stringify(b);
            if (force || json !== lastBattle) { lastBattle = json; N.companionBattle(json); }
        } catch (e) { }
    }
    setInterval(pushBattle, 50);

    // Don't draw the moved menus on the top screen while the companion shows them.
    var _Scene_Battle_update = Scene_Battle.prototype.update;
    Scene_Battle.prototype.update = function () {
        _Scene_Battle_update.call(this);
        var hide = companionConnected();
        [this._partyCommandWindow, this._actorCommandWindow, this._skillWindow, this._itemWindow, this._helpWindow, this._stressBar]
            .forEach(function (o) { if (o) o.renderable = !hide; });
        touchSelectEnemy(this);
    };

    // Top screen is a touchscreen too: tap an enemy to point at it, tap it again to confirm.
    function touchSelectEnemy(scene) {
        var win = scene._enemyWindow;
        if (!win || !win.active || !TouchInput.isTriggered() || !scene._spriteset) return;
        var x = TouchInput.x, y = TouchInput.y;
        var sprites = (scene._spriteset._enemySprites || []).slice().reverse(); // front-most first
        for (var i = 0; i < sprites.length; i++) {
            var sp = sprites[i], enemy = sp._battler;
            if (!enemy || !sp.visible) continue;
            var r = sp.getBounds();
            if (x < r.x || x > r.x + r.width || y < r.y || y > r.y + r.height) continue;
            var index = (win._enemies || []).indexOf(enemy);
            if (index < 0) return;
            if (index === win.index()) win.processOk();
            else { win.select(index); SoundManager.playCursor(); }
            return;
        }
    }

    function activeBattleWindow(w) {
        for (var k in w) if (w[k] && w[k].active) return k;
        return 'none';
    }

    function battleAction(a) {
        var scene = SceneManager._scene;
        if (!(scene instanceof Scene_Battle)) return;
        var w = battleWindows(scene);
        var before = activeBattleWindow(w);
        try { battleActionInner(a, w); }
        finally { N.log('[battle] ' + a.op + ' ' + (a.win || '') + ' ' + (a.index === undefined ? '' : a.index) + ': ' + before + ' -> ' + activeBattleWindow(w)); }
    }

    function battleActionInner(a, w) {
        if (a.op === 'cancel') {
            var order = ['enemy', 'ally', 'skill', 'item', 'actor', 'party'];
            for (var i = 0; i < order.length; i++) {
                var cw = w[order[i]];
                if (cw && cw.active && cw.isCancelEnabled && cw.isCancelEnabled()) { cw.processCancel(); return; }
            }
            return;
        }
        var win = w[a.win];
        if (a.win === 'ally' && typeof a.actorId === 'number') {
            a.index = $gameParty.battleMembers().map(function (m) { return m.actorId(); }).indexOf(a.actorId);
        }
        // Target windows are invisible/closed in OMORI (targets are picked on the sprites), so
        // for those only "active" matters.
        var targetWin = a.win === 'enemy' || a.win === 'ally';
        if (!win || !win.active || (!targetWin && !(win.isOpen && win.isOpen()))) return;
        if (typeof a.index === 'number' && a.index >= 0 && a.index < win.maxItems()) {
            if (win.index() !== a.index) { win.select(a.index); if (a.op === 'select') SoundManager.playCursor(); }
        }
        if (a.op === 'ok') win.processOk();
    }

    // Player position for the map: its own fast feed (20x a second while moving), so the map
    // keeps up without resending the whole menu state.
    var lastPos = '';
    function playerPos() {
        return {
            mapId: $gameMap.mapId(),
            x: +$gamePlayer._realX.toFixed(2), y: +$gamePlayer._realY.toFixed(2), d: $gamePlayer.direction(),
            followers: $gamePlayer.followers().visibleFollowers().map(function (f) { return [+f._realX.toFixed(2), +f._realY.toFixed(2)]; })
        };
    }
    function pushPos(force) {
        if (!N.companionPos || !window.$gamePlayer || !window.$gameMap || $gameMap.mapId() <= 0) return;
        try {
            var json = JSON.stringify(playerPos());
            if (force || json !== lastPos) { lastPos = json; N.companionPos(json); }
        } catch (e) { }
    }
    setInterval(pushPos, 50);

    // ------------------------------------------------------------------ map picture
    // When a room has been on screen for a moment, render its tile layers (no characters,
    // lighting or fog) to one picture in screen-sized chunks, and send it once per room.

    var mapCache = {};          // mapId -> payload json
    var sentMapId = 0;
    var mapStableSince = 0, mapStableId = 0;
    var MAX_MAP_PX = 1400;      // longest side of the picture we send

    function renderMapPicture() {
        var scene = SceneManager._scene;
        var ss = scene && scene._spriteset, tm = ss && ss._tilemap;
        var r = Graphics._renderer;
        if (!tm || !r || !r.extract) return null;
        var tw = $gameMap.tileWidth(), th = $gameMap.tileHeight();
        var mw = $gameMap.width() * tw, mh = $gameMap.height() * th;
        var W = Graphics.width, H = Graphics.height;
        var scale = Math.min(1, MAX_MAP_PX / Math.max(mw, mh));
        var out = document.createElement('canvas');
        out.width = Math.ceil(mw * scale); out.height = Math.ceil(mh * scale);
        var ctx = out.getContext('2d');
        ctx.imageSmoothingEnabled = scale < 1;

        // Hide everything on the tilemap that isn't a tile layer (characters, reflections...).
        var hidden = [];
        tm.children.forEach(function (c) {
            var isLayer = /TileLayer|Tilemap|ZLayer/.test(c.constructor.name);
            if (!isLayer && c.visible) { c.visible = false; hidden.push(c); }
        });
        var saveX = tm.origin.x, saveY = tm.origin.y;
        var rt = PIXI.RenderTexture.create(W, H);
        try {
            for (var y = 0; y < mh; y += H) {
                for (var x = 0; x < mw; x += W) {
                    tm.origin.x = x; tm.origin.y = y;
                    r.render(tm, rt, true);
                    var chunk = r.extract.canvas(rt);
                    ctx.drawImage(chunk, Math.floor(x * scale), Math.floor(y * scale), Math.ceil(W * scale), Math.ceil(H * scale));
                }
            }
        } finally {
            tm.origin.x = saveX; tm.origin.y = saveY;
            hidden.forEach(function (c) { c.visible = true; });
            rt.destroy(true);
        }
        return JSON.stringify({
            mapId: $gameMap.mapId(), cols: $gameMap.width(), rows: $gameMap.height(),
            image: out.toDataURL('image/webp', 0.85)
        });
    }

    function updateMapPicture() {
        var scene = SceneManager._scene;
        if (!scene || scene.constructor !== Scene_Map || !scene._spriteset || SceneManager.isSceneChanging()) { mapStableId = 0; return; }
        var id = $gameMap.mapId();
        if (id !== mapStableId) { mapStableId = id; mapStableSince = Date.now(); return; }
        if (id === sentMapId) return;
        if (mapCache[id]) { sentMapId = id; N.companionMap(mapCache[id]); return; }
        // Wait until the room has been up for a second so its tiles are loaded.
        if (Date.now() - mapStableSince < 1000 || !ImageManager.isReady()) return;
        try {
            var payload = renderMapPicture();
            if (payload) { mapCache[id] = payload; sentMapId = id; N.companionMap(payload); }
        } catch (e) {
            N.log('[companion] map picture failed: ' + e.message);
            sentMapId = id; // don't retry every tick
        }
    }
    if (N.companionMap) setInterval(updateMapPicture, 500);

    function push() {
        try {
            var state = snapshot();
            var json = JSON.stringify(state);
            if (json !== lastJson) {
                lastJson = json;
                N.companionState(json);
                if (state.imageKey !== undefined) keySent = true;
            }
        } catch (e) {
            // Mid scene change some objects aren't ready yet; try again next tick.
        }
    }
    setInterval(push, 250);

    function reply(id, ok, message) {
        try { N.companionResult(JSON.stringify({ id: id, ok: ok, message: message || '' })); } catch (e) { }
    }

    // Companion -> game actions.
    window.__dsCompanionAction = function (a) {
        if (!a || !a.type) return;
        if (a.type === 'resend') { lastJson = ''; keySent = false; sentMapId = 0; push(); pushPos(true); pushBattle(true); return; }
        if (a.type === 'hello') { companionSeen = Date.now(); battleOnBottom = a.battleBottom !== false; return; }
        if (a.type === 'screen') {
            // Widescreen <-> 4:3 (widescreen.js). Only while walking around: it reloads the
            // current scene, which must not happen mid-battle or mid-cutscene.
            if (!window.OmoriDS || !OmoriDS.wide) return reply(a.id, false, 'Widescreen is not available.');
            if (!canAct()) return reply(a.id, false, 'Change this while walking around.');
            var wide = !!a.wide;
            OmoriDS.wide.set(wide);
            reply(a.id, true, wide ? 'Widescreen' : 'Original 4:3');
            lastJson = ''; push();
            return;
        }
        if (a.type === 'battle') { companionSeen = Date.now(); battleAction(a); pushBattle(); return; }
        if (a.type === 'sound') {
            // Companion sounds use the game's own sound effects and volume settings.
            var sounds = { cursor: 'playCursor', ok: 'playOk', cancel: 'playCancel', buzzer: 'playBuzzer', equip: 'playEquip' };
            var fn = sounds[a.name];
            if (fn && SoundManager[fn]) SoundManager[fn]();
            return;
        }
        if (a.type === 'useItem') {
            if (!canAct()) return reply(a.id, false, "Can't use that right now.");
            var item = $dataItems[a.itemId];
            var target = $gameActors.actor(a.actorId);
            var user = $gameParty.leader();
            if (!item || !target || !user || !$gameParty.hasItem(item) || !DataManager.isConsumableItem(item)) {
                return reply(a.id, false, 'Not available.');
            }
            if (!$gameParty.members().contains(target)) return reply(a.id, false, 'Not in the party.');
            if (!user.canUse(item)) return reply(a.id, false, "Can't use that here.");
            var action = new Game_Action(user);
            action.setItemObject(item);
            if (!action.testApply(target)) return reply(a.id, false, 'It would have no effect.');
            action.apply(target);
            action.applyGlobal();
            user.useItem(item);
            playHealSound(item);
            reply(a.id, true, clean(item.name) + ' > ' + target.name());
            push();
            return;
        }

        // The rest change the party, so only while walking around (like opening the menu).
        if (!canAct()) return reply(a.id, false, "Can't do that right now.");
        var actor = $gameActors.actor(a.actorId);
        if (!actor || !$gameParty.members().contains(actor)) return reply(a.id, false, 'Not in the party.');

        if (a.type === 'equipSkill') {
            // Same as OMORI's skill menu: unequip the slot (re-learns it), then equip the new one.
            var slot = a.slot | 0;
            if (slot < 0 || slot > 3) return;
            if (actor.isEquipSkillSlotLocked && actor.isEquipSkillSlotLocked(slot)) { SoundManager.playBuzzer(); return reply(a.id, false, "That slot can't be changed."); }
            var skill = a.skillId ? $dataSkills[a.skillId] : null;
            if (skill && !actor.canEquipSkill(skill)) { SoundManager.playBuzzer(); return reply(a.id, false, "Can't equip that."); }
            if (skill && actor._skills.indexOf(skill.id) < 0 && actor.addedSkills().indexOf(skill.id) < 0) return reply(a.id, false, "Not learned.");
            SoundManager.playEquip();
            actor.unequipSkill(slot);
            if (skill) actor.equipSkill(slot, skill.id);
            reply(a.id, true, skill ? actor.name() + ' equipped ' + clean(skill.name) : 'Skill removed');
            push();
            return;
        }

        if (a.type === 'equipItem') {
            // Same as OMORI's equip menu: changeEquip(slot, item) with the menu's checks.
            var es = a.slot | 0;
            var etype = actor.equipSlots()[es];
            if (etype === undefined) return;
            if ((actor.isEquipTypeLocked && actor.isEquipTypeLocked(es + 1)) || !actor.isEquipChangeOk(es)) {
                SoundManager.playBuzzer(); return reply(a.id, false, "That can't be changed.");
            }
            var gear = null;
            if (a.itemId) {
                gear = es === 0 ? $dataWeapons[a.itemId] : $dataArmors[a.itemId];
                if (!gear || gear.etypeId !== etype || !actor.canEquip(gear) || !$gameParty.hasItem(gear)) {
                    SoundManager.playBuzzer(); return reply(a.id, false, "Can't equip that.");
                }
            }
            SoundManager.playEquip();
            actor.changeEquip(es, gear);
            reply(a.id, true, gear ? actor.name() + ' equipped ' + clean(gear.name) : 'Taken off');
            push();
            return;
        }

        if (a.type === 'useSkill') {
            // OMORI DS extra: healing skills outside battle (the game only allows them in battle).
            var sk = $dataSkills[a.skillId];
            if (!sk || (actor._equippedSkills || []).indexOf(sk.id) < 0 || !isFieldSkill(sk)) return reply(a.id, false, "Can't use that here.");
            if (!actor.canMove() || actor.isDead()) return reply(a.id, false, actor.name() + " can't do that now.");
            if (!actor.canPaySkillCost(sk)) { SoundManager.playBuzzer(); return reply(a.id, false, 'Not enough JUICE.'); }
            var members = $gameParty.members();
            var targets;
            switch (sk.scope) {
                case 7: case 9: targets = [$gameActors.actor(a.targetId)]; break;
                case 8: targets = members.filter(function (m) { return m.isAlive(); }); break;
                case 10: targets = members.filter(function (m) { return m.isDead(); }); break;
                default: targets = [actor];
            }
            targets = targets.filter(function (t) { return t && members.contains(t); });
            if (!targets.length) return reply(a.id, false, 'No one to use it on.');
            var useful, before, seq = !isEngineHeal(sk) && sequenceHeal(sk);
            if (seq) {
                useful = targets.filter(function (t) {
                    return t.isAlive() && ((seq.hp && t.hp < t.mhp) || (seq.mp && t.mp < t.mmp));
                });
                if (!useful.length) return reply(a.id, false, 'It would have no effect.');
                before = useful.map(function (t) { return t.hp; });
                useful.forEach(function (t) {
                    if (seq.hp) t.gainHp(Math.ceil(t.mhp * seq.hp));
                    if (seq.mp) t.gainMp(Math.ceil(t.mmp * seq.mp));
                });
            } else {
                var act = new Game_Action(actor);
                act.setSkill(sk.id);
                useful = targets.filter(function (t) { try { return act.testApply(t); } catch (e) { return false; } });
                if (!useful.length) return reply(a.id, false, 'It would have no effect.');
                before = useful.map(function (t) { return t.hp; });
                try {
                    useful.forEach(function (t) { act.apply(t); });
                } catch (e) {
                    N.log('[companion] useSkill failed: ' + e.message);
                    return reply(a.id, false, "That skill can't be used outside battle.");
                }
            }
            actor.paySkillCost(sk);
            playHealSound(sk);
            var gained = useful.map(function (t, i) { var d = t.hp - before[i]; return d > 0 ? t.name() + ' +' + d : null; }).filter(Boolean);
            reply(a.id, true, clean(sk.name) + (gained.length ? ': ' + gained.join(', ') : ''));
            push();
        }
    };
})();
