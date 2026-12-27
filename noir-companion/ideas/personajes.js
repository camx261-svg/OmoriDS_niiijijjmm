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
const ORDER=['anime','pelis','series','deportes','infantil','biblio','vivo'],FPS=12.5,DUR=5.2;
function frame(n,t){const c=C[n],p=P[n],col=by[n][2],txt=p.txt,len=txt.replaceAll('|','').length,talkT=len/p.cps,q0=cl((t-.3)/talkT),shown=Math.floor(q0*len),k=t>.3&&q0<1?1:0;
 const q=p.m(t,k,q0),s=405/48*(t<.25?.75+t:1),x=478,y=398;
 // Golazo turns red as he goes on
 const heat=p.ang?.55*cl(t/2.500):0,face='#fff',mix=heat?`rgb(255,${Math.round(255-heat*150)},${Math.round(255-heat*165)})`:face;
 const half=(id,y0,y1,tr,extra='')=>`<g transform="${tr}"><clipPath id="${id}"><rect x="-10" y="${y0}" width="68" height="${y1-y0}"/></clipPath><g clip-path="url(#${id})">${c.b(mix,col)}${extra}</g></g>`;
 const blink=n!='series'&&(t%2.700)<.09&&n!='deportes';
 let look=blink?c.e.map(([a,b])=>line(a-2.700,b,a+2.700,b,1.600)).join(''):p.f(c.e,t,q,k); if(heat)look=look.replaceAll('#fff',mix);
 let o=`<rect width="620" height="540" fill="${col}"/><rect width="620" height="540" fill="url(#shade)"/><path d="${flower(x,y,262,by[n][1].length%4+5,.07,t*.15)}" fill="#ffffff20"/>`;
 o+=`<g transform="translate(${x+q.x*s} ${y+q.y*s}) rotate(${-6+q.rot}) scale(${s}) translate(-24 -24)">${half('bo',c.m,70,'')}${half('to',-14,c.m+.05,`translate(0 ${-q.up}) rotate(${q.tilt} 24 ${c.m})`,look)}</g>`;
 if(p.ang&&k)o+=[0,1].map(i=>{const v=(t*2.500+i*.5)%1;return`<g fill="#fff" opacity="${1-v}"><circle cx="${330-v*26+i*250}" cy="${250-v*50-i*50}" r="${10+v*16}"/></g>`}).join('');
 if(q.z)o+=[0,1,2].map(i=>{const v=(t*.8+i/3)%1;return T(330-v*20+i*12,250-v*60,'z',22+v*22,800,`rgba(255,255,255,${1-v})`)}).join('');
 let left=shown;const L=txt.split('|'),big=p.ang?27:25;const ls=L.map((l,i)=>{const z=l.slice(0,Math.max(0,left));left-=l.length;return T(46,130+i*31,z,big-(l.length>14?3:0),p.ang?800:700,'#1c1c22','start')}).join('');
 const bh=34+L.length*31,sh=p.ang&&k?2.500*sin(t*55):0;
 if(shown>0)o+=`<g transform="translate(${sh} 0)"><path d="M50 90H278a26 26 0 0 1 26 26V${90+bh-26}a26 26 0 0 1-26 26H250L292 ${90+bh+34} 205 ${90+bh}H50a26 26 0 0 1-26-26V116a26 26 0 0 1 26-26z" fill="#fff" stroke="${col}" stroke-width="7" stroke-linejoin="round" paint-order="stroke"/>${ls}</g>`;
 o+=`<circle cx="42" cy="42" r="30" fill="#0008" stroke="#fff6"/>${ic('back',42,42,26)}${T(90,54,by[n][1],34,800,'#fff','start')}${T(26,490,p.n,26,800,'#fff','start')}${T(26,514,p.r,16,500,'#fffd','start')}`;
 return `<svg width="620" height="540" viewBox="0 0 620 540" style="display:block"><defs><linearGradient id="shade" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="#000" stop-opacity=".38"/><stop offset="1" stop-color="#000" stop-opacity="0"/></linearGradient></defs>${o}</svg>`}
(async()=>{const br=await chromium.launch();const per=DUR*FPS,N=per*ORDER.length;await Promise.all([0,1,2,3].map(async w=>{const g=await br.newPage({viewport:{width:620,height:540}});await g.setContent('<style>*{margin:0;font-family:Roboto,"DejaVu Sans",Arial,sans-serif}</style><div id=d></div>');for(let i=w;i<N;i+=4){await g.evaluate(h=>{document.getElementById('d').innerHTML=h},frame(ORDER[Math.floor(i/per)],(i%per)/FPS));await g.screenshot({path:`per/${String(i).padStart(3,'0')}.png`})}}));await br.close()})();
