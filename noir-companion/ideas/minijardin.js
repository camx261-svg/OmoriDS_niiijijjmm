const {chromium}=require('playwright');
// icons on a 48 grid; f = main colour, k = cut-out colour
const I={
inicio:(f,k)=>`<path d="M24 6L5 22a2 2 0 001.500 3.500H10V39a3 3 0 003 3h22a3 3 0 003-3V25.500h3.500A2 2 0 0043 22z" fill="${f}"/><path d="M24 36c-7-5-8-8-8-10.500a4.200 4.200 0 018-1.800 4.200 4.200 0 018 1.800C32 28 31 31 24 36z" fill="${k}"/>`,
vivo:(f,k)=>`<path d="M16 5l8 8 8-8" fill="none" stroke="${f}" stroke-width="3.500" stroke-linecap="round" stroke-linejoin="round"/><rect x="4" y="13" width="40" height="28" rx="7" fill="${f}"/><circle cx="24" cy="27" r="4" fill="${k}"/><path d="M16.500 20a10 10 0 000 14M31.500 20a10 10 0 010 14" fill="none" stroke="${k}" stroke-width="3" stroke-linecap="round"/>`,
pelis:(f,k)=>`<rect x="5" y="20" width="38" height="23" rx="4" fill="${f}"/><g transform="rotate(-13 6 19)"><rect x="5" y="9" width="38" height="9" rx="2.500" fill="${f}"/><path d="M12 9l5 9h5l-5-9zM24 9l5 9h5l-5-9z" fill="${k}"/></g><path d="M20 26v11l10-5.500z" fill="${k}"/>`,
series:(f,k)=>`<rect x="13" y="5" width="22" height="4" rx="2" fill="${f}" opacity=".5"/><rect x="9" y="11" width="30" height="4.500" rx="2.200" fill="${f}" opacity=".75"/><rect x="4" y="18" width="40" height="25" rx="5" fill="${f}"/><path d="M20 24v13l11-6.500z" fill="${k}"/>`,
deportes:(f,k)=>`<circle cx="24" cy="24" r="19" fill="${f}"/><path d="M24 15.500l8 5.800-3 9.400H19l-3-9.400z" fill="${k}"/><path d="M24 15.500V6M32 21.300l9-3M29 30.700l5.500 8M19 30.700l-5.500 8M16 21.300l-9-3" stroke="${k}" stroke-width="2.800"/>`,
anime:(f,k)=>`<path d="M5 5c5 1 9 4 12 7a24 24 0 0114 0c3-3 7-6 12-7 1 7 0 13-2 17 1 9-7 21-17 21S6 31 7 22C5 18 4 12 5 5z" fill="${f}"/><path d="M12 23c4-1 7 1 8 4-4 1-7-1-8-4zM36 23c-4-1-7 1-8 4 4 1 7-1 8-4z" fill="${k}"/><path d="M24 33l-2.500-2h5zM24 12l2.500 5-2.500 4-2.500-4z" fill="${k}"/><path d="M8 31l7 .5M40 31l-7 .5M10 35l6-1M38 35l-6-1" stroke="${k}" stroke-width="1.800" stroke-linecap="round"/>`,
infantil:(f,k)=>`<circle cx="11" cy="12" r="7" fill="${f}"/><circle cx="37" cy="12" r="7" fill="${f}"/><circle cx="24" cy="26" r="17.500" fill="${f}"/><circle cx="17.500" cy="23" r="2.400" fill="${k}"/><circle cx="30.500" cy="23" r="2.400" fill="${k}"/><ellipse cx="24" cy="32" rx="7" ry="5.500" fill="${k}"/><ellipse cx="24" cy="30.300" rx="2.600" ry="1.900" fill="${f}"/>`,
biblio:(f,k)=>`<path d="M12 4h24a4 4 0 014 4v34a2 2 0 01-3.200 1.600L24 34 11.200 43.600A2 2 0 018 42V8a4 4 0 014-4z" fill="${f}"/><path d="M24 10l2.700 5.600 6.100.8-4.500 4.200 1.100 6.100-5.400-3-5.400 3 1.100-6.100-4.500-4.200 6.100-.8z" fill="${k}"/>`,
buscar:(f,k)=>`<circle cx="20" cy="20" r="13" fill="none" stroke="${f}" stroke-width="5.500"/><path d="M30 30l11 11" stroke="${f}" stroke-width="7" stroke-linecap="round"/><path d="M13 19a7.500 7.500 0 015.500-6" fill="none" stroke="${f}" stroke-width="2.500" stroke-linecap="round"/>`,
back:f=>`<path d="M40 22H16L27 11l-3-3L8 24l16 16 3-3-11-11h24z" fill="${f}"/>`,mas:f=>`<circle cx="10" cy="24" r="4.500" fill="${f}"/><circle cx="24" cy="24" r="4.500" fill="${f}"/><circle cx="38" cy="24" r="4.500" fill="${f}"/>`};
const S=[['inicio','Inicio','#E50914','#ff5a4e'],['vivo','En Vivo','#e0305a','#ff7a90'],['pelis','Películas','#d9771a','#ffb052'],['series','Series','#7a45e0','#b48cff'],['deportes','Deportes','#1f9d57','#63dc92'],['anime','Anime','#d43f9c','#ff8fd0'],['infantil','Infantil','#c99a10','#ffd95c'],['biblio','Biblioteca','#2f72dd','#80b4ff'],['buscar','Buscar','#17929c','#5fdbe2']];
const by=Object.fromEntries(S.map(s=>[s[0],s]));
const ic=(n,x,y,s,f='#fff',k='#000')=>`<g transform="translate(${x-s/2} ${y-s/2}) scale(${s/48})">${I[n](f,k)}</g>`;
const T=(x,y,t,s=16,w=600,f='#fff',a='middle')=>`<text x="${x}" y="${y}" font-size="${s}" font-weight="${w}" fill="${f}" text-anchor="${a}">${t}</text>`;
const flower=(cx,cy,r,n,k,tn=0)=>{let s='';for(let i=0;i<=180;i++){const t=i/180*2*Math.PI,q=r*(1+k*Math.cos(n*t));s+=(i?'L':'M')+(cx+q*Math.sin(t+tn)).toFixed(1)+' '+(cy-q*Math.cos(t+tn)).toFixed(1)}return s+'Z'};
const defs=S.map(s=>`<linearGradient id="g${s[0]}" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="${s[3]}"/><stop offset="1" stop-color="${s[2]}"/></linearGradient><radialGradient id="r${s[0]}"><stop offset="0" stop-color="${s[2]}" stop-opacity=".55"/><stop offset="1" stop-color="${s[2]}" stop-opacity="0"/></radialGradient>`).join('');
const wrap=(b,bg)=>`<svg viewBox="0 0 620 540" width="620" height="540"><defs>${defs}</defs>${bg}${b}</svg>`;

// 48 grid, centred on 0,0; W ink, P paper
const KS='stroke="W" stroke-width="4" stroke-linecap="round" stroke-linejoin="round" fill="none"';
const G={
 popular:`<path fill="W" d="M0-21C4-12 14-8 14 5A14 14 0 0 1-14 5C-14-2-10-5-8-10-5-8-4-6-4-3 1-7 2-13 0-21z"/><path fill="P" d="M0 2c4 4 6 6 6 10a6 6 0 0 1-12 0c0-4 4-6 6-10z"/>`,
 nuevo:`<path fill="W" d="M0-21L5-6 21 0 5 6 0 21-5 6-21 0-5-6z"/><circle cx="16" cy="-15" r="4" fill="W"/><circle cx="-15" cy="15" r="3" fill="W"/>`,
 rollo:`<circle r="20" fill="W"/><circle r="4" fill="P"/>${[0,72,144,216,288].map(a=>`<circle cx="0" cy="-11.500" r="4.600" fill="P" transform="rotate(${a})"/>`).join('')}`,
 dragon:`<path fill="W" d="M-20 14L-6-14 3 1 8-7 21 14z"/><path fill="P" d="M-6-14L-11-4-6-7-2-3z"/><circle cx="12" cy="-15" r="5" fill="W"/>`,
 espadas:`<g ${KS}><path d="M-16-17L12 13M16-17L-12 13"/><path d="M5 17L17 5M-5 17L-17 5" /><path d="M13 14l5 5M-13 14l-5 5"/></g>`,
 torii:`<path fill="W" d="M-22-18Q0-12 22-18L20-10Q0-6-20-10z"/><path ${KS} stroke-width="5" d="M-12-9V20M12-9V20M-17 1H17"/>`,
 cartel:`<path fill="W" d="M-20-12H20V-4a5 5 0 0 0 0 10V14H-20V6a5 5 0 0 0 0-10z"/><path stroke="P" stroke-width="3" stroke-dasharray="4 4" d="M6-11V13"/><path fill="P" d="M-8-7l2 5 5 .4-4 3.500 1.300 5-4.300-3-4.300 3 1.300-5-4-3.500 5-.4z"/>`,
 risa:`<circle r="20" fill="W"/><path fill="P" d="M-12 2H12A12 12 0 0 1-12 2z"/><path d="M-12-5q4-6 8 0M4-5q4-6 8 0" stroke="P" stroke-width="3" fill="none" stroke-linecap="round"/>`,
 fantasma:`<path fill="W" d="M-16 20V-4a16 16 0 0 1 32 0V20l-5.300-5-5.300 5-5.400-5-5.300 5-5.400-5z"/><circle cx="-6" cy="-5" r="3.500" fill="P"/><circle cx="6" cy="-5" r="3.500" fill="P"/><ellipse cy="5" rx="3" ry="4" fill="P"/>`,
 cohete:`<path fill="W" d="M0-22C10-14 11-2 8 10H-8C-11-2-10-14 0-22z"/><path fill="W" d="M-10 0L-18 12-8 10zM10 0L18 12 8 10zM-4 13H4L0 22z"/><circle cy="-6" r="4.500" fill="P"/>`,
 amor:`<path fill="W" d="M0 18C-28 0-18-18-8-18-3-18 0-14 0-11 0-14 3-18 8-18 18-18 28 0 0 18z"/>`,
 globo:`<ellipse cy="-6" rx="13" ry="15" fill="W"/><path fill="W" d="M-4 9H4L0 5z"/><path ${KS} stroke-width="3" d="M0 9q6 5 0 12"/><path d="M-6-10q1-6 6-7" stroke="P" stroke-width="3" fill="none" stroke-linecap="round"/>`,
 lupa:`<path ${KS} stroke-width="5" d="M7 7L18 18"/><circle cx="-3" cy="-3" r="14" fill="W"/><path fill="P" d="M-3-11a6 6 0 0 1 3 11v3h-5v-6c4 0 4-4 2-4s-3 1-3 3h-4c0-4 3-7 7-7zM-5 5h5v4h-5z"/>`,
};
const gi=(k,x,y,s,w,p)=>`<g transform="translate(${x} ${y}) scale(${s/48})">${G[k].replaceAll('W',w).replaceAll('P',p)}</g>`;
const lines=(x,y,t,sz,col='#fff')=>t.split('|').map((l,i)=>T(x,y+i*(sz+3),l,sz,700,col)).join('');
const cats={anime:[['popular','Popular'],['nuevo','Recientes'],['espadas','Acción|y Shonen'],['torii','Japonés'],['dragon','Aventura|y Fantasía'],['rollo','Películas']],
 pelis:[['cartel','Estrenos'],['espadas','Acción'],['risa','Comedia'],['fantasma','Terror'],['cohete','Ciencia|Ficción'],['amor','Romance'],['globo','Familia'],['lupa','Crimen']]};
const bg=n=>`<rect width="620" height="540" fill="${by[n][2]}"/><rect width="620" height="540" fill="url(#shade)"/>`;
const back=`<circle cx="42" cy="42" r="30" fill="#0008" stroke="#fff6"/>${ic('back',42,42,26)}`;
function garden(n,on){const c=cats[n],m=by[n][2],k=c.length,cx=310,cy=268;let o=bg(n)+`<path d="${flower(cx,cy,300,6,.06,.3)}" fill="#ffffff12"/><path d="${flower(cx,cy,205,8,.05,.1)}" fill="#ffffff12"/>`;
 c.forEach(([g,t],i)=>{const a=i*2*Math.PI/k,x=cx+Math.sin(a)*(k>6?232:215),y=cy-Math.cos(a)*(k>6?192:176)-(k>6?6:4),hot=on===i,r=hot?62:k>6?46:54;
  o+=`<path d="${flower(x,y,r,[5,6,7,8][i%4],.08,i)}" fill="${hot?'#fff':'#00000059'}" stroke="#fff" stroke-opacity="${hot?1:.55}" stroke-width="2"/>${gi(g,x,y,r*(hot?1.050:1),hot?m:'#fff',hot?'#fff':'#5a1c44'.length&&(n=='pelis'?'#7a3f10':'#7d2560'))}`;
  o+=`<g style="paint-order:stroke" stroke="#0005" stroke-width="3">${lines(x,y+r+18,t,k>6?15:17)}</g>`});
 o+=`<path d="${flower(cx,cy,86,9,.06)}" fill="#fff"/>${ic(n,cx,cy-14,84,m,'#fff')}${T(cx,cy+52,by[n][1],20,800,m)}`;
 return o+back}
let l=bg('anime')+back+`${T(90,54,'Anime',34,800,'#fff','start')}`+`<path d="${flower(566,48,38,6,.08)}" fill="#ffffff2e"/>${ic('anime',566,48,48,'#fff',by.anime[2])}`;
cats.anime.forEach(([g,t],i)=>{const x=22+(i%2)*292,y=104+Math.floor(i/2)*142;l+=`<rect x="${x}" y="${y}" width="282" height="130" rx="32" fill="#0006" stroke="#fff6"/><path d="${flower(x+66,y+65,42,[5,6,7,8][i%4],.08,i)}" fill="#ffffff2e"/>${gi(g,x+66,y+65,46,'#fff','#7d2560')}${t.split('|').map((q,j,a)=>T(x+122,y+72+(j-(a.length-1)/2)*24,q,20,700,'#fff','start')).join('')}`});
const top=`<rect width="620" height="540" fill="#0b0b10"/><rect x="0" y="80" width="620" height="349" fill="#15151d"/>${T(24,122,'Acción y Shonen',24,800,'#fff','start')}${[...Array(10)].map((_,i)=>`<rect x="${24+(i%5)*116}" y="${142+Math.floor(i/5)*140}" width="106" height="130" rx="10" fill="${['#3a2350','#17434f','#5a2430','#1f3e63','#3f4a1e'][i*3%5]}"/>`).join('')}${T(310,470,'Pantalla de arriba: Noir, ya en esa categoría',17,500,'#aaa')}`;
const w2=x=>wrap(x,`<defs><linearGradient id="shade" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#000" stop-opacity=".42"/><stop offset="1" stop-color="#000" stop-opacity=".05"/></linearGradient></defs>`);
const cards=[['1 · Entras en Anime: mini jardín',w2(garden('anime'))],['2 · Tocas una: se enciende y Noir va directo',w2(garden('anime',2))],['3 · Películas, con sus 8 categorías',w2(garden('pelis'))],['4 · La otra opción: botones grandes en lista',w2(l)]];
const html=`<style>*{margin:0;box-sizing:border-box}body{width:1330px;background:#15151b;padding:30px;font-family:Roboto,"Noto Sans","DejaVu Sans",Arial,sans-serif;display:grid;grid-template-columns:620px 620px;gap:28px 30px}h2{color:#fff;font-size:24px;margin:0 0 12px 4px}.p{width:620px;height:540px;border-radius:22px;overflow:hidden}</style>${cards.map(([t,u])=>`<div><h2>${t}</h2><div class="p">${u}</div></div>`).join('')}`;
(async()=>{const br=await chromium.launch();const g=await br.newPage({viewport:{width:1330,height:1240},deviceScaleFactor:2});await g.setContent(html);await g.screenshot({path:'minijardin.png',fullPage:true});await br.close()})();
