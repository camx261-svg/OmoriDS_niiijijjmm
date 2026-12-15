/*
 * OMORI DS widescreen: the whole game at 960x540 (16:9), exactly 2x on the Thor's 1920x1080.
 *
 * Our own rewrite of the behaviour of VykosX's "Omori Widescreen Mod" (which the app used
 * before; mods.js now skips that mod so the two never stack). Same approach: the game runs at
 * 960x540 everywhere, and the screens OMORI laid out for 640x480 get centred one by one:
 * title logo, main menu party, skill/equip, battle windows, name input, the black letter map,
 * and cutscene pictures (placed in the middle; full-screen overlays scaled to cover).
 *
 * On/off: localStorage 'omorids.wide' ('0' = 4:3), default on. OmoriDS.wide.set(on) switches
 * while walking around (bottom-screen settings).
 */
(function () {
    'use strict';

    var OW = 640, OH = 480;   // OMORI's own resolution
    var WW = 960, WH = 540;   // widescreen
    var OVERLAY_SCALE = 4;    // full-screen overlays (black_screen, lighting) scaled to cover
    var TRANSITION_SCALE = 150;

    var enabled = localStorage.getItem('omorids.wide') !== '0';

    /** Offset that centres a 640x480 layout on the current screen (0 in 4:3). */
    function dx() { return Math.round((Graphics.width - OW) / 2); }
    function dy() { return Math.round((Graphics.height - OH) / 2); }
    function on() { return Graphics.width > OW; }

    window.OmoriDS = window.OmoriDS || {};
    window.OmoriDS.wide = {
        get enabled() { return enabled; },
        physWidth: function () { return Graphics._width; },
        physHeight: function () { return Graphics._height; },
        dx: dx, dy: dy,
        set: setWide,
    };

    // ------------------------------------------------------------------ resolution

    function useResolution(w, h) {
        SceneManager._screenWidth = w; SceneManager._screenHeight = h;
        SceneManager._boxWidth = w; SceneManager._boxHeight = h;
        if (window.Yanfly && Yanfly.Param) { Yanfly.Param.ScreenWidth = w; Yanfly.Param.ScreenHeight = h; }
    }
    // Before SceneManager.run (main.js starts it on window load).
    if (enabled) useResolution(WW, WH);

    // The options menu's "screen resolution" resizes the PC window and resets the size the game
    // starts at; on the Thor there's no window, so keep ours.
    if (typeof Window_OmoMenuOptionsGeneral !== 'undefined') {
        var _processOption = Window_OmoMenuOptionsGeneral.prototype.processOptionCommand;
        Window_OmoMenuOptionsGeneral.prototype.processOptionCommand = function () {
            var w = SceneManager._screenWidth, h = SceneManager._screenHeight;
            var r = _processOption.apply(this, arguments);
            SceneManager._screenWidth = w; SceneManager._screenHeight = h;
            if (window.Yanfly && Yanfly.Param) { Yanfly.Param.ScreenWidth = w; Yanfly.Param.ScreenHeight = h; }
            return r;
        };
    }
    if (typeof Scene_OmoMenuOptions !== 'undefined') {
        var _createGoldWindow = Scene_OmoMenuOptions.prototype.createGoldWindow;
        Scene_OmoMenuOptions.prototype.createGoldWindow = function () {
            _createGoldWindow.apply(this, arguments);
            if (on() && this._goldWindow) this._goldWindow.y = 78;
        };
    }

    // ------------------------------------------------------------------ title screen

    if (typeof Scene_OmoriTitleScreen !== 'undefined') {
        var _createTitleSprites = Scene_OmoriTitleScreen.prototype.createTitleSprites;
        Scene_OmoriTitleScreen.prototype.createTitleSprites = function () {
            _createTitleSprites.apply(this, arguments);
            if (this._titleTextContainerSprite) this._titleTextContainerSprite.x += dx();   // the OMORI logo
        };
    }

    // ------------------------------------------------------------------ main menu, skill, equip

    if (typeof Window_OmoMainMenuPartyStatus !== 'undefined') {
        // Party faces: centred as a group.
        var placeParty = function (wins) {
            if (!on()) return;
            for (var i = 0; i < wins.length; i++) {
                var w = wins[i];
                w.x = 10 + i * w.width + dx() - 5 + 5 * i;
                w._originX = w.x;
            }
        };
        var _createStatusWindows = Window_OmoMainMenuPartyStatus.prototype.createStatusWindows;
        Window_OmoMainMenuPartyStatus.prototype.createStatusWindows = function () {
            _createStatusWindows.apply(this, arguments);
            placeParty(this._statusWindows);
        };
        var _sortStatusWindows = Window_OmoMainMenuPartyStatus.prototype.sortStatusWindows;
        Window_OmoMainMenuPartyStatus.prototype.sortStatusWindows = function (pos) {
            _sortStatusWindows.apply(this, arguments);
            if (pos === undefined || pos) placeParty(this._statusWindows);
        };
    }

    // Skill/equip: the chosen friend's face slides to the left edge. OMORI skips that for the
    // first friend (already there in 4:3); with the party centred, the first one has to move too.
    // Same function, with only that condition changed.
    function includeFirstMember(proto, name) {
        if (!proto || !proto[name]) return;
        var src = proto[name].toString();
        if (src.indexOf('if (index > 0)') < 0) return;
        var wideVersion;
        try { wideVersion = (0, eval)('(' + src.replace('if (index > 0)', 'if (index >= 0)') + ')'); } catch (e) { return; }
        var orig = proto[name];
        proto[name] = function () { return (on() ? wideVersion : orig).apply(this, arguments); };
    }
    if (typeof Scene_OmoMenuSkill !== 'undefined') includeFirstMember(Scene_OmoMenuSkill.prototype, 'showActorSkillEquipWindow');
    if (typeof Scene_OmoMenuEquip !== 'undefined') includeFirstMember(Scene_OmoMenuEquip.prototype, 'showActorEquipWindow');

    // Mari's quest list: its windows are laid out for 640 wide.
    if (typeof Scene_OmoriQuest !== 'undefined') {
        var _questCreate = Scene_OmoriQuest.prototype.create;
        Scene_OmoriQuest.prototype.create = function () {
            _questCreate.apply(this, arguments);
            var x = dx();
            if (!x) return;
            this.children.forEach(function (c) {
                if (/^Window_OmoriQuest/.test(c.constructor.name)) c.x += x;
            });
        };
    }

    // Photo album: the picture list sits over the wider photo area.
    if (typeof Scene_OmoriPhotoAlbum !== 'undefined') {
        var _albumList = Scene_OmoriPhotoAlbum.prototype.createAlbumPictureListWindow;
        Scene_OmoriPhotoAlbum.prototype.createAlbumPictureListWindow = function () {
            _albumList.apply(this, arguments);
            if (on() && this._albumPictureListWindow) this._albumPictureListWindow.opacity = 128;
        };
    }

    // ------------------------------------------------------------------ black letter map

    if (typeof Sprite_OmoBlackLetterMap !== 'undefined') {
        var _blmBackground = Sprite_OmoBlackLetterMap.prototype.createBackgroundSprite;
        Sprite_OmoBlackLetterMap.prototype.createBackgroundSprite = function () {
            _blmBackground.apply(this, arguments);
            if (this._backgroundSprite) { this._backgroundSprite.x += dx(); this._backgroundSprite.y += dy(); }
        };
        // The map pieces and area names are drawn for 640x480 once their images load; the
        // counter is created right after them, so centre them there.
        var _blmCounter = Sprite_OmoBlackLetterMap.prototype.createTextCounterSprite;
        Sprite_OmoBlackLetterMap.prototype.createTextCounterSprite = function () {
            [this._blackOverlay, this._nameWindowsContainer].forEach(function (s) {
                if (s && !s._dsCentred) { s.x += dx(); s.y += dy(); s._dsCentred = true; }
            });
            return _blmCounter.apply(this, arguments);
        };
    }

    // ------------------------------------------------------------------ battle

    // Battle windows built for 640 wide (all at x = 140): help/log, the command buttons, skill
    // and item lists, and the energy bar. The party faces stay in the screen corners.
    var BATTLE_CENTRED = ['Window_BattleLog', 'Window_OmoMenuHelp', 'Window_PartyCommand', 'Window_ActorCommand',
        'Window_BattleSkill', 'Window_BattleItem', 'Sprite_StressBar'];
    var _battleCreateAllWindows = Scene_Battle.prototype.createAllWindows;
    Scene_Battle.prototype.createAllWindows = function () {
        _battleCreateAllWindows.apply(this, arguments);
        var x = dx();
        if (!x) return;
        var shift = function (o) {
            if (o && !o._dsCentred && BATTLE_CENTRED.indexOf(o.constructor.name) >= 0) { o.x += x; o._dsCentred = true; }
        };
        this.children.forEach(shift);
        if (this._windowLayer) this._windowLayer.children.forEach(shift);
    };

    // The low-HP red glow is a 640x480 picture: stretch it over the whole screen.
    if (typeof Sprite_BattleLowHpOverlay !== 'undefined') {
        var _lowHpUpdate = Sprite_BattleLowHpOverlay.prototype.update;
        Sprite_BattleLowHpOverlay.prototype.update = function () {
            _lowHpUpdate.apply(this, arguments);
            if (this.bitmap && this.bitmap.isReady() && this.bitmap.width) {
                this.scale.x = Graphics.width / this.bitmap.width;
                this.scale.y = Graphics.height / this.bitmap.height;
            }
        };
    }

    // ------------------------------------------------------------------ name input

    if (Scene_Map.prototype.createNameInputWindows) {
        var _createNameInputWindows = Scene_Map.prototype.createNameInputWindows;
        Scene_Map.prototype.createNameInputWindows = function () {
            _createNameInputWindows.apply(this, arguments);
            var x = dx(), y = dy();
            if (this._nameInputNameWindow) { this._nameInputNameWindow.x += x; this._nameInputNameWindow.y += y; }
            if (this._nameInputLetterWindow) { this._nameInputLetterWindow.x += x; this._nameInputLetterWindow.y += y * 2; }
        };
    }

    // ------------------------------------------------------------------ pictures

    // Cutscene pictures are placed in 640x480 coordinates: centre them. A few need more:
    // full-screen overlays are scaled up to cover, battle transitions are stretched, mirrors
    // get a dark backdrop and a see-through textbox.
    var mirror = false;      // a mirror reflection is showing
    var eraseBehind = false; // a black backdrop was added under the last picture

    var _showPicture = Game_Screen.prototype.showPicture;
    var _movePicture = Game_Screen.prototype.movePicture;
    var _erasePicture = Game_Screen.prototype.erasePicture;

    Game_Screen.prototype.showPicture = function (id, name, origin, x, y, scaleX, scaleY, opacity, blendMode) {
        if (!on() || !name) return _showPicture.apply(this, arguments);
        var ox = dx(), oy = dy();
        if (name.indexOf('dw_mirror') >= 0) {
            _showPicture.call(this, id - 1, 'black_screen', origin, 0, 0, 100 * OVERLAY_SCALE, 100 * OVERLAY_SCALE, 192, blendMode);
            mirror = true;
        } else if (name.indexOf('FA_Living_Room') >= 0) {
            _showPicture.call(this, id - 1, 'black_screen', origin, 0, 0, 100 * OVERLAY_SCALE, 100 * OVERLAY_SCALE, 255, blendMode);
            eraseBehind = true;
        }
        if (name === 'looking_at_photos_2') {
            // Leftover pictures that are hidden off-screen in 4:3 would show at the sides.
            _erasePicture.call(this, 16);
            _showPicture.call(this, id, name, origin, x + ox, y + oy, scaleX, scaleY, opacity, blendMode);
            _erasePicture.call(this, 17);
        } else if (name === 'bt_general' || name === 'bt_slime') {
            _showPicture.call(this, id, name, origin, x, y * 2, TRANSITION_SCALE, 100, opacity, blendMode);
        } else if (name === 'black_screen' || name === 'lighting_overlay' || name === 'lighting_overlay2') {
            _showPicture.call(this, id, name, origin, 0, 0, scaleX * OVERLAY_SCALE, scaleY * OVERLAY_SCALE, opacity, blendMode);
        } else if (name.indexOf('dark_overlay') >= 0) {
            _showPicture.call(this, id, name, origin, 0, 0, scaleX, scaleY, opacity, blendMode);
        } else if (name === 'fa_outside_night') {
            // Not shown in widescreen (it doesn't fit the wider view).
        } else if (name === 'view_telescope') {
            _showPicture.call(this, id, name, 0, -(Graphics.width / 2), -(Graphics.height / 2), scaleX, scaleY, opacity, blendMode);
        } else {
            _showPicture.call(this, id, name, origin, x + ox, y + oy, scaleX, scaleY, opacity, blendMode);
        }
    };

    Game_Screen.prototype.movePicture = function (id, origin, x, y, scaleX, scaleY, opacity, blendMode, duration) {
        if (!on()) return _movePicture.apply(this, arguments);
        var ox = dx(), oy = dy();
        var pic = this.picture(id), name = pic ? pic.name() : '';
        if (id === 92) {
            // Running from battle.
            scaleX = Math.max(scaleX, TRANSITION_SCALE); scaleY = Math.max(scaleY, TRANSITION_SCALE);
            return _movePicture.call(this, id, origin, x + ox, y + oy, scaleX, scaleY, opacity, blendMode, duration);
        }
        if (id === 69 && (name === 'bt_general' || name === 'bt_slime')) {
            return _movePicture.call(this, id, origin, x, y * 2, TRANSITION_SCALE, 100, opacity, blendMode, duration);
        }
        if (name.indexOf('dark_overlay') >= 0) {
            return _movePicture.call(this, id, origin, x, y, scaleX, scaleY, opacity, blendMode, duration);
        }
        if (name === 'black_screen') {
            return _movePicture.call(this, id, origin, -Graphics.width + ox, -Graphics.height + oy,
                scaleX * OVERLAY_SCALE, scaleY * OVERLAY_SCALE, opacity, blendMode, duration);
        }
        return _movePicture.call(this, id, origin, x + ox, y + oy, scaleX, scaleY, opacity, blendMode, duration);
    };

    Game_Screen.prototype.erasePicture = function (id) {
        _erasePicture.apply(this, arguments);
        if (!on()) return;
        if (eraseBehind) { _erasePicture.call(this, id - 1); eraseBehind = false; }
        else if (mirror) { _erasePicture.call(this, id - 1); mirror = false; }
    };

    // Mirror conversations: the reflection is a 640x480 picture, so the textbox goes over it.
    var _setBackgroundType = Window_Message.prototype.setBackgroundType;
    Window_Message.prototype.setBackgroundType = function (type) {
        _setBackgroundType.apply(this, arguments);
        if (on() && mirror) {
            this.opacity = 120;
            this.x += dx();
            this.y -= dy() + 8;
        }
    };
    var _messageWidth = Window_Message.prototype.windowWidth;
    Window_Message.prototype.windowWidth = function () {
        return on() && mirror ? OW : _messageWidth.apply(this, arguments);
    };

    // Pictures pinned to the map (stage curtains, signs...) are in map coordinates: they
    // shouldn't get the centring offset that showPicture/movePicture add.
    var _picUpdatePosition = Sprite_Picture.prototype.updatePosition;
    Sprite_Picture.prototype.updatePosition = function () {
        _picUpdatePosition.apply(this, arguments);
        var p = this.picture();
        if (on() && p && p.isPinnedToMap && p.isPinnedToMap()) { this.x -= dx(); this.y -= dy(); }
    };

    // ------------------------------------------------------------------ switching

    /** Widescreen on/off while walking around. Reloads the current scene. */
    function setWide(v) {
        v = !!v;
        localStorage.setItem('omorids.wide', v ? '1' : '0');
        enabled = v;
        var w = v ? WW : OW, h = v ? WH : OH;
        if (Graphics.width === w && Graphics.height === h) return;
        useResolution(w, h);
        Graphics.width = w; Graphics.height = h;       // resizes the canvas
        Graphics.boxWidth = w; Graphics.boxHeight = h;
        var scene = SceneManager._scene;
        if (scene) SceneManager.goto(scene.constructor);
    }
})();
