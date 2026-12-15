/*
 * OMORI DS: small game-side fixes, loaded after js/main.js (so after every plugin).
 */
(function () {
    'use strict';

    // Scaling: YEP_CoreEngine snaps the scale to 0.5/1/1.5/2/3 using CSS pixels. On Android a
    // CSS pixel is ~2.3 device pixels, so the Thor's 1920x1080 screen looks like 833x469 and the
    // game drops to 0.5x. Measure in device pixels instead: 1080p -> 2x (1280x960), the same as
    // OMORI fullscreen on a 1080p PC monitor, and every game pixel maps to whole screen pixels.
    // Real canvas size (widescreen.js runs some scenes at 640x480 inside a 960x540 canvas).
    function physW() { return window.OmoriDS && OmoriDS.wide ? OmoriDS.wide.physWidth() : Graphics._width; }
    function physH() { return window.OmoriDS && OmoriDS.wide ? OmoriDS.wide.physHeight() : Graphics._height; }

    var STEPS = [3, 2, 1.5, 1];
    Graphics._updateRealScale = function () {
        if (!this._stretchEnabled) { this._realScale = this._scale; return; }
        var dpr = window.devicePixelRatio || 1;
        var fit = Math.min(window.innerWidth * dpr / physW(), window.innerHeight * dpr / physH());
        var scale = 0.5;
        for (var i = 0; i < STEPS.length; i++) if (fit >= STEPS[i]) { scale = STEPS[i]; break; }
        this._realScale = scale / dpr;
    };

    // Pictures pinned to the map (OMORI BASE draws them at picture x/y minus the camera, e.g. the
    // curtains on Sweetheart's stage) are part of the scene: when our camera zoom is on (the
    // pictures layer is kept unzoomed), place them where the zoomed world puts that spot.
    var _Sprite_Picture_updatePosition = Sprite_Picture.prototype.updatePosition;
    Sprite_Picture.prototype.updatePosition = function () {
        _Sprite_Picture_updatePosition.call(this);
        var p = this.picture();
        if (!p || !p.isPinnedToMap || !p.isPinnedToMap()) return;
        var z = worldZoom(this);
        if (z) { this.x = this.x * z.s + z.x; this.y = this.y * z.s + z.y; }
    };
    var _Sprite_Picture_updateScale = Sprite_Picture.prototype.updateScale;
    Sprite_Picture.prototype.updateScale = function () {
        _Sprite_Picture_updateScale.call(this);
        var p = this.picture();
        var z = p && p.isPinnedToMap && p.isPinnedToMap() ? worldZoom(this) : null;
        if (z) { this.scale.x *= z.s; this.scale.y *= z.s; }
    };
    /** Our camera zoom on the map spriteset holding this picture, or null when it's off. */
    function worldZoom(sprite) {
        var container = sprite.parent, ss = container && container.parent;
        if (!container || !container._dsUnzoomed || !ss || ss.scale.x === 1) return null;
        return { s: ss.scale.x, x: ss.x, y: ss.y };
    }

    // Maps smaller than the screen (common in widescreen: many rooms are 20 tiles = 640px wide)
    // should be centered, as RPG Maker's setDisplayPos intends. Some events set the camera
    // themselves (scrolls, cutscenes), which can leave a small room stuck to the left edge.
    // Re-center every frame; it is cheap.
    var _Game_Map_update = Game_Map.prototype.update;
    Game_Map.prototype.update = function (sceneActive) {
        _Game_Map_update.call(this, sceneActive);
        if (!this.isLoopHorizontal()) {
            var ex = this.width() - this.screenTileX();
            if (ex < 0) this._displayX = this._parallaxX = ex / 2;
        }
        if (!this.isLoopVertical()) {
            var ey = this.height() - this.screenTileY();
            if (ey < 0) this._displayY = this._parallaxY = ey / 2;
        }
    };

    // Outside a small map's edges, show black instead of the parallax background
    // (in widescreen the parallax would otherwise fill the side bars).
    var _Spriteset_Map_createParallax = Spriteset_Map.prototype.createParallax;
    Spriteset_Map.prototype.createParallax = function () {
        _Spriteset_Map_createParallax.call(this);
        var black = new Bitmap(1, 1);
        black.fillAll('#000000');
        this._dsEdgeMasks = [];
        for (var i = 0; i < 4; i++) {
            var s = new Sprite(black);
            s.visible = false;
            this._dsEdgeMasks.push(s);
            this._baseSprite.addChild(s); // right after the parallax, below the tilemap
        }
    };

    var _Spriteset_Map_update = Spriteset_Map.prototype.update;
    Spriteset_Map.prototype.update = function () {
        _Spriteset_Map_update.call(this);
        var m = this._dsEdgeMasks;
        if (!m) return;
        var W = Graphics.width, H = Graphics.height;
        var tw = $gameMap.tileWidth(), th = $gameMap.tileHeight();
        // On-screen rectangle of the map itself.
        var left = Math.round(-$gameMap.displayX() * tw), top = Math.round(-$gameMap.displayY() * th);
        var right = left + $gameMap.width() * tw, bottom = top + $gameMap.height() * th;
        var hx = !$gameMap.isLoopHorizontal(), vy = !$gameMap.isLoopVertical();
        setRect(m[0], hx && left > 0, 0, 0, left, H);                // left bar
        setRect(m[1], hx && right < W, right, 0, W - right, H);      // right bar
        setRect(m[2], vy && top > 0, 0, 0, W, top);                  // top bar
        setRect(m[3], vy && bottom < H, 0, bottom, W, H - bottom);   // bottom bar
    };

    // Offset t for a zoomed axis so [lo, hi] (map edges, unzoomed screen coords) covers [0, size].
    function clampView(t, lo, hi, s, size) {
        if ((hi - lo) * s <= size) return (size - (lo + hi) * s) / 2;
        return Math.min(-lo * s, Math.max(size - hi * s, t));
    }

    function setRect(s, on, x, y, w, h) {
        s.visible = on && w > 0 && h > 0;
        if (!s.visible) return;
        s.x = x; s.y = y; s.scale.x = w; s.scale.y = h;
    }

    // Camera zoom (map only): R2 = closer, L2 = back out. 1x is the full (widescreen) view and the
    // furthest it goes. The world is zoomed inside the game's renderer around the player, so the
    // map edges never come into view and text boxes / menus stay at normal size.
    // Steps: 1.5x is exactly 3 screen pixels per game pixel at 1080p.
    var ZOOM_STEPS = [1, 1.25, 1.5];
    var zoomIndex = Math.max(0, Math.min(ZOOM_STEPS.length - 1, +(localStorage.getItem('omorids.zoom') || 0)));
    var zoomNow = ZOOM_STEPS[zoomIndex];
    var lastL2 = false, lastR2 = false;

    function pollZoomButtons() {
        var pad = window.__dsPad && window.__dsPad.state;
        if (!pad) return;
        var l2 = pad.buttons[6].pressed, r2 = pad.buttons[7].pressed;
        var step = 0;
        if (r2 && !lastR2) step = 1;
        if (l2 && !lastL2) step = -1;
        lastL2 = l2; lastR2 = r2;
        if (!step) return;
        var next = Math.max(0, Math.min(ZOOM_STEPS.length - 1, zoomIndex + step));
        if (next !== zoomIndex) {
            zoomIndex = next;
            localStorage.setItem('omorids.zoom', String(zoomIndex));
        }
    }

    function screenPicturesShowing() {
        var pics = $gameScreen._pictures;
        for (var i = 0; i < pics.length; i++) {
            var p = pics[i];
            if (p && p.name() && p.opacity() > 0 && !(p.isPinnedToMap && p.isPinnedToMap())) return true;
        }
        return false;
    }

    var _Spriteset_Map_updatePosition = Spriteset_Map.prototype.updatePosition;
    Spriteset_Map.prototype.updatePosition = function () {
        pollZoomButtons();
        // Screen pictures (spotlights, set pieces, CGs, cinematic bars...) are laid out for the
        // normal camera and can't line up with a zoomed one, so ease back to 1x while any is
        // showing; your zoom level comes back when they're gone. Map-pinned pictures zoom fine.
        var target = screenPicturesShowing() ? 1 : ZOOM_STEPS[zoomIndex];
        zoomNow += (target - zoomNow) * 0.2;
        if (Math.abs(target - zoomNow) < 0.002) zoomNow = target;

        // The game's own zoom (cutscenes) wins while it is active.
        if ($gameScreen.zoomScale() !== 1 || zoomNow === 1) {
            _Spriteset_Map_updatePosition.call(this);
            return;
        }
        var p = $gamePlayer, s = zoomNow;
        var W = Graphics.width, H = Graphics.height;
        var tw = $gameMap.tileWidth(), th = $gameMap.tileHeight();
        var ax = p.screenX();
        var ay = p.screenY() - th / 2;
        var tx = ax - ax * s, ty = ay - ay * s;
        // Keep the zoomed view inside the map (no black margin), or center a room that is
        // smaller than the zoomed view.
        var left = -$gameMap.displayX() * tw, top = -$gameMap.displayY() * th;
        var right = left + $gameMap.width() * tw, bottom = top + $gameMap.height() * th;
        if (!$gameMap.isLoopHorizontal()) tx = clampView(tx, left, right, s, W);
        if (!$gameMap.isLoopVertical()) ty = clampView(ty, top, bottom, s, H);
        this.scale.x = this.scale.y = s;
        this.x = Math.round(tx + $gameScreen.shake());
        this.y = Math.round(ty);
        // Only the world zooms: pictures (cutscene art, overlays the game draws on screen) and
        // the timer stay at normal size by undoing the zoom for them.
        unzoom(this._pictureContainer, this);
        unzoom(this._timerSprite, this);
    };

    function unzoom(child, parent) {
        if (!child) return;
        var s = parent.scale.x;
        child.scale.x = child.scale.y = 1 / s;
        child.x = -parent.x / s;
        child.y = -parent.y / s;
        child._dsUnzoomed = true;
    }

    // Put pictures/timer back when our zoom is off (game zoom or 1x).
    var _Spriteset_Map_updatePosition2 = Spriteset_Map.prototype.updatePosition;
    Spriteset_Map.prototype.updatePosition = function () {
        _Spriteset_Map_updatePosition2.call(this);
        if (this.scale.x === 1 || $gameScreen.zoomScale() !== 1) {
            [this._pictureContainer, this._timerSprite].forEach(function (c) {
                if (c && c._dsUnzoomed) { c.scale.x = c.scale.y = 1; c.x = 0; c.y = 0; c._dsUnzoomed = false; }
            });
        }
    };

    // Splash screens (OMOCAT logo, caution): the art is 640x480 on white. Fill the whole screen
    // white behind it so it looks full-screen instead of a white box on black.
    // (The splash scene class is private to its plugin, so match it by name when it starts.)
    var _onSceneStart = SceneManager.onSceneStart;
    SceneManager.onSceneStart = function () {
        _onSceneStart.call(this);
        var scene = this._scene;
        var splash = !!scene && scene.constructor.name === 'Scene_SplashScreens';
        document.body.style.backgroundColor = splash ? '#fff' : '#000';
        if (splash && !scene._dsWhite) {
            // The whole screen, also when the splash runs centred in widescreen.
            var white = new Sprite(new Bitmap(physW(), physH()));
            white.bitmap.fillAll('#ffffff');
            white.x = -scene.x; white.y = -scene.y;
            scene.addChildAt(white, 0);
            scene._dsWhite = white;
        }
    };

    // Center the canvas on whole device pixels. RPG Maker centers with CSS margins, and Android
    // rounds the viewport (833 CSS px for 832.5 real), which left a 1px black edge on the left
    // and top (visible on the white OMOCAT / caution / title screens).
    var _centerElement = Graphics._centerElement;
    Graphics._centerElement = function (el) {
        _centerElement.call(this, el);
        var dpr = window.devicePixelRatio || 1;
        var w = physW() * this._realScale, h = physH() * this._realScale;
        var left = Math.max(0, Math.floor((window.innerWidth * dpr - w * dpr) / 2)) / dpr;
        var top = Math.max(0, Math.floor((window.innerHeight * dpr - h * dpr) / 2)) / dpr;
        el.style.margin = '0';
        el.style.inset = 'auto';
        el.style.left = left + 'px';
        el.style.top = top + 'px';
    };

    // Cutscene videos (movies/*.webm): a <video> doesn't play reliably when streamed through the
    // app's file interception (it stalls at 0:00 and shows WebView's grey play-button poster).
    // Load the file fully first (max ~26 MB) and play it from memory; no default poster.
    var BLANK_POSTER = 'data:image/gif;base64,R0lGODlhAQABAIAAAAAAAP///yH5BAEAAAAALAAAAAABAAEAAAIBRAA7';
    var _createVideo = Graphics._createVideo;
    Graphics._createVideo = function () {
        _createVideo.call(this);
        if (this._video) this._video.setAttribute('poster', BLANK_POSTER);
    };
    var _playVideo = Graphics._playVideo;
    Graphics._playVideo = function (src) {
        var self = this;
        if (/^(blob|data):/.test(src)) return _playVideo.call(this, src);
        if (this._video) this._video.setAttribute('poster', BLANK_POSTER);
        this._videoLoading = true;
        fetch(src).then(function (r) {
            if (!r.ok) throw new Error('HTTP ' + r.status);
            return r.blob();
        }).then(function (blob) {
            if (self._dsVideoUrl) URL.revokeObjectURL(self._dsVideoUrl);
            self._dsVideoUrl = URL.createObjectURL(blob);
            _playVideo.call(self, self._dsVideoUrl);
        }).catch(function (e) {
            try { window.__dsNative.log('[video] ' + src + ': ' + e.message); } catch (x) { }
            _playVideo.call(self, src); // fall back to streaming
        });
    };

    // Pause when you leave the game (home, app switch, screen off). Android calls __dsAppPause
    // (GameActivity onPause/onResume). The game freezes (no updates, audio and video suspended);
    // when it comes back it shows PAUSED until you press A/B or tap. Very short interruptions
    // (the bottom-screen focus hand-off at startup) and the title screen resume by themselves.
    var pause = { on: false, since: 0, waiting: false, box: null };

    function setMedia(running) {
        try {
            var ctx = WebAudio._context;
            if (ctx) { if (running) ctx.resume(); else ctx.suspend(); }
            var v = Graphics._video;
            if (v) {
                if (!running) { if (!v.paused) { v.pause(); v._dsResume = true; } }
                else if (v._dsResume) { v._dsResume = false; v.play(); }
            }
        } catch (e) { }
    }

    function pauseBox(show) {
        if (!pause.box) {
            var b = document.createElement('div');
            b.style.cssText = 'position:fixed;inset:0;z-index:50;display:flex;align-items:center;justify-content:center;background:rgba(0,0,0,0.6);';
            b.innerHTML = '<div style="background:#000;border:3px solid #fff;color:#fff;font-family:GameFont,sans-serif;text-align:center;padding:14px 34px;">' +
                '<div style="font-size:34px;letter-spacing:4px;">PAUSED</div>' +
                '<div style="font-size:15px;margin-top:6px;color:#ccc;">PRESS A OR TAP TO CONTINUE</div></div>';
            document.body.appendChild(b);
            pause.box = b;
        }
        pause.box.style.display = show ? 'flex' : 'none';
    }

    function inGame() {
        var s = SceneManager._scene;
        return !!s && window.$gameMap && $gameMap.mapId() > 0 && s.constructor.name !== 'Scene_OmoriTitleScreen';
    }

    function resumeGame() {
        pause.on = false;
        pause.waiting = false;
        pauseBox(false);
        setMedia(true);
        SceneManager._currentTime = SceneManager._getTimeInMsWithoutMobileSafari ? SceneManager._getTimeInMsWithoutMobileSafari() : performance.now();
        Input.clear();
        TouchInput.clear();
    }

    window.__dsAppPause = function (paused) {
        if (paused) {
            if (pause.on) return;
            pause.on = true;
            pause.waiting = false;
            pause.since = Date.now();
            setMedia(false);
        } else if (pause.on && !pause.waiting) {
            if (Date.now() - pause.since < 1200 || !inGame()) { resumeGame(); return; }
            pause.waiting = true;
            pauseBox(true);
        }
    };

    var _updateMain = SceneManager.updateMain;
    SceneManager.updateMain = function () {
        if (!pause.on) return _updateMain.call(this);
        if (pause.waiting) {
            Input.update();
            TouchInput.update();
            if (Input.isTriggered('ok') || Input.isTriggered('cancel') || TouchInput.isTriggered()) {
                resumeGame();
                SoundManager.playOk();
            }
        }
        this.renderScene();
        this.requestUpdate();
    };

    var style = document.createElement('style');
    style.textContent = '#GameCanvas, #UpperCanvas, #GameVideo { image-rendering: pixelated; }';
    document.head.appendChild(style);
})();
