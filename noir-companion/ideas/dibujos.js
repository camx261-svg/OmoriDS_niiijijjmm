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
// body without its old face; e: eyes; m: where the head comes apart
const C={
anime:{m:30,e:[[17,23],[31,23]],b:(f,k)=>`<path d="M5 5c5 1 9 4 12 7a24 24 0 0114 0c3-3 7-6 12-7 1 7 0 13-2 17 1 9-7 21-17 21S6 31 7 22C5 18 4 12 5 5z" fill="${f}"/><path d="M24 12l2.500 5-2.500 4-2.500-4z" fill="${k}"/><path d="M8 32l7 .5M40 32l-7 .5M10 36l6-1M38 36l-6-1" stroke="${k}" stroke-width="1.800" stroke-linecap="round"/>`},
pelis:{m:34,e:[[18,27],[30,27]],b:(f,k)=>`<rect x="5" y="20" width="38" height="23" rx="4" fill="${f}"/><g transform="rotate(-13 6 19)"><rect x="5" y="9" width="38" height="9" rx="2.500" fill="${f}"/><path d="M12 9l5 9h5l-5-9zM24 9l5 9h5l-5-9z" fill="${k}"/></g>`},
series:{m:33,e:[[18,26],[30,26]],b:(f,k)=>`<rect x="13" y="5" width="22" height="4" rx="2" fill="${f}" opacity=".5"/><rect x="9" y="11" width="30" height="4.500" rx="2.200" fill="${f}" opacity=".75"/><rect x="4" y="18" width="40" height="25" rx="5" fill="${f}"/>`},
deportes:{m:29,e:[[18.500,21],[29.500,21]],b:(f,k)=>`<clipPath id="bl"><circle cx="24" cy="24" r="19"/></clipPath><circle cx="24" cy="24" r="19" fill="${f}"/><g clip-path="url(#bl)" fill="${k}"><path d="M17 3h14l-3 9h-8zM3 14l7 5-2 9-7 2zM45 14l-7 5 2 9 7 2zM11 45l3-9 8 1 1 9zM37 45l-3-9-8 1-1 9z"/></g>`},
infantil:{m:32,e:[[17.500,22],[30.500,22]],b:(f,k)=>`<circle cx="11" cy="12" r="7" fill="${f}"/><circle cx="37" cy="12" r="7" fill="${f}"/><circle cx="11" cy="12" r="3.300" fill="${k}"/><circle cx="37" cy="12" r="3.300" fill="${k}"/><circle cx="24" cy="26" r="17.500" fill="${f}"/><ellipse cx="24" cy="32" rx="7.500" ry="6" fill="${k}" opacity=".35"/><ellipse cx="24" cy="28.800" rx="2.800" ry="1.900" fill="#0a0a0a"/>`},
biblio:{m:26,e:[[18.500,18],[29.500,18]],b:(f,k)=>`<path d="M12 4h24a4 4 0 014 4v34a2 2 0 01-3.200 1.600L24 34 11.200 43.600A2 2 0 018 42V8a4 4 0 014-4z" fill="${f}"/>`},
vivo:{m:32,e:[[18,25],[30,25]],b:(f,k)=>`<path d="M16 5l8 8 8-8" fill="none" stroke="${f}" stroke-width="3.500" stroke-linecap="round" stroke-linejoin="round"/><rect x="4" y="13" width="40" height="28" rx="7" fill="${f}"/>`}};

const P=(d,f)=>`<path d="${d}" fill="${f}"/>`,O=(x,y,r,f)=>`<circle cx="${x}" cy="${y}" r="${r}" fill="${f}"/>`,L=(d,c,w=3)=>`<path d="${d}" fill="none" stroke="${c}" stroke-width="${w}" stroke-linecap="round" stroke-linejoin="round"/>`,B=(x,y,w,h,r,f)=>`<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="${r}" fill="${f}"/>`,X=(x,y,s,t,f)=>`<text x="${x}" y="${y}" font-size="${s}" font-weight="900" text-anchor="middle" fill="${f}">${t}</text>`;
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

const D={};
for(const n in G)G[n].forEach((g,i)=>D[`motivo.${n}.${i}`]=g('#f0f0f1','#f0f0f2'));
for(const n in C)D['cuerpo.'+n]=C[n].b('#f0f0f1','#f0f0f2').replaceAll('opacity=".5"','fill-opacity=".5"').replaceAll('opacity=".75"','fill-opacity=".75"').replaceAll('opacity=".35"','fill-opacity=".35"');
D.balon=I.deportes('#ffffff','#17452b');
D.paja=`<g transform="rotate(-5 24 12)"><path d="M11 11C12-6 36-6 37 11z" fill="#f2c14e"/><path d="M11 6.500h26v5H11z" fill="#d8262f"/><ellipse cx="24" cy="12" rx="23" ry="4.600" fill="#f2c14e"/><path d="M11.300 9.500q12.700 4 25.400 0v2q-12.700 4-25.400 0z" fill="#d8262f"/></g>`;
D.pelo=`<path d="M13 14L9-3l6 7 2-14 6 11 5-14 3 13 8-8-3 11 5 1-7 6q-10-4-21 0z" fill="#ffd21f" stroke="#e89a00" stroke-width=".8"/>`;
D.sombrero=`<path d="M10-3Q24-18 40-7L42 1 8 6z" fill="#17120f"/><path d="M8 2L42-3v3.500L8 5.500z" fill="#7a1016"/><ellipse cx="25" cy="3" rx="25" ry="3.600" transform="rotate(-8 25 3)" fill="#17120f"/>`;
D.bigote=`<path d="M24 32.500c-3-2-7-1.500-9 1 3 .5 6 1.500 9 0 3 1.500 6 .5 9 0-2-2.500-6-3-9-1z" fill="#17120f"/>`;
D.rosa=`<path d="M0 0V40M0 18q12 0 14-9" stroke="#2e8b45" stroke-width="4" fill="none"/><circle cy="-10" r="18" fill="#c4161f"/><path d="M0-1c-10-1-11-14-1-16s13 10 5 13" stroke="#7a0c12" stroke-width="3" fill="none"/>`;
D.barco=`<path d="M-90 0H90L72 36H-74z" fill="#20222b"/><path d="M-90 0H90l-3 7H-87z" fill="#d8262f"/><path d="M-62-16H62V0H-62z" fill="#ffffff"/>`+[-44,-16,12,40].map(x=>`<path d="M${x}-46h13v30h-13z" fill="#e8a13a"/><path d="M${x}-46h13v8h-13z" fill="#20222b"/>`).join('');
D.gorro=`<path d="M12 7C16-8 32-12 44 2c2 3 4 6 3 9l-5-3C36 2 34 2 36 7z" fill="#4fa3e0"/><rect x="10" y="4" width="28" height="6" rx="3" fill="#ffffff" stroke="#9cc7ea" stroke-width=".8"/><circle cx="46" cy="12" r="3.600" fill="#ffffff" stroke="#9cc7ea" stroke-width=".8"/>`;
D.pizza=`<circle r="20" fill="#d9983a"/><circle r="17" fill="#ffd25e"/>`+[[-8,-6],[6,-9],[9,5],[-3,8],[-11,4],[1,-1]].map(([a,b])=>`<circle cx="${a}" cy="${b}" r="3.200" fill="#c8322b"/>`).join('');
D.mano=`<path d="M-9 90V8C-9-4 -16-6 -19-14c0-4 5-4 7 0l4 7V-26c0-5 6-5 6 0V-9l1-22c0-5 6-5 6 0l0 22 3-19c1-5 6-4 6 1L12-7l3-9c2-4 7-2 6 2C18-4 11 0 11 10V90z" fill="#0a0014" stroke="#a24bff" stroke-width="1.500"/>`;
D.pulgar=`<path d="M-42 8H-8V38H-42z" fill="#ffffff"/><path d="M-10 6C0-2 6-16 12-16s6 6 3 16h16c6 0 6 8 1 9 4 2 3 8-1 8 3 2 2 7-2 7 2 3 0 7-4 7H4L-10 34z" fill="#ffd9b0" stroke="#7c1636" stroke-width="2"/>`;
D.ovni=`<path d="M-52-14a52 48 0 01104 0z" fill="#bff3ff"/><ellipse rx="128" ry="29" fill="#e9ecf3"/><ellipse cy="7" rx="98" ry="15" fill="#aeb4c4"/>`;
D.casete=`<rect x="-130" y="-76" width="260" height="152" rx="12" fill="#15161c"/><rect x="-112" y="-62" width="224" height="34" rx="4" fill="#ffd21f"/>`;
D.carrete=`<circle r="32" fill="#ffffff"/>`+[0,60,120].map(q=>`<rect x="-4" y="-32" width="8" height="64" transform="rotate(${q})" fill="#15161c"/>`).join('')+`<circle r="11" fill="#ffffff"/>`;
Object.assign(D,require('./objetos.js'));
const svgpath=require('svgpath');
(async()=>{const br=await chromium.launch(),g=await br.newPage();await g.setContent('<div id=d></div>');
 const out=await g.evaluate(D=>{const r={};for(const k in D){document.getElementById('d').innerHTML='<svg width="48" height="48" viewBox="0 0 48 48">'+D[k]+'</svg>';const svg=document.querySelector('svg'),l=[];
  const geo=e=>{const v=a=>+(e.getAttribute(a)||0);const el=(x,y,a,b)=>`M${x-a} ${y}A${a} ${b} 0 1 1 ${x+a} ${y}A${a} ${b} 0 1 1 ${x-a} ${y}Z`;
   if(e.tagName=='path')return e.getAttribute('d');if(e.tagName=='circle')return el(v('cx'),v('cy'),v('r'),v('r'));if(e.tagName=='ellipse')return el(v('cx'),v('cy'),v('rx'),v('ry'));
   if(e.tagName=='rect'){const x=v('x'),y=v('y'),w=v('width'),h=v('height'),q=Math.min(v('rx'),w/2,h/2);return q?`M${x+q} ${y}H${x+w-q}A${q} ${q} 0 0 1 ${x+w} ${y+q}V${y+h-q}A${q} ${q} 0 0 1 ${x+w-q} ${y+h}H${x+q}A${q} ${q} 0 0 1 ${x} ${y+h-q}V${y+q}A${q} ${q} 0 0 1 ${x+q} ${y}Z`:`M${x} ${y}H${x+w}V${y+h}H${x}Z`}};
  for(const e of svg.querySelectorAll('path,circle,ellipse,rect,text')){if(e.closest('clipPath'))continue;const m=e.getCTM(),cs=getComputedStyle(e),cp=e.closest('[clip-path]');
   const base={m:[m.a,m.b,m.c,m.d,m.e,m.f],fill:cs.fill,stroke:cs.stroke,w:parseFloat(cs.strokeWidth)*Math.sqrt(Math.abs(m.a*m.d-m.b*m.c)),fo:+cs.fillOpacity*+cs.opacity,so:+cs.strokeOpacity*+cs.opacity,clip:cp?geo(document.querySelector(cp.getAttribute('clip-path').slice(4,-1)+' circle')):''};
   if(e.tagName=='text'){const x=+e.getAttribute('x'),y=+e.getAttribute('y');l.push({...base,text:e.textContent,x:Math.round(m.a*x+m.c*y+m.e),y:Math.round(m.b*x+m.d*y+m.f),size:+e.getAttribute('font-size')})}else l.push({...base,d:geo(e)})}
  r[k]=l}return r},D);
 const col=(c,o)=>{if(c=='none')return null;const [r,g,b,q=1]=c.match(/[\d.]+/g).map(Number),h=[r,g,b].map(v=>v.toString(16).padStart(2,'0')).join('');const a=Math.round(o*q*255).toString(16).padStart(2,'0');return (h=='f0f0f1'?'F':h=='f0f0f2'?'K':'#'+h)+(o*q<1?'/'+a:'')};
 let t='# Hecho con ideas/dibujos.js. f: relleno, s: trazo, t: texto, c: recorte. F: color del dibujo, K: lo que se recorta.\n';
 for(const k in out){t+='@'+k+'\n';let clip='';for(const e of out[k]){if(e.clip!=clip){clip=e.clip;t+='c '+svgpath(clip).abs().unarc().round(2)+'\n'}
  if(e.text!==undefined){t+=`t ${col(e.fill,e.fo)} ${e.size} ${e.x} ${e.y} ${e.text}\n`;continue}
  const d=svgpath(e.d).abs().unshort().unarc().matrix(e.m).round(2).toString();const a=col(e.fill,e.fo),b=col(e.stroke,e.so);if(a&&a!="#000000")t+=`f ${a} ${d}\n`;if(b)t+=`s ${b} ${+e.w.toFixed(2)} ${d}\n`}}
 require('fs').writeFileSync(process.argv[2],t);await br.close()})();
