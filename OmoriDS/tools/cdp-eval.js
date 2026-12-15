// Evaluate JS in the game's WebView on the device via Chrome DevTools Protocol.
//   adb forward tcp:9222 localabstract:webview_devtools_remote_<pid>
//   node tools/cdp-eval.js "SceneManager._scene.constructor.name"
'use strict';
const expr = process.argv[2];
const port = process.env.CDP_PORT || 9222;
(async () => {
    const pages = await (await fetch(`http://127.0.0.1:${port}/json`)).json();
    const match = process.env.CDP_MATCH || 'www/index.html';
    const page = pages.find(p => p.url.includes(match)) || pages[0];
    const ws = new WebSocket(page.webSocketDebuggerUrl);
    await new Promise(r => ws.addEventListener('open', r));
    ws.send(JSON.stringify({ id: 1, method: 'Runtime.evaluate', params: { expression: expr, returnByValue: true, awaitPromise: true } }));
    ws.addEventListener('message', (m) => {
        const msg = JSON.parse(m.data);
        if (msg.id !== 1) return;
        const r = msg.result;
        if (r.exceptionDetails) console.log('EXCEPTION', JSON.stringify(r.exceptionDetails.exception?.description || r.exceptionDetails));
        else console.log(typeof r.result.value === 'string' ? r.result.value : JSON.stringify(r.result.value, null, 1));
        ws.close();
    });
})().catch(e => { console.error(e); process.exit(1); });
