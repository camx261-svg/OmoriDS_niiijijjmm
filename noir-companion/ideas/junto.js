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
const ORDER=['anime','pelis','series','deportes','infantil','biblio','vivo'],FPS=10,DUR=5.2;
function frame(n,t){const c=C[n],p=P[n],col=by[n][2],txt=p.txt,len=txt.replaceAll('|','').length,talkT=len/p.cps,q0=cl((t-.3)/talkT),shown=Math.floor(q0*len),k=t>.3&&q0<1?1:0;
 const q=p.m(t,k,q0),s=405/48*(t<.25?.75+t:1),x=478,y=398;
 // Golazo turns red as he goes on
 const heat=p.ang?.55*cl(t/2.500):0,face='#fff',mix=heat?`rgb(255,${Math.round(255-heat*150)},${Math.round(255-heat*165)})`:face;
 const half=(id,y0,y1,tr,extra='')=>`<g transform="${tr}"><clipPath id="${id}"><rect x="-10" y="${y0}" width="68" height="${y1-y0}"/></clipPath><g clip-path="url(#${id})">${c.b(mix,col)}${extra}</g></g>`;
 const blink=n!='series'&&(t%2.700)<.09&&n!='deportes';
 let look=blink?c.e.map(([a,b])=>line(a-2.700,b,a+2.700,b,1.600)).join(''):p.f(c.e,t,q,k); if(heat)look=look.replaceAll('#fff',mix);
 let o=bgd(n,t/7.2)+`<g><rect width="360" height="80" fill="url(#tl)" style="filter:blur(7px)" transform="translate(-14 -8)" opacity=".93"/><linearGradient id="tl"><stop offset=".6" stop-color="${mixc(col)}"/><stop offset="1" stop-color="${mixc(col)}" stop-opacity="0"/></linearGradient></g><path d="${flower(x,y,262,by[n][1].length%4+5,.07,t*.15)}" fill="${by[n][3]}" opacity=".6"/>`;
 o+=`<g transform="translate(${x+q.x*s} ${y+q.y*s}) rotate(${-6+q.rot}) scale(${s}) translate(-24 -24)">${half('bo',c.m,70,'')}${half('to',-14,c.m+.05,`translate(0 ${-q.up}) rotate(${q.tilt} 24 ${c.m})`,look)}</g>`;
 if(p.ang&&k)o+=[0,1].map(i=>{const v=(t*2.500+i*.5)%1;return`<g fill="#fff" opacity="${1-v}"><circle cx="${330-v*26+i*250}" cy="${250-v*50-i*50}" r="${10+v*16}"/></g>`}).join('');
 if(q.z)o+=[0,1,2].map(i=>{const v=(t*.8+i/3)%1;return T(330-v*20+i*12,250-v*60,'z',22+v*22,800,`rgba(255,255,255,${1-v})`)}).join('');
 let left=shown;const L=txt.split('|'),big=p.ang?27:25;const ls=L.map((l,i)=>{const z=l.slice(0,Math.max(0,left));left-=l.length;return T(46,130+i*31,z,big-(l.length>14?3:0),p.ang?800:700,'#1c1c22','start')}).join('');
 const bh=34+L.length*31,sh=p.ang&&k?2.500*sin(t*55):0;
 if(shown>0)o+=`<g transform="translate(${sh} 0)"><path d="M50 90H278a26 26 0 0 1 26 26V${90+bh-26}a26 26 0 0 1-26 26H250L292 ${90+bh+34} 205 ${90+bh}H50a26 26 0 0 1-26-26V116a26 26 0 0 1 26-26z" fill="#fff" stroke="${col}" stroke-width="7" stroke-linejoin="round" paint-order="stroke"/>${ls}</g>`;
 o+=`<circle cx="42" cy="42" r="30" fill="#0008" stroke="#fff6"/>${ic('back',42,42,26)}${T(90,54,by[n][1],34,800,'#fff','start')}`;
 return `<svg width="620" height="540" viewBox="0 0 620 540" style="display:block"><defs><linearGradient id="shade" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#000" stop-opacity=".38"/><stop offset="1" stop-color="#000" stop-opacity="0"/></linearGradient></defs>${o}</svg>`}
(async()=>{const br=await chromium.launch();const per=DUR*FPS,N=per*ORDER.length;await Promise.all([0,1,2,3].map(async w=>{const g=await br.newPage({viewport:{width:620,height:540}});await g.setContent('<style>*{margin:0;font-family:Roboto,"DejaVu Sans",Arial,sans-serif}</style><div id=d></div>');for(let i=w;i<N;i+=4){await g.evaluate(h=>{document.getElementById('d').innerHTML=h},frame(ORDER[Math.floor(i/per)],(i%per)/FPS));await g.screenshot({path:`jun/${String(i).padStart(3,'0')}.png`})}}));await br.close()})();
