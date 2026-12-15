/*
 * OMORI DS: minimal loader for OneLoader-style mods (www/mods/<id>/mod.json).
 * Runs after js/main.js, i.e. after all game plugins, like OneLoader's plugin injection.
 *
 * Here: "files.plugins" (new JS plugins, files or folders). Replacements of data, data_pluto,
 * text, assets and of the game's own plugins are prepared by the app (ModOverlay.kt) and
 * read in place of the game's files. Map patches and image deltas are not supported yet.
 * Disable a mod by setting its id to false in www/save/mods.json (same file OneLoader uses).
 */
(function () {
    'use strict';

    // Some mods were made on PC with OneLoader/GOMORI, whose options menu has a "Mods" tab
    // (Window_OmoMenuOptionsMods). Mods that edited the title screen there expect it to exist:
    // provide an empty one so their title screen still opens.
    if (typeof window.Window_OmoMenuOptionsMods === 'undefined' && typeof Window_Command === 'function') {
        var W = function () { this.initialize.apply(this, arguments); };
        W.prototype = Object.create(Window_Command.prototype);
        W.prototype.constructor = W;
        W.prototype.initialize = function () {
            Window_Command.prototype.initialize.call(this, 0, 0);
            this.deactivate();
            this.visible = false;
        };
        W.prototype.windowWidth = function () { return 400; };
        W.prototype.numVisibleRows = function () { return 1; };
        W.prototype.makeCommandList = function () { };
        window.Window_OmoMenuOptionsMods = W;
    }

    var fs = require('fs');
    var path = require('path');
    var base = path.dirname(process.mainModule.filename);
    var modsDir = base + '/mods';
    var log = function (m) { try { window.__dsNative.log('[mods] ' + m); } catch (e) { } };

    var enabled = {};
    try { enabled = JSON.parse(fs.readFileSync(base + '/save/mods.json', 'utf8')) || {}; } catch (e) { }

    var ids = [];
    try { ids = fs.readdirSync(modsDir); } catch (e) { return; }

    ids.forEach(function (dir) {
        var root = modsDir + '/' + dir;
        var manifest;
        try { manifest = JSON.parse(fs.readFileSync(root + '/mod.json', 'utf8')); } catch (e) { return; }
        var id = manifest.id || dir;
        if (id === 'oneloader' || enabled[id] === false) return;

        var files = manifest.files || {};
        // Entries can be single files or folders ("js/"): expand folders to their .js files.
        var plugins = [];
        (files.plugins || []).forEach(function (rel) {
            var full = root + '/' + String(rel).replace(/\/+$/, '');
            var st = null;
            try { st = fs.statSync(full); } catch (e) { }
            if (st && st.isDirectory()) {
                try {
                    fs.readdirSync(full).forEach(function (n) {
                        if (/\.js$/i.test(n)) plugins.push(String(rel).replace(/\/+$/, '') + '/' + n);
                    });
                } catch (e) { }
            } else plugins.push(rel);
        });
        // A plugin with the same name as one of the game's own replaces it: the app already
        // serves the mod's version in its place (ModOverlay.kt), so it must not run twice.
        // The game's plugin list ($plugins, from js/plugins.js) is the authority: if it already
        // loads a plugin by that name, injecting the mod's copy too would declare everything twice.
        var gameNames = {};
        try { (window.$plugins || []).forEach(function (p) { if (p && p.name) gameNames[String(p.name).toLowerCase()] = true; }); } catch (e) { }
        plugins = plugins.filter(function (rel) {
            var name = String(rel).split('/').pop();
            var baseName = name.replace(/\.js$/i, '').toLowerCase();
            if (gameNames[baseName] || fs.existsSync(base + '/js/plugins/' + name)) { log('replaced ' + id + ': ' + name); return false; }
            return true;
        });
        // The app has its own widescreen (widescreen.js). Another widescreen plugin on top of it
        // would shift everything twice, so those are skipped.
        plugins = plugins.filter(function (rel) {
            if (/widescreen/i.test(rel) || /widescreen/i.test(id)) { log('skipped ' + id + ': ' + rel + ' (the app has its own widescreen)'); return false; }
            return true;
        });
        plugins.forEach(function (rel) {
            var file = root + '/' + rel;
            try {
                var src = fs.readFileSync(file, 'utf8');
                var s = document.createElement('script');
                s.text = src + '\n//# sourceURL=mods/' + dir + '/' + rel;
                document.body.appendChild(s);
                log('loaded ' + id + ': ' + rel);
            } catch (e) {
                log('failed ' + id + ': ' + rel + ' (' + e.message + ')');
            }
        });
        // data, data_pluto, text and assets are applied by the app (ModOverlay.kt).
        ['files', 'maps'].forEach(function (k) {
            if (files[k] && files[k].length) log(id + ': "' + k + '" entries are not supported yet, skipped');
        });
        if (manifest.image_deltas && manifest.image_deltas.length) log(id + ': image deltas not supported yet, skipped');
    });
})();
