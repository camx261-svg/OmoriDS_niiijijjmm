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
const bgd=(()=>{const P=(d,f)=>`<path d="${d}" fill="${f}"/>`,O=(x,y,r,f)=>`<circle cx="${x}" cy="${y}" r="${r}" fill="${f}"/>`,L=(d,c,w=3)=>`<path d="${d}" fill="none" stroke="${c}" stroke-width="${w}" stroke-linecap="round" stroke-linejoin="round"/>`,B=(x,y,w,h,r,f)=>`<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="${r}" fill="${f}"/>`,X=(x,y,s,t,f)=>`<text x="${x}" y="${y}" font-size="${s}" font-weight="900" text-anchor="middle" fill="${f}">${t}</text>`;
const star=(x,y,r,f)=>{let d='';for(let i=0;i<10;i++){const a=i*Math.PI/5,q=i%2?r*.42:r;d+=(i?'L':'M')+(x+q*Math.sin(a)).toFixed(1)+' '+(y-q*Math.cos(a)).toFixed(1)}return P(d+'z',f)};
const G={
anime:[
 (f,k)=>O(24,24,19,f)+star(17,18,5.500,k)+star(31,18,5.500,k)+star(17,31,5.500,k)+star(31,31,5.500,k), // esfera de cuatro estrellas
 (f,k)=>P('M12 26a12 14 0 0124 0z',f)+`<ellipse cx="24" cy="29" rx="22" ry="7" fill="${f}"/>`+P('M11.500 22h25v5h-25z',k), // sombrero de paja
 (f,k)=>L('M20 20L38 6',f,4)+[0,45,90,135].map(a=>`<path d="M17 13L20 31 14 31z" transform="rotate(${a} 17 31) translate(0 -1)" fill="${f}"/><path d="M17 49L20 31 14 31z" transform="rotate(${a} 17 31) translate(0 -1)" fill="${f}"/>`).join('')+O(17,31,10,f)+O(17,31,3.500,k)+B(35,2,10,6,3,f), // el mangual de Rem
 (f,k)=>P('M10 4h26a3 3 0 013 3v34a3 3 0 01-3 3H10z',f)+L('M15 5v38',k,2.500)+star(27,20,7,k)+L('M21 33h12',k,2.500), // la libreta
 (f,k)=>[0,72,144,216,288].map(a=>`<path d="M24 24C14 16 17 5 21 4l3 4 3-4c4 1 7 12-3 20z" transform="rotate(${a} 24 24)" fill="${f}"/>`).join('')+O(24,24,3.500,k), // cerezo
 (f,k)=>P('M24 5c4 0 6 3 8 7l11 21c3 6 0 10-6 10H11c-6 0-9-4-6-10l11-21c2-4 4-7 8-7z',f)+B(16,28,16,15,2,k), // onigiri
 (f,k)=>B(2,15,44,18,4,f)+L('M24 28a4 4 0 114-4c0 5-7 7-10 3M28 20l5-2-1 6',k,2.500)+O(8,24,1.800,k)+O(40,24,1.800,k), // banda ninja
 (f,k)=>O(24,24,19,f)+P('M5 22h38v4H5z',k)+O(24,24,7,k)+O(24,24,3.800,f)], // capturar
pelis:[
 (f,k)=>`<circle cx="24" cy="24" r="15" fill="none" stroke="${f}" stroke-width="7"/>`+L('M13 20c3-6 8-8 13-7',k,2), // el anillo
 (f,k)=>L('M5 18h4M39 18h4',f,3)+`<circle cx="14" cy="28" r="9" fill="none" stroke="${f}" stroke-width="4"/><circle cx="34" cy="28" r="9" fill="none" stroke="${f}" stroke-width="4"/>`+L('M23 27h2',f,4)+P('M26 2l-8 9h5l-3 8 9-10h-5z',f), // lentes y rayo
 (f,k)=>P('M8 32C14 26 18 10 34 5c-4 10 0 20 6 27z',f)+L('M3 38c5-5 8 3 14 0s8 3 14 0 9 3 14 0',f,4), // la aleta
 (f,k)=>P('M10 18h28l-4 27H14z',f)+P('M17 20h4l1 25h-4zM27 20h4l-1 25h-4z',k)+O(14,13,6,f)+O(24,9,7,f)+O(34,13,6,f), // palomitas
 (f,k)=>P('M22 3h4v10h-4z',f)+P('M7 17q17-9 34 0-3 12-17 27Q10 29 7 17z',f)+L('M10 21q14 6 28 0',k,2.500), // el trompo del sueño
 (f,k)=>`<g transform="rotate(45 24 24)">${B(21,-4,6,34,3,f)}${B(19.500,32,9,20,2.500,f)}${B(19.500,37,9,2.500,0,k)}${B(19.500,42,9,2.500,0,k)}</g>`, // el sable
 (f,k)=>P('M24 4c6-3 14 2 13 10s-7 14-13 14S12 22 11 14 18 1 24 4z',f)+L('M24 21c-6-1-7-9-1-10s8 6 4 8',k,2.500)+L('M24 28v17M24 38c5 0 9-3 10-7',f,3.500), // la rosa del padrino
 (f,k)=>P('M3 14h42v8c0 9-4 12-10 12s-8-3-9-8h-4c-1 5-3 8-9 8S3 31 3 22z',f)+P('M8 18h12v5c0 5-2 7-6 7s-6-2-6-7z',k)], // 3D
series:[
 (f,k)=>P('M6 14h30v18a10 10 0 01-10 10H16A10 10 0 016 32z',f)+`<path d="M36 19h3a6 6 0 010 13h-4" fill="none" stroke="${f}" stroke-width="4"/>`+L('M15 9c-3-3 3-4 0-7M26 9c-3-3 3-4 0-7',f,3), // el vaso de Winterfell
 (f,k)=>`<circle cx="24" cy="12" r="8" fill="none" stroke="${f}" stroke-width="4"/>`+L('M12 27L4 42h16z',f,4)+L('M29 27h15v15H29z',f,4), // círculo, triángulo, cuadrado
 (f,k)=>P('M19 4h10v13l12 22a4 4 0 01-4 6H11a4 4 0 01-4-6l12-22z',f)+B(16,3,16,4,2,f)+P('M16 29h16l5 10H11z',k)+O(22,34,2,f)+O(28,36,1.500,f), // el matraz
 (f,k)=>O(24,24,20,f)+[13,21,29,37].map(v=>L(`M${v-1} 8V40M8 ${v-1}H40`,k,2)).join(''), // waffle
 (f,k)=>P('M24 5C11 5 3 14 3 25c4-4 8-4 11 0 3-4 7-4 10 0 3-4 7-4 10 0 3-4 7-4 11 0C45 14 37 5 24 5z',f)+L('M24 24v15a4 4 0 008 0',f,3.500), // el paraguas
 (f,k)=>P('M24 2l5 6v24H19V8z',f)+B(11,32,26,5,2.500,f)+B(21,37,6,9,2,f)+L('M24 9v20',k,2), // la espada
 (f,k)=>B(14,3,20,42,6,f)+O(24,12,4,k)+[22,29,36].map(y=>O(20,y,1.900,k)+O(28,y,1.900,k)).join(''), // control
 (f,k)=>P('M4 10Q24 0 44 10L24 46z',f)+O(18,17,3.500,k)+O(29,16,3.500,k)+O(24,29,3.500,k)], // la pizza del techo
deportes:[
 (f,k)=>I.deportes(f,k),
 (f,k)=>P('M13 5h22v12c0 8-4 13-11 13S13 25 13 17z',f)+L('M12 9H5c0 8 4 12 9 12M36 9h7c0 8-4 12-9 12',f,3.500)+P('M21 29h6v7h-6z',f)+B(14,36,20,7,2,f), // copa
 (f,k)=>`<g transform="rotate(-12 18 26)">${B(8,8,20,30,3,f)}</g><g transform="rotate(12 32 26)">${B(21,9,20,30,3,k)}${B(23,11,16,26,2,f)}</g>`, // tarjetas
 (f,k)=>P('M3 14h26v6a14 14 0 11-26 6z',f)+O(16,28,6,k)+P('M29 14h15v7H29z',f)+L('M12 9L10 4M19 9V3M26 9l3-5',f,2.500), // silbato
 (f,k)=>O(24,16,13,f)+O(19,16,2.500,k)+O(29,16,2.500,k)+L('M13 24c0 8-4 8-9 8M18 28c0 9-3 12-8 15M24 29v15M30 28c0 9 3 12 8 15M35 24c0 8 4 8 9 8',f,4.500), // el pulpo Paul
 (f,k)=>P('M15 5l-13 8 5 10 5-3v24h24V20l5 3 5-10-13-8c-3 5-15 5-18 0z',f)+X(24,35,17,'9',k), // el 9 de Lewandowski
 (f,k)=>P('M24 44C8 32 3 24 3 16 3 5 18 3 24 13 30 3 45 5 45 16c0 8-5 16-21 28z',f)+L('M24 13l-5 8 8 5-5 8',k,3), // el corazón roto
 (f,k)=>P('M7 5h34a5 5 0 015 5v18a5 5 0 01-5 5H25L14 44V33H7a5 5 0 01-5-5V10a5 5 0 015-5z',f)+X(24,17,10,'¿Y SI',k)+X(24,28,10,'SÍ?',k)], // ¿y si sí?
infantil:[
 (f,k)=>P('M24 16C13 16 9 24 9 31s6 14 15 14 15-7 15-14-4-15-15-15z',f)+P('M24 17C20 12 15 9 12 9c3-2 7-1 9 1-1-4 0-7 3-10 3 3 4 6 3 10 2-2 6-3 9-1-3 0-8 3-12 8z',f)+O(17,28,3.200,k)+O(30,25,3.200,k)+P('M20 45V38a4 4 0 018 0v7z',k), // la piña
 (f,k)=>O(16,11,7,f)+O(32,11,7,f)+O(24,7,7,f)+O(24,16,7,f)+L('M18 18l6 12M30 18l-6 12M24 20v10',f,1.600)+P('M24 27l13 9H11zM14 35h20v11H14z',f)+B(21,38,6,8,1,k), // la casa con globos
 (f,k)=>P('M10 14h28c5 8 5 22 0 30H10c-5-8-5-22 0-30z',f)+B(8,5,32,7,3,f)+X(24,34,13,'MIEL',k), // la miel
 (f,k)=>star(24,25,22,f)+O(20,22,2.200,k)+O(28,22,2.200,k)+L('M19 28q5 5 10 0',k,2.200), // la estrella
 (f,k)=>P('M9 4c2 18 12 28 32 28 4 0 5 4 2 7C28 48 3 34 4 6c0-3 4-4 5-2z',f), // banana
 (f,k)=>P('M24 1c9 7 11 18 9 30H15C13 19 15 8 24 1z',f)+P('M14 21L5 33v7l10-6zM34 21l9 12v7l-10-6z',f)+O(24,17,4.500,k)+P('M19 34h10l-5 12z',f), // al infinito
 (f,k)=>P('M12 34C2 34 0 22 8 21c2 2 5 3 9 2-6-8 0-19 9-18s12 9 8 16c8 3 9 10 5 16-3 5-20 5-27-3z',f)+P('M34 10l11 3-10 4z',f)+O(28,12,2.300,k), // el patito
 (f,k)=>L('M20 28L7 45',f,5)+star(29,17,17,f)+L('M8 12l3 3M45 36l-3-3M42 3l-2 3',f,2.500)], // la varita
biblio:[
 (f,k)=>P('M24 10C17 5 9 5 3 7v32c7-2 14-1 21 4 7-5 14-6 21-4V7c-6-2-14-2-21 3z',f)+L('M24 12v28M9 15q6-1 10 2M9 23q6-1 10 2M39 15q-6-1-10 2M39 23q-6-1-10 2',k,2.300), // libro
 (f,k)=>`<circle cx="13" cy="26" r="9" fill="none" stroke="${f}" stroke-width="4"/><circle cx="35" cy="26" r="9" fill="none" stroke="${f}" stroke-width="4"/>`+L('M22 25q2-2 4 0M4 24L2 15M44 24l2-9',f,3.500), // los lentes
 (f,k)=>B(2,10,44,28,3,f)+O(14,26,5,k)+O(34,26,5,k)+B(19,23,10,6,1,k)+B(8,13.500,32,4,1,k), // VHS sin rebobinar
 (f,k)=>P('M9 3h30v5H9zM9 40h30v5H9zM12 9h24c0 9-9 11-9 15s9 6 9 15H12c0-9 9-11 9-15s-9-6-9-15z',f)+P('M17 14h14c-2 4-5 5-7 7-2-2-5-3-7-7zM16 38c1-5 6-6 8-8 2 2 7 3 8 8z',k), // luego
 (f,k)=>P('M7 4h29l8 8v28a4 4 0 01-4 4H7a3 3 0 01-3-3V7a3 3 0 013-3z',f)+B(13,5,19,12,1,k)+B(11,25,26,19,1,k)+B(25,7,4,8,0,f), // disquete
 (f,k)=>P('M7 4c6 3 28 3 34 0 3 14 3 40-17 42C4 44 4 18 7 4z',f)+O(16.500,18,6,k)+O(31.500,18,6,k)+O(16.500,18,2.500,f)+O(31.500,18,2.500,f)+P('M24 21l3 5-3 4-3-4z',k), // la lechuza
 (f,k)=>P('M18 22h12l4 24H14z',f)+P('M15 22q9-13 18 0z',f)+[20,110,200,290].map(a=>`<rect x="22" y="-2" width="6" height="19" rx="1" transform="rotate(${a} 24 19)" fill="${f}"/>`).join('')+O(24,19,3,k)+B(21,37,6,9,3,k), // el molino del Quijote
 (f,k)=>I.biblio(f,k)],
vivo:[
 (f,k)=>L('M16 3l8 9 8-9',f,3.500)+B(4,12,40,29,6,f)+B(8,16,25,21,4,k)+O(38.500,21,2.300,k)+O(38.500,29,2.300,k)+L('M12 41l-3 5M36 41l3 5',f,3.500),
 (f,k)=>P('M13 17a11 11 0 0122 0z',f)+`<ellipse cx="24" cy="21" rx="22" ry="7" fill="${f}"/>`+O(11,21,2,k)+O(24,23,2,k)+O(37,21,2,k)+`<path d="M15 29h18l8 17H7z" fill="${f}" opacity=".5"/>`, // ovni
 (f,k)=>`<g transform="rotate(35 24 24)">${B(20,20,8,28,3,f)}${O(24,11,11,f)}${L('M15 9h18M15 14h18M20 3v17M28 3v17',k,1.700)}</g>`, // micrófono
 (f,k)=>O(32,15,9,f)+L('M32 1v2M44 6l-2 2M46 16h-2M20 5l2 2',f,2.500)+`<path d="M12 41a9 9 0 010-18 12 12 0 0123 2 8 8 0 01-1 16z" fill="${f}" stroke="${k}" stroke-width="2.500"/>`, // el clima
 (f,k)=>P('M8 4l8-2 5 11-5 4c2 6 6 10 12 13l5-5 11 6-3 9c-3 5-10 4-16 1C14 35 6 25 4 13 4 9 5 6 8 4z',f)+L('M29 5c6 1 11 6 12 12M29 13c3 0 5 2 5 5',f,3), // ¡llame ya!
 (f,k)=>B(3,6,42,36,5,f)+[10,18,26,34].map((x,i)=>B(x-3,10,5,20+(i%2)*3,1,k)).join('')+B(7,35,34,3,1,k), // barras
 (f,k)=>P('M6 20h36v14a9 9 0 01-9 9H15a9 9 0 01-9-9z',f)+B(3,14,42,5,2.500,f)+B(20,8,8,5,2,f)+L('M1 26h4M43 26h4',f,4)+L('M15 5c-2-2 2-3 0-5M33 5c-2-2 2-3 0-5',f,2.300), // la olla
 (f,k)=>P('M9 3l4 10c7-5 15-5 22 0L39 3l3 14c4 12-4 28-18 28S2 29 6 17z',f)+P('M12 20l9 5c0 6-8 5-9-5zM36 20l-9 5c0 6 8 5 9-5z',k)+L('M17 35l3 3 4-3 4 3 3-3',k,2.300)]}; // el chupacabras
const TAU=2*Math.PI,sin=Math.sin,mod=(a,b)=>((a%b)+b)%b;
// staggered like polka dots; the pattern repeats every 8 columns / 8 rows so a loop closes exactly
const CX=112,CY=92;
const MOVE={anime:{d:[1,-2]},pelis:{row:1},series:{d:[0,2]},deportes:{d:[2,0]},infantil:{d:[-1,-2]},biblio:{d:[1,2]},vivo:{d:[-2,0]}};
function bgd(n,t){const[,, c,l]=by[n],A=G[n],M=MOVE[n];let o='';const dx=M.d?M.d[0]*CX*t:0,dy=M.d?M.d[1]*CY*t:0;
 for(let r=-3;r<9;r++)for(let q=-4;q<10;q++){
  const rs=M.row?(mod(r,2)?1:-1)*CX*t*1:0;
  const x=q*CX+(mod(r,2)?CX/2:0)+dx+rs+30,y=r*CY+dy+34;
  if(x<-60||x>680||y<-60||y>600)continue;
  const id=mod(q*3+r*5+Math.floor(r/2),8);const sw=sin(TAU*(t*3+q*.09+r*.13)),[a,b,w,s]=[7*sw,-2.500*sw*sw,20*sw,1];
  // the loop: a cell takes the drawing of its neighbour when the drift ends
  o+=`<g transform="translate(${x+a} ${y+b}) rotate(${w}) scale(${s*1.150}) translate(-24 -24)">${A[id]('#ffffff','url(#none)').replaceAll('url(#none)','VOID')}</g>`;
  o+=`<circle cx="${x+CX/2}" cy="${y}" r="4.500" fill="#fff"/>`}
 // cut-outs in a mask, so the holes show the real background
 return `<svg width="620" height="540" viewBox="0 0 620 540" style="display:block"><defs><linearGradient id="b" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="${c}"/><stop offset="1" stop-color="${c}"/></linearGradient><linearGradient id="sh" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#000" stop-opacity=".36"/><stop offset="1" stop-color="#000" stop-opacity="0"/></linearGradient><mask id="m" maskUnits="userSpaceOnUse" x="0" y="0" width="620" height="540"><rect width="620" height="540" fill="#000"/>${o.replaceAll('VOID','#000')}</mask></defs><rect width="620" height="540" fill="url(#b)"/><rect width="620" height="540" fill="url(#sh)"/><rect width="620" height="540" fill="${l}" opacity=".42" mask="url(#m)"/></svg>`}
return bgd})();const mixc=c=>"rgb("+[1,3,5].map(i=>Math.round(parseInt(c.slice(i,i+2),16)*.66)).join()+")";
// body without its old face; e: eyes; m: where the head comes apart
const C={
anime:{m:30,e:[[17,23],[31,23]],b:(f,k)=>`<path d="M5 5c5 1 9 4 12 7a24 24 0 0114 0c3-3 7-6 12-7 1 7 0 13-2 17 1 9-7 21-17 21S6 31 7 22C5 18 4 12 5 5z" fill="${f}"/><path d="M24 12l2.500 5-2.500 4-2.500-4z" fill="${k}"/><path d="M8 32l7 .5M40 32l-7 .5M10 36l6-1M38 36l-6-1" stroke="${k}" stroke-width="1.800" stroke-linecap="round"/>`},
pelis:{m:34,e:[[18,27],[30,27]],b:(f,k)=>`<rect x="5" y="20" width="38" height="23" rx="4" fill="${f}"/><g transform="rotate(-13 6 19)"><rect x="5" y="9" width="38" height="9" rx="2.500" fill="${f}"/><path d="M12 9l5 9h5l-5-9zM24 9l5 9h5l-5-9z" fill="${k}"/></g>`},
series:{m:33,e:[[18,26],[30,26]],b:(f,k)=>`<rect x="13" y="5" width="22" height="4" rx="2" fill="${f}" opacity=".5"/><rect x="9" y="11" width="30" height="4.500" rx="2.200" fill="${f}" opacity=".75"/><rect x="4" y="18" width="40" height="25" rx="5" fill="${f}"/>`},
deportes:{m:29,e:[[18.500,21],[29.500,21]],b:(f,k)=>`<clipPath id="bl"><circle cx="24" cy="24" r="19"/></clipPath><circle cx="24" cy="24" r="19" fill="${f}"/><g clip-path="url(#bl)" fill="${k}"><path d="M17 3h14l-3 9h-8zM3 14l7 5-2 9-7 2zM45 14l-7 5 2 9 7 2zM11 45l3-9 8 1 1 9zM37 45l-3-9-8 1-1 9z"/></g>`},
infantil:{m:32,e:[[17.500,22],[30.500,22]],b:(f,k)=>`<circle cx="11" cy="12" r="7" fill="${f}"/><circle cx="37" cy="12" r="7" fill="${f}"/><circle cx="11" cy="12" r="3.300" fill="${k}"/><circle cx="37" cy="12" r="3.300" fill="${k}"/><circle cx="24" cy="26" r="17.500" fill="${f}"/><ellipse cx="24" cy="32" rx="7.500" ry="6" fill="${k}" opacity=".35"/><ellipse cx="24" cy="28.800" rx="2.800" ry="1.900" fill="#0a0a0a"/>`},
biblio:{m:26,e:[[18.500,18],[29.500,18]],b:(f,k)=>`<path d="M12 4h24a4 4 0 014 4v34a2 2 0 01-3.200 1.600L24 34 11.200 43.600A2 2 0 018 42V8a4 4 0 014-4z" fill="${f}"/>`},
vivo:{m:32,e:[[18,25],[30,25]],b:(f,k)=>`<path d="M16 5l8 8 8-8" fill="none" stroke="${f}" stroke-width="3.500" stroke-linecap="round" stroke-linejoin="round"/><rect x="4" y="13" width="40" height="28" rx="7" fill="${f}"/>`}};

const cl=(x,a=0,b=1)=>Math.max(a,Math.min(b,x)), sin=Math.sin, PI=Math.PI, INK='#0a0a0a';
const line=(x1,y1,x2,y2,w=2)=>`<path d="M${x1} ${y1}L${x2} ${y2}" stroke="${INK}" stroke-width="${w}" stroke-linecap="round"/>`;
const eye=(x,y,rx=2.400,ry=3,dx=0,dy=0)=>`<ellipse cx="${x+dx}" cy="${y+dy}" rx="${rx}" ry="${ry}" fill="${INK}"/>`;
// half closed: the lid has the colour of the face
const lid=(x,y,k,dx=0)=>eye(x,y,2.500,3.100,dx)+`<rect x="${x-4}" y="${y-4}" width="8" height="${8*k-.4}" fill="#fff"/>`+line(x-3.300,y-4+8*k,x+3.300,y-4+8*k,1.300);
// each: how it moves (m, from the seconds and whether it talks) and its look (f)
const P={
anime:{n:'Michi',r:'la fan eufórica',txt:'¡¡ES EL MEJOR|CAPÍTULO DE|LA HISTORIA!!|(dice eso|de todos)',cps:26,
 m:(t,k)=>({up:k*(4+6*Math.abs(sin(t*21))),tilt:k*13*sin(t*13),x:k*1.300*sin(t*15),y:-Math.abs(sin(t*7.500))*(k?3.200:.6),rot:k*4*sin(t*7.500)}),
 f:([l,r],t)=>[l,r].map(([x,y])=>eye(x,y,3.300,4.100)+`<circle cx="${x-1.100}" cy="${y-1.600}" r="1.350" fill="#fff"/><circle cx="${x+1.200}" cy="${y+1.500}" r=".7" fill="#fff"/>`).join('')},
pelis:{n:'Don Claqueta',r:'el crítico insoportable',txt:'Correcta.|Le sobran|dos horas…|y los actores.',cps:11,
 m:(t,k)=>({up:k*3*Math.max(0,sin(t*7)),tilt:-6+k*3*sin(t*2.200),x:0,y:.3*sin(t*1.500),rot:3*sin(t*.9)}),
 f:([l,r],t)=>lid(...l,.5,-.6)+lid(...r,.36,-.6)+line(l[0]-3.500,l[1]-4.500,l[0]+3.500,l[1]-4.500,1.700)+`<path d="M${r[0]-3.500} ${r[1]-5.500}q3.500-3 7 0" stroke="${INK}" stroke-width="1.700" fill="none" stroke-linecap="round"/>`},
series:{n:'Maratón',r:'sin dormir desde el martes',txt:'Yo controlo.|Uno más y ya…|zzz…|¡¿QUIÉN MURIÓ?!',cps:13,
 m:(t,k,p)=>{const z=p>.48&&p<.72,j=p>=.72&&p<.95;return{up:z?1+sin(t*3):j?6+4*Math.abs(sin(t*20)):k*3.500*Math.max(0,sin(t*8)),tilt:z?12:j?-8+4*sin(t*22):4*sin(t*2),x:0,y:z?2.500+sin(t*3):j?-2.500:0,rot:z?9:j?-4:2*sin(t*1.300),z,j}},
 f:([l,r],t,q)=>(q.z?[l,r].map(([x,y])=>`<path d="M${x-3} ${y}q3 2.600 6 0" stroke="${INK}" stroke-width="1.500" fill="none" stroke-linecap="round"/>`).join(''):q.j?eye(...l,2,2)+eye(...r,2.900,3.600):lid(...l,.5)+lid(...r,.44))+[l,r].map(([x,y])=>`<path d="M${x-3} ${y+4.300}q3 1.700 6 0" stroke="#9a80c8" stroke-width="1.100" fill="none" stroke-linecap="round"/>`).join('')},
deportes:{n:'Golazo',r:'el enojón',txt:'¡¡PERO SI ERA|PENAL!!|¡¡ÁRBITRO,|CÓMPRATE|UNOS LENTES!!',cps:22,ang:1,
 m:(t,k)=>({up:k*(3+8*Math.abs(sin(t*17))),tilt:k*9*sin(t*11),x:k*.9*sin(t*60),y:k*.7*sin(t*47),rot:-4+k*5*sin(t*5.500)}),
 f:([l,r],t,q,k)=>eye(l[0]+.4,l[1]+.5,2.300,2.700)+eye(r[0]-.4,r[1]+.5,2.300,2.700)+line(l[0]-4,l[1]-5.500,l[0]+3.700,l[1]-1.500,2.600)+line(r[0]+4,r[1]-5.500,r[0]-3.700,r[1]-1.500,2.600)},
infantil:{n:'Osito Tito',r:'sonríe, pero por dentro no',txt:'¡Hola, amiguitos!|¿Quién quiere|cantar?|…otra vez.|Ayuda.',cps:15,
 m:(t,k,p)=>{const d=p>.62;return{up:d?k*1.800*Math.max(0,sin(t*6)):k*5.500*Math.abs(sin(t*9)),tilt:d?0:7*sin(t*4.500),x:d?.25*sin(t*50):0,y:d?1:-1.300*Math.abs(sin(t*4.500)),rot:d?0:5*sin(t*4.500),d}},
 f:([l,r],t,q)=>q.d?eye(...l,2,2)+eye(r[0],r[1],2,Math.floor(t*12)%3?2:.7)+line(l[0]-3,l[1]-4.600,l[0]+3,l[1]-5.900,1.400)+line(r[0]+3,r[1]-4.600,r[0]-3,r[1]-5.900,1.400):[l,r].map(([x,y])=>`<path d="M${x-3} ${y+1}q3-5 6 0" stroke="${INK}" stroke-width="2" fill="none" stroke-linecap="round"/>`).join('')},
biblio:{n:'Doña Pendiente',r:'la que te juzga',txt:'Ajá. Otra peli|“para luego”.|Llevas 83.|Yo no digo|nada.',cps:12,
 m:(t,k)=>({up:k*2.200*Math.max(0,sin(t*8)),tilt:0,x:0,y:0,rot:-3+4*sin(t*1.100)}),
 f:([l,r],t)=>{const d=1.500*sin(t*1.100+1);return lid(...l,.42,d)+lid(...r,.42,d)+[l,r].map(([x,y])=>`<circle cx="${x}" cy="${y+.4}" r="4.500" fill="none" stroke="${INK}" stroke-width="1.100"/>`).join('')+line(l[0]+4.500,l[1],r[0]-4.500,r[1],1.100)+line(l[0]-3.500,l[1]-6.500,l[0]+3,l[1]-5.600,1.500)+line(r[0]+3.500,r[1]-6.500,r[0]-3,r[1]-5.600,1.500)}},
vivo:{n:'Zapi',r:'cambia de canal a mitad de frase',txt:'ÚLTIMA HORA:|se escapó un…|¡kilo de tomate|y sofreímos!|¡¡GOOOL!!',cps:18,
 m:(t,k,p)=>{const c=p<.42?0:p<.80?1:2,g=Math.abs(p-.42)<.035||Math.abs(p-.80)<.035;return{up:k*[2.600*Math.abs(sin(t*12)),4*Math.abs(sin(t*8)),9][c],tilt:k*[0,8*sin(t*4),10*sin(t*16)][c],x:g?2.500*sin(t*90):0,y:c==2?-2*Math.abs(sin(t*10)):0,rot:c==1?5*sin(t*4):0,c,g}},
 f:([l,r],t,q)=>q.g?[l,r].map(([x,y])=>line(x-2.500,y-2.500,x+2.500,y+2.500,1.800)+line(x+2.500,y-2.500,x-2.500,y+2.500,1.800)).join(''):q.c==0?eye(...l)+eye(...r)+line(l[0]-3,l[1]-5.500,l[0]+3,l[1]-5.500,1.800)+line(r[0]-3,r[1]-5.500,r[0]+3,r[1]-5.500,1.800):q.c==1?[l,r].map(([x,y])=>`<path d="M${x-3} ${y+1}q3-5 6 0" stroke="${INK}" stroke-width="2" fill="none" stroke-linecap="round"/>`).join(''):eye(...l,3.200,3.900)+eye(...r,3.200,3.900)}};
const FPS=10,DUR=5.2;
function frame(D,t){const n=D.n,c=C[n],p={...P[n],txt:D.txt,cps:D.txt.replaceAll('|','').length/2.3},col=by[n][2],txt=p.txt,len=txt.replaceAll('|','').length,talkT=len/p.cps,q0=cl((t-.3)/talkT),shown=Math.floor(q0*len),k=t>.3&&q0<1?1:0;
 const q=p.m(t,k,q0),mv=D.body?D.body(t):{},s=405/48*(mv.s||1),x=478+(mv.x||0),y=398+(mv.y||0);
 // Golazo turns red as he goes on
 const heat=p.ang?.55*cl(t/2.500):0,face='#fff',mix=heat?`rgb(255,${Math.round(255-heat*150)},${Math.round(255-heat*165)})`:face;
 const half=(id,y0,y1,tr,extra='')=>`<g transform="${tr}"><clipPath id="${id}"><rect x="-10" y="${y0}" width="68" height="${y1-y0}"/></clipPath><g clip-path="url(#${id})">${c.b(mix,col)}${extra}</g>${id=='to'&&D.hat?D.hat(t):''}</g>`;
 const blink=n!='series'&&(t%2.700)<.09&&n!='deportes';
 let look=blink?c.e.map(([a,b])=>line(a-2.700,b,a+2.700,b,1.600)).join(''):p.f(c.e,t,q,k); if(heat)look=look.replaceAll('#fff',mix);
 let o=bgd(n,t/7.2)+`<g><rect width="360" height="80" fill="url(#tl)" style="filter:blur(7px)" transform="translate(-14 -8)" opacity=".93"/><linearGradient id="tl"><stop offset=".6" stop-color="${mixc(col)}"/><stop offset="1" stop-color="${mixc(col)}" stop-opacity="0"/></linearGradient></g><path d="${flower(478,398,262,by[n][1].length%4+5,.07,t*.15)}" fill="${by[n][3]}" opacity=".6"/>`+(D.back?D.back(t,by[n]):'');
 o+=`<g transform="translate(${x+q.x*s} ${y+q.y*s}) rotate(${-6+q.rot+(mv.r||0)}) scale(${s}) translate(-24 -24)">${half('bo',c.m,70,'')}${half('to',-14,c.m+.05,`translate(0 ${-q.up}) rotate(${q.tilt} 24 ${c.m})`,look)}</g>`;
 if(p.ang&&k)o+=[0,1].map(i=>{const v=(t*2.500+i*.5)%1;return`<g fill="#fff" opacity="${1-v}"><circle cx="${330-v*26+i*250}" cy="${250-v*50-i*50}" r="${10+v*16}"/></g>`}).join('');
 if(q.z)o+=[0,1,2].map(i=>{const v=(t*.8+i/3)%1;return T(330-v*20+i*12,250-v*60,'z',22+v*22,800,`rgba(255,255,255,${1-v})`)}).join('');
 o+=D.front?D.front(t,by[n]):'';let left=shown;const L=txt.split('|'),big=p.ang?27:25;const ls=L.map((l,i)=>{const z=l.slice(0,Math.max(0,left));left-=l.length;return T(46,130+i*31,z,big-(l.length>14?3:0),p.ang?800:700,'#1c1c22','start')}).join('');
 const bh=34+L.length*31,sh=p.ang&&k?2.500*sin(t*55):0;
 if(shown>0)o+=`<g transform="translate(${sh} 0)"><path d="M50 90H278a26 26 0 0 1 26 26V${90+bh-26}a26 26 0 0 1-26 26H250L292 ${90+bh+34} 205 ${90+bh}H50a26 26 0 0 1-26-26V116a26 26 0 0 1 26-26z" fill="#fff" stroke="${col}" stroke-width="7" stroke-linejoin="round" paint-order="stroke"/>${ls}</g>`;
 o+=`<circle cx="42" cy="42" r="30" fill="#0008" stroke="#fff6"/>${ic('back',42,42,26)}${T(90,54,by[n][1],34,800,'#fff','start')}`;
 o+=D.top?D.top(t,by[n]):'';return `<svg width="620" height="540" viewBox="0 0 620 540" style="display:block"><defs><linearGradient id="shade" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#000" stop-opacity=".38"/><stop offset="1" stop-color="#000" stop-opacity="0"/></linearGradient></defs>${o}</svg>`}

const clamp=cl,ease=v=>1-(1-v)**3,rn=i=>{const v=Math.sin(i*127.1+3)*43758.5453;return v-Math.floor(v)};
const drop=(t,t0,b,h=60)=>{const v=(t-t0)/.35;if(v<0)return'';const y=v<1?-h*(1-v*v):-3*Math.abs(sin((v-1)*4))*Math.exp(-(v-1)*2);return`<g transform="translate(0 ${y})">${b}</g>`};
const dark=(a,c='#000')=>`<rect width="620" height="540" fill="${c}" opacity="${a}"/>`;
const tx=(x,y,t,z,f,a='middle')=>`<text x="${x}" y="${y}" font-size="${z}" font-weight="900" fill="${f}" text-anchor="${a}">${t}</text>`;
const ball=(x,y,r,z=1)=>`<g transform="translate(${x} ${y}) rotate(${r}) scale(${z*1.400}) translate(-24 -24)">${I.deportes('#fff','#17452b')}</g>`;

const cos=Math.cos,TAU=2*PI;
let uid=0;
// a character alone: where, how big, how open, and its look
const who=(n,o)=>{const c=C[n],col=o.col||by[n][2],id='w'+(uid++),mix=o.mix||'#fff',m=c.m;
 const h=(k,y0,y1,tr,ex)=>`<g transform="${tr}"><clipPath id="${id+k}"><rect x="-10" y="${y0}" width="68" height="${y1-y0}"/></clipPath><g clip-path="url(#${id+k})">${c.b(mix,col)}${ex}</g>${k=='t'?o.hat||'':''}</g>`;
 return`<g transform="translate(${o.x} ${o.y}) rotate(${o.r||0}) scale(${o.s*(o.sx||1)} ${o.s*(o.sy||1)}) translate(-24 -24)">${h('b',m,70,'','')}${h('t',-20,m+.05,`translate(0 ${-(o.up||0)}) rotate(${o.tilt||0} 24 ${m})`,(o.look||'').replaceAll('#fff',mix))}</g>`};
const finger=(x,y,down)=>`<circle cx="${x}" cy="${y}" r="${down?21:27}" fill="#fff" fill-opacity="${down?.6:.3}" stroke="#fff" stroke-width="4"/>`+(down?`<circle cx="${x}" cy="${y}" r="38" fill="none" stroke="#fff" stroke-width="3" opacity=".6"/>`:'');
const home=`<circle cx="578" cy="42" r="28" fill="#0008" stroke="#fff6"/>${ic('inicio',578,41,28,'#fff','#444')}`;
const say=(x,y,l,z=22,tx_=0,c='#1c1c22')=>{const w=Math.max(...l.map(q=>q.length))*z*.64+34,h=l.length*z*1.25+22;return`<g transform="translate(${x} ${y})"><rect x="${-w/2}" y="${-h/2}" width="${w}" height="${h}" rx="20" fill="#fff"/><path d="M${tx_-12} ${h/2-2}h26l${tx_>0?10:-24} 26z" fill="#fff"/>${l.map((q,i)=>T(0,-h/2+z*1.250*(i+1)+4,q,z,800,c)).join('')}</g>`};
const tag=(x,y,a,b)=>`<g transform="translate(${x} ${y})"><rect x="-88" y="-42" width="176" height="84" rx="22" fill="#000" fill-opacity=".72"/>${T(0,8,a,42,900)}${T(0,30,b,15,700,'#fffc')}</g>`;
const lerp=(pts,t)=>{for(let i=1;i<pts.length;i++)if(t<=pts[i][0]){const [a,x,y]=pts[i-1],[b,X,Y]=pts[i],u=(t-a)/(b-a),e=u*u*(3-2*u);return[x+(X-x)*e,y+(Y-y)*e]}const p=pts[pts.length-1];return[p[1],p[2]]};
const happy=e=>e.map(([x,y])=>`<path d="M${x-3} ${y+1}q3-5 6 0" stroke="${INK}" stroke-width="2" fill="none" stroke-linecap="round"/>`).join('');
const shutE=e=>e.map(([x,y])=>`<path d="M${x-3} ${y}q3 2.600 6 0" stroke="${INK}" stroke-width="1.600" fill="none" stroke-linecap="round"/>`).join('');
const angry=([l,r])=>eye(l[0]+.4,l[1]+.5,2.300,2.700)+eye(r[0]-.4,r[1]+.5,2.300,2.700)+line(l[0]-4,l[1]-5.500,l[0]+3.700,l[1]-1.500,2.400)+line(r[0]+4,r[1]-5.500,r[0]-3.700,r[1]-1.500,2.400);
const heart=(x,y,z,o=1)=>`<path transform="translate(${x} ${y}) scale(${z})" d="M0 9C-14-1-9-12 0-5 9-12 14-1 0 9z" fill="#ff5a8a" opacity="${o}"/>`;
const corn=(x,y,r=0,z=1)=>`<g transform="translate(${x} ${y}) rotate(${r}) scale(${z})"><g fill="#fff6d8"><circle cx="-9" cy="2" r="11"/><circle cx="8" cy="-6" r="12"/><circle cx="6" cy="9" r="10"/><circle cx="-5" cy="-10" r="9"/></g><circle cx="1" r="5" fill="#f5b53a"/></g>`;
const grad=(a,b)=>`<linearGradient id="gg" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="${a}"/><stop offset="1" stop-color="${b}"/></linearGradient><rect width="620" height="540" fill="url(#gg)"/>`;
const GAME=[
function(t){ // Michi
 let o=grad('#3d1256','#d24a94')+`<circle cx="455" cy="130" r="112" fill="#ffe9c9" opacity=".16"/><circle cx="455" cy="130" r="84" fill="#ffe9c9"/>`;
 for(let i=0;i<18;i++)o+=`<circle cx="${rn(i)*600}" cy="${rn(i+40)*230+10}" r="${1.500+rn(i+9)*2}" fill="#fff" opacity="${.4+.35*sin(t*4+i)}"/>`;
 o+=`<path d="M0 410Q160 340 330 400T620 370V540H0z" fill="#4d1240"/><g transform="translate(95 372)" fill="#d8354f"><path d="M-95-120Q0-95 95-120L88-92Q0-72-88-92z"/><path d="M-70-88H-54V60H-70zM54-88H70V60H54zM-82-52H82V-38H-82z"/></g><path d="M0 486Q200 440 400 474T620 462V540H0z" fill="#2b0826"/>`;
 const f=lerp([[0,120,170],[.7,520,230],[1.400,130,430],[2,290,170],[2.300,400,180],[2.600,290,182],[2.900,400,178],[3.200,290,182],[3.500,400,178],[3.800,330,180],[4.200,330,180],[4.500,120,120]],t);
 const pet=t>2&&t<3.8,mad=t>=3.8,e=C.anime.e,dx=clamp((f[0]-345)/200,-1,1),dy=clamp((f[1]-320)/200,-1,1);
 const tail=(mad?30:14)*sin(t*(mad?14:4));
 o+=`<path d="M430 500q${90+tail}-6 ${74+tail}-96" stroke="#fff" stroke-width="24" stroke-linecap="round" fill="none"/><path fill="#fff" d="M255 540C255 400 300 380 345 380S435 400 435 540z"/>`;
 const look=mad?angry(e):pet?happy(e)+`<ellipse cx="12.500" cy="28" rx="3" ry="1.500" fill="#ff9ac0"/><ellipse cx="35.500" cy="28" rx="3" ry="1.500" fill="#ff9ac0"/>`:e.map(([x,y])=>eye(x+dx*1.300,y+dy,3.300,4.100)+O2(x+dx*2-1.100,y+dy*1.500-1.600,1.350)).join('');
 o+=who('anime',{x:345,y:300+(pet?2*sin(t*40):0),s:6.300,r:(pet?6*sin(t*9):mad?0:12*dx),up:mad?3+2*sin(t*30):0,col:'#8a2468',look});
 for(let i=0;i<18;i++){const p=(t*.13+rn(i))%1;o+=`<path transform="translate(${rn(i+70)*760-40-p*190} ${p*620-40}) rotate(${t*90+i*50}) scale(${.8+rn(i+5)*.7})" fill="${i%3?'#ffc1dd':'#ff8fbd'}" d="M0-10C9-9 9 5 0 11-9 5-9-9 0-10z"/>`}
 if(pet)for(let i=0;i<4;i++){const u=(t*.9+i/4)%1;o+=heart(250+i*62+10*sin(t*5+i),190-u*120,1.500+i%2*.6,1-u)}
 if(pet)o+=T(110,150,'purrr…',38,800,'#ffd6e8');
 if(mad&&t<4.500)o+=[0,1,2,3].map(i=>`<path d="M${200+i*46} ${110}q30 90-26 210" stroke="#fff" stroke-width="${11-2*Math.abs(i-1.500)}" stroke-linecap="round" fill="none" stroke-dasharray="230" stroke-dashoffset="${230*(1-clamp((t-3.800)/.2))}"/>`).join('');
 if(mad)o+=say(140,90,['¡¡YA!!','¡Era UNA caricia!'],20,60);
 return o+(t<4.600?finger(f[0],f[1],pet):'')},
function(t){ // Don Claqueta
 let o=grad('#3a1707','#b45c12')+`<path d="M620 40L40 90V360L620 90z" fill="#ffe7b0" opacity="${.2+.03*sin(t*40)}"/>`;
 const taps=[1,2,3],hits=taps.filter(a=>t>=a).length;
 o+=who('pelis',{x:455,y:330,s:7,r:3*sin(t*.9),col:'#b45c12',up:t>3.600&&t<4.300?2.500*Math.abs(sin(t*9)):0,look:P.pelis.f(C.pelis.e,t)});
 // what stays on him
 const pile=[[380,235],[420,222],[462,212],[505,196],[540,186],[400,205],[442,192],[486,180],[520,168],[430,170],[470,158],[498,146]];
 pile.forEach(([x,y],i)=>{if(i<hits*4&&t>taps[Math.floor(i/4)]+.75)o+=corn(x,y,i*50,1.150)});
 taps.forEach((a,k)=>{const u=t-a;if(u<0||u>1.500)return;for(let i=0;i<26;i++){const vx=(rn(i+k*31)-.32)*620,vy=-520-rn(i*7+k*17+100)*440;const x=165+vx*u,y=310+vy*u+900*u*u;if(i<4&&u>.75)continue;o+=corn(x,y,u*600*(i%2?1:-1),.8+rn(i)*.6)}});
 const near=taps.map(a=>t-a).filter(u=>u>=0&&u<.25)[0],sq=near===undefined?1+.015*sin(t*12):.82+near*.7;
 for(let i=0;i<8;i++)o+=corn(92+i*21,322-(i%2)*10+(1-sq)*220,i*40,1.150);
 o+=`<g transform="translate(165 540) scale(${2-sq} ${sq}) translate(-165 -540)"><path d="M66 325H264L240 545H90z" fill="#fff"/>${[0,2,4].map(i=>`<path d="M${66+i*39.600} 325h39.600L${90+(i+1)*30} 545h-30z" fill="#d8262f"/>`).join('')}</g>`;
 if(t>3.600)o+=say(330,100,['Encantador.'],25,60);
 const f=lerp([[0,300,470],[.9,170,400],[4,170,400],[5,250,480]],t);
 return o+tag(100,76,hits*26,'PALOMITAS')+finger(f[0],f[1],near!==undefined)},
function(t){ // Golazo
 let o=grad('#0b5a35','#2fae6d')+`<path d="M0 410H620V540H0z" fill="#0f6b38"/>`;
 for(let r=0;r<4;r++)for(let i=0;i<16;i++){const w=Math.max(0,sin(TAU*(t*.6-i/16)))**3;o+=`<circle cx="${20+i*40+(r%2)*18}" cy="${255+r*34-w*22}" r="15" fill="${['#ffffff','#ffd95c','#8ff0b5','#0c5a30'][(i*7+r*3)%4]}" opacity="${.35+r*.1}"/>`}
 o+=`<rect y="386" width="620" height="26" fill="#0a4a27"/>`;
 const T0=[.4,1.200,2,2.800,3.600],X=[310,390,250,350,300],n=T0.filter(a=>t>=a).length;let x,y,r=0,fall=t>=4.300;
 if(n==0){const u=t/.4;x=310;y=150+230*u*u}else{const a=T0[n-1],b=n<5?.8:.700,u=clamp((t-a)/b),x0=X[n-1],x1=n<5?X[n]:300;x=x0+(x1-x0)*u;y=n<5?380-4*230*u*(1-u):380-4*180*u*(1-u)+45*u;r=u*360*(n%2?1:-1)}
 if(fall){y=425;x=300;r=0}
 const h=clamp((425-y)/300);o+=`<ellipse cx="${x}" cy="505" rx="${88-40*h}" ry="${14-6*h}" opacity="${.45-.25*h}"/>`;
 const last=n?t-T0[n-1]:9,sq=last<.12?.84:1,heat=fall?1:0,mix=heat?'rgb(255,120,105)':`rgb(255,${255-n*9},${255-n*10})`;
 o+=who('deportes',{x:x+(fall?3*sin(t*70):0),y,s:4.300,r,sx:2-sq,sy:sq,col:'#17452b',mix,up:fall?3+6*Math.abs(sin(t*17)):last<.25?5:0,tilt:fall?9*sin(t*12):0,look:fall||n>2?angry(C.deportes.e):C.deportes.e.map(e=>eye(...e,2.600,3.400)).join('')});
 if(last<.35&&!fall)o+=T(x+120,y-50,['¡TOMA!','¡OTRA!','¡AY!','¡MÁS!','¡UY!'][n-1],34,900,'#ffe14a');
 if(fall)o+=say(300,215,['¡¡PÉGAME BIEN!!'],27,0,'#c4161f');
 const nx=n<5?X[Math.min(n,4)]:300,ft=n&&last<.15;return o+tag(100,76,fall?'5':n,fall?'¡SE CAYÓ!':'TOQUES')+(fall?'':finger(ft?X[n-1]:nx+20,ft?450:470,ft))},
function(t){ // Zapi
 let o=grad('#7c1636','#ea4a72');for(let i=0;i<4;i++){const p=(t*.35+i/4)%1;o+=`<circle cx="285" cy="110" r="${40+p*380}" fill="none" stroke="#fff" stroke-width="${7*(1-p)+1}" opacity="${.32*(1-p)}"/>`}
 const seg=1.250,ch=Math.min(3,Math.floor(t/seg)),q=t-ch*seg,st=ch>0&&q<.22,e=C.vivo.e,col=['#2f72dd','#e8932a','#1f9d57','#7a45e0'][ch];
 const hats=[`<path d="M21 40l3-3 3 3-1.500 2 2.500 9-4 4-4-4 2.500-9z" fill="#d8262f"/>`,'',''][0];
 const hat=[ '', `<path d="M13 15C6 14 7 4 14 5 16-3 30-4 33 4c8-2 9 9 2 11z" fill="#fff" stroke="#b9b9c4" stroke-width=".9"/><path d="M13 13h22v5H13z" fill="#fff" stroke="#b9b9c4" stroke-width=".9"/>`,'',`<path d="M9 22q0-16 15-16t15 16" fill="none" stroke="#7a45e0" stroke-width="3.500"/><rect x="5" y="19" width="6" height="11" rx="3" fill="#7a45e0"/><rect x="37" y="19" width="6" height="11" rx="3" fill="#7a45e0"/>`][ch];
 const look=[eye(...e[0])+eye(...e[1])+line(e[0][0]-3,e[0][1]-5.500,e[0][0]+3,e[0][1]-5.500,1.800)+line(e[1][0]-3,e[1][1]-5.500,e[1][0]+3,e[1][1]-5.500,1.800),happy(e),eye(...e[0],3.200,3.900)+eye(...e[1],3.200,3.900),shutE(e)][ch];
 const m=[{up:2*Math.abs(sin(t*12))},{up:2.500*Math.abs(sin(t*9)),r:4*sin(t*5)},{up:7+2*sin(t*22),y:-10*Math.abs(sin(t*10))},{up:0,r:9*sin(t*7)}][ch];
 o+=`<path d="M175 460l-26 46M395 460l26 46" stroke="#fff" stroke-width="18" stroke-linecap="round"/>`+who('vivo',{x:270+(st?7*sin(t*90):0),y:300+(m.y||0),s:9,r:m.r||0,up:st?0:m.up,col,hat:st?'':hat,look:st?e.map(([x,y])=>line(x-2.500,y-2.500,x+2.500,y+2.500,1.800)+line(x+2.500,y-2.500,x-2.500,y+2.500,1.800)).join(''):look});
 if(ch==0&&!st)o+=`<path d="M250 392l20-12 20 12-10 12 9 44-19 18-19-18 9-44z" fill="#d8262f"/><rect x="60" y="486" width="190" height="40" fill="#fff"/>${T(155,514,'ÚLTIMA HORA',22,900,'#d8262f')}`;
 if(ch==2&&!st)for(let i=0;i<22;i++)o+=`<rect x="${rn(i)*560}" y="${(rn(i+4)+t*.9)%1*560}" width="11" height="18" rx="3" fill="${['#ffd95c','#fff','#8ff0b5','#80b4ff'][i%4]}" transform="rotate(${20*sin(t*5+i)} ${rn(i)*560} 200)"/>`;
 if(ch==3&&!st)for(let i=0;i<5;i++){const u=(t*.7+i/5)%1;o+=T(70+i*105,420-u*300,'♪',46,900,`rgba(255,255,255,${1-u})`)}
 if(st)for(let i=0;i<170;i++)o+=`<rect x="${rn(i+q*99)*620}" y="${rn(i*3+q*77)*540}" width="${20+rn(i)*50}" height="4" fill="${i%2?'#fff':'#000'}" opacity=".55"/>`;
 const an=[-60,20,100,180],a=ch==0?an[0]:an[ch-1]+(an[ch]-an[ch-1])*clamp(q/.22),R=(a-90)*PI/180;
 o+=`<circle cx="530" cy="330" r="60" fill="#fff"/><circle cx="530" cy="330" r="46" fill="#c22a50"/>${[0,1,2,3].map(i=>{const b=(an[i]-90)*PI/180;return T(530+75*cos(b),337+75*sin(b),i+1,20,900)}).join('')}<path d="M530 330L${530+40*cos(R)} ${330+40*sin(R)}" stroke="#fff" stroke-width="11" stroke-linecap="round"/>`;
 return o+tag(100,76,'CH '+(ch+1),['NOTICIAS','COCINA','¡GOOOL!','MÚSICA'][ch])+finger(530+44*cos(R),330+44*sin(R),st)},
function(t){ // Osito Tito
 let o=bgd('infantil',t/7.2);
 const e=C.infantil.e,sad=t>3.300,blow=!sad&&(t*1.300)%1<.55;
 o+=who('infantil',{x:485,y:400,s:7.600,r:sad?0:4*sin(t*4),up:blow?1.800:0,look:sad?eye(...e[0],2,2)+eye(...e[1],2,2)+line(e[0][0]-3,e[0][1]-4.600,e[0][0]+3,e[0][1]-5.900,1.400)+line(e[1][0]+3,e[1][1]-4.600,e[1][0]-3,e[1][1]-5.900,1.400):happy(e)});
 o+=`<path d="M345 500L365 455" stroke="#ff7a90" stroke-width="11" stroke-linecap="round"/><circle cx="374" cy="434" r="24" fill="#bfeaff66" stroke="#ff7a90" stroke-width="9"/>`;
 // [born, x, y at t, size, text, popped]
 const B_=[[-1.400,120,90,48,'',.9],[-1,260,60,38,'',9],[-.6,170,120,58,'es|lunes',1.900],[.2,90,150,40,'',9],[.7,300,110,44,'',2.500],[1.100,190,150,70,'nadie me|preguntó|a mí',3.300],[2,80,110,52,'',9],[2.700,300,130,46,'',9],[3.400,140,100,42,'',9]];
 for(const [b,X,Y,R,tx0,p] of B_){const a=t-b;if(a<0)continue;const u=ease(clamp(a/2.600)),x=374+(X-374)*u+8*sin(t*2+X),y=434+(Y+90-434)*u-6*a+5*sin(t*3+X),r=R*clamp(.25+a*1.400);
  if(t<p)o+=`<circle cx="${x}" cy="${y}" r="${r}" fill="#d9f4ff" fill-opacity=".3" stroke="#fff" stroke-width="3"/><path d="M${x-r*.62} ${y-r*.2}a${r*.65} ${r*.65} 0 01${r*.42}-${r*.45}" stroke="#fff" stroke-width="5" fill="none" stroke-linecap="round"/>`+(tx0?tx0.split('|').map((l,i,A)=>T(x,y+7+(i-(A.length-1)/2)*20,l,17,800,'#5c4300')).join(''):'');
  else if(t<p+.9){const v=(t-p)/.9;o+=v<.35?[0,1,2,3,4,5,6,7].map(i=>{const q=i/8*TAU,d=r*(.8+v*1.600);return`<path d="M${x+d*cos(q)} ${y+d*sin(q)}l${16*cos(q)} ${16*sin(q)}" stroke="#fff" stroke-width="5" stroke-linecap="round"/>`}).join('')+T(x,y+8,'¡pop!',26,900):'' }}
 if(sad)o+=say(185,425,['…la explotaste.','Está bien.'],22,90);
 const f=lerp([[0,330,300],[.85,125,185],[1.200,130,190],[1.850,175,205],[2.100,180,200],[2.450,325,220],[2.700,320,220],[3.250,215,250],[3.500,215,250],[4.300,110,470]],t),n=[.9,1.900,2.500,3.300].filter(p=>t>=p).length;
 return o+tag(100,76,n,'POMPAS')+finger(f[0],f[1],[.9,1.900,2.500,3.300].some(p=>t>=p-.05&&t<p+.2))},
function(t){ // Maraton
 let o=grad('#160d33','#3d2380')+`<path d="M0 0H620V540H0z" fill="#9fd0ff" opacity="${.08+.05*sin(t*13)+.03*sin(t*31)}"/>`;
 o+=`<rect x="44" y="110" width="130" height="120" rx="8" fill="#0b0720" stroke="#6b4bc0" stroke-width="7"/><path d="M109 112v116M46 170h126" stroke="#6b4bc0" stroke-width="5"/><circle cx="140" cy="142" r="13" fill="#ffe9c9"/>`;
 o+=`<rect x="110" y="300" width="440" height="190" rx="46" fill="#6a3fd0"/><rect x="70" y="350" width="84" height="150" rx="36" fill="#7d52e6"/><rect x="506" y="350" width="84" height="150" rx="36" fill="#7d52e6"/>`;
 const taps=[1.100,2.300,3.200],n=taps.filter(a=>t>=a).length,a=n?t-taps[n-1]:t+.3,span=[1.300,1.100,.8,1][n],cl_=clamp(a/span),wake=n&&a<.35,out=t>4.150,e=C.series.e;
 const k=.2+.68*cl_,slp=cl_>.9;
 const look=wake?eye(...e[0],2.600,3.300)+eye(...e[1],3.300,4.200):out||slp?shutE(e):lid(...e[0],k)+lid(...e[1],Math.min(.9,k+.06));
 o+=who('series',{x:330,y:285-(wake?30*(1-a/.35):0)+cl_*16,s:6.400,r:(out?16:wake?0:cl_*11),up:wake?6:0,tilt:wake?-9:0,col:'#3d2380',look:look+(wake?'':e.map(([x,y])=>`<path d="M${x-3} ${y+4.300}q3 1.700 6 0" stroke="#9a80c8" stroke-width="1.100" fill="none" stroke-linecap="round"/>`).join(''))});
 const br=6*sin(t*2.400);o+=`<path d="M140 540V${420-br}Q200 ${372-br} 330 ${384-br}T520 ${420-br}V540z" fill="#ffb052"/>${[0,1,2,3,4].map(i=>`<path d="M${178+i*76} ${404-br+Math.abs(i-2)*7}V540" stroke="#ff8a3c" stroke-width="13"/>`).join('')}`;
 if(slp||out)for(let i=0;i<3;i++){const v=(t*.8+i/3)%1;o+=T(440+v*50+i*8,250-v*110,'z',26+v*30,800,`rgba(255,255,255,${1-v})`)}
 if(wake)o+=say(190,100,[['¡¿QUÉ PASÓ?!'],['¡NO DORMÍA!'],['¡¿QUIÉN MURIÓ?!']][n-1],23,60);
 if(out)o+=say(222,96,['10 capítulos.','Nuevo récord.'],25,60);
 o+=`<g transform="translate(500 82)"><rect x="-6" y="-13" width="0" height="0"/></g>`;
 const f=lerp([[0,520,440],[.95,340,290],[1.500,430,330],[2.150,335,290],[2.700,430,330],[3.050,335,290],[3.600,450,400],[5,560,470]],t);
 return o+tag(480,76-1000*0,7+n,'CAPÍTULOS').replace('translate(480 76)','translate(452 76)')+finger(f[0],f[1],n&&a<.2)},
function(t){ // Doña Pendiente
 let o=grad('#132c5c','#2558ab');const cs=['#ff8a6b','#ffd25e','#7fd6a5','#ffb3d1','#a9c8ff','#ff6b7e','#c9a4ff','#fff0cf'];
 const sh=[190,350,510];sh.forEach((y,r)=>{let x=18,i=0;while(x<(r==0?600:r==1?395:380)){const w=24+rn(i+r*40)*20,h=88+rn(i+r*17)*42,l=rn(i+r*9)>.88?8:0;o+=`<g transform="rotate(${l} ${x} ${y})"><rect x="${x}" y="${y-h}" width="${w-3}" height="${h}" rx="4" fill="${cs[(i*3+r*5)%8]}"/><rect x="${x+4}" y="${y-h+13}" width="${w-11}" height="5" fill="#0003"/><rect x="${x+4}" y="${y-22}" width="${w-11}" height="5" fill="#0003"/></g>`;x+=w+(l?14:0);i++}o+=`<rect x="0" y="${y}" width="620" height="15" fill="#0c1f42"/>`});
 // worm: [from, to, x, y, caught]
 const W=[[.2,1.300,150,92,0],[1.600,2.600,300,250,1],[2.900,3.700,90,250,0],[4,5,250,408,1]];let got=0,now='';
 W.forEach(([a,b,x,y,c],j)=>{const tc=a+.75;if(c&&t>=tc)got++;if(t<a||t>b||(c&&t>tc+.35))return;const u=clamp(Math.min((t-a)/.2,(b-t)/.2)),z=c&&t>=tc?1+ (t-tc)*1.500:1,op=c&&t>=tc?1-(t-tc)/.35:1;
  now+=`<g transform="translate(${x} ${y+46*(1-u)}) scale(${z})" opacity="${op*u}">${[3,2,1,0].map(i=>`<circle cx="${6*sin(t*9+i)}" cy="${i*17-14}" r="${17-i*1.500}" fill="${i%2?'#8ee05a':'#b6f07a'}"/>`).join('')}<g transform="translate(${6*sin(t*9)} -16)"><circle cx="-6" cy="-3" r="5" fill="#fff"/><circle cx="7" cy="-3" r="5" fill="#fff"/><circle cx="-5" cy="-3" r="2.500"/><circle cx="8" cy="-3" r="2.500"/><path d="M-5 6q6 6 11 0" stroke="#2c5a12" stroke-width="2.500" fill="none"/></g></g>`+(c&&t>=tc?T(x+46,y-30,'¡Te tengo!',24,900,'#ffe14a'):'');
  if(!c&&t>tc-.1)now+=T(x+80,y-22,'ñam ñam',22,800,'#e9ffd2')});
 o+=now;const e=C.biblio.e,f=lerp([[0,400,470],[1,200,140],[1.450,220,190],[2.300,300,245],[2.700,300,260],[3.550,150,280],[4.300,240,400],[4.700,250,405],[5,330,470]],t);
 const dx=clamp((f[0]-505)/200,-1,1)*1.600,noise=t>3.500&&t<4.200;
 o+=who('biblio',{x:505,y:405+(noise?0:3*sin(t*1.500)),s:7.200,r:-4+2*sin(t*1.100),up:noise?3*Math.abs(sin(t*9)):0,look:e.map(([x,y])=>lid(x,y,noise?.2:.42,dx)+`<circle cx="${x}" cy="${y+.4}" r="4.500" fill="none" stroke="${INK}" stroke-width="1.100"/>`).join('')+line(e[0][0]+4.500,e[0][1],e[1][0]-4.500,e[1][1],1.100)+line(e[0][0]-3.500,e[0][1]-6.500,e[0][0]+3,e[0][1]-5.600,1.500)+line(e[1][0]+3.500,e[1][1]-6.500,e[1][0]-3,e[1][1]-5.600,1.500)});
 if(noise)o+=say(420,215,['Shhh.'],30,50);
 return o+tag(100,76,got,'GUSANITOS')+finger(f[0],f[1],W.some(([a,,,,c])=>c&&t>=a+.7&&t<a+.95))}];
const O2=(x,y,r)=>`<circle cx="${x}" cy="${y}" r="${r}" fill="#fff"/>`;
const PERG=50,NG=PERG*GAME.length;
(async()=>{const br=await chromium.launch();await Promise.all([0,1,2,3].map(async w=>{const g=await br.newPage({viewport:{width:620,height:540}});await g.setContent('<style>*{margin:0;font-family:Roboto,"DejaVu Sans",Arial,sans-serif}</style><div id=d></div>');for(let i=w;i<NG;i+=4){const h=GAME[Math.floor(i/PERG)]((i%PERG)/10);await g.evaluate(h=>{document.getElementById('d').innerHTML=h},`<svg width="620" height="540" viewBox="0 0 620 540" style="display:block">${h}${home}</svg>`);await g.screenshot({path:`jue/${String(i).padStart(3,'0')}.png`})}}));await br.close()})();
