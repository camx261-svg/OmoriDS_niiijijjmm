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

const TAU=2*Math.PI, sin=Math.sin, cos=Math.cos, fr=x=>x-Math.floor(x), rnd=i=>fr(sin(i*127.1+3)*43758.5453);
const at=(x,y,r,s,b)=>`<g transform="translate(${x} ${y}) rotate(${r}) scale(${s})">${b}</g>`;
const bg=(n,c1,c2)=>`<linearGradient id="g${n}" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="${c1}"/><stop offset="1" stop-color="${c2}"/></linearGradient>`;
const base=n=>`<rect width="620" height="540" fill="url(#g${n})"/><circle cx="42" cy="42" r="30" fill="#0008" stroke="#fff6"/>${ic('back',42,42,26)}`;
const name=t=>T(34,510,t,40,800,'#fff','start');
// t: 0..1, all of it repeats
function anime(t){let o=base('a');
 o+=`<circle cx="455" cy="150" r="92" fill="#ffe9c9"/><circle cx="455" cy="150" r="118" fill="#ffe9c9" opacity="${.13+.05*sin(TAU*t)}"/>`;
 for(let i=0;i<16;i++)o+=`<circle cx="${rnd(i)*600}" cy="${rnd(i+40)*250+20}" r="${1.500+rnd(i+9)*2}" fill="#fff" opacity="${.35+.35*sin(TAU*(t*2+rnd(i)))}"/>`;
 o+=`<path d="M0 430Q160 350 330 410T620 380V540H0z" fill="#4d1240"/><path d="M0 480Q200 420 400 465T620 450V540H0z" fill="#320a2b"/>`;
 const torii=`<path fill="#d8354f" d="M-95-120Q0-95 95-120L88-92Q0-72-88-92z"/><path fill="#d8354f" d="M-70-88H-54V60H-70zM54-88H70V60H54zM-82-52H82V-38H-82z"/>`;
 o+=at(150,390,0,1.05,torii);
 const look=8*sin(TAU*t),tail=14*sin(TAU*t*2);
 o+=`<path d="M508 392q${62+tail} -10 ${44+tail} -78" stroke="#fff" stroke-width="17" stroke-linecap="round" fill="none"/><path fill="#fff" d="M395 428Q395 325 455 325T515 428z"/>`;
 o+=at(455+look,268+3*sin(TAU*t*2),look*.6,1,ic('anime',0,0,168,'#fff','#8a2468'));
 for(let i=0;i<26;i++){const k=1+(i%2),p=fr(t*k+rnd(i)),x=rnd(i+70)*760-40-p*190+24*sin(TAU*(t*2+rnd(i))),y=p*620-40;o+=at(x,y,360*(t*(i%3+1)+rnd(i)),.7+rnd(i+5)*.8,`<path fill="${i%3?'#ffc1dd':'#ff8fbd'}" d="M0-10C9-9 9 5 0 11C-9 5-9-9 0-10z"/>`)}
 return o+name('Anime')}
function pelis(t){let o=base('p');
 const f=.20+.03*sin(TAU*t*8);
 o+=`<path d="M620 60L60 120V400L620 100z" fill="#ffe7b0" opacity="${f}"/>`;
 for(let i=0;i<18;i++){const x=80+rnd(i)*500,y=130+rnd(i+30)*190*(1-(x-80)/560)+10*sin(TAU*(t+rnd(i)));o+=`<circle cx="${x}" cy="${y}" r="2.200" fill="#fff3d0" opacity="${.3+.4*sin(TAU*(t*2+rnd(i)))**2}"/>`}
 const corn=(x,y,r,s)=>at(x,y,r,s,`<g fill="#fff6d8"><circle cx="-9" cy="2" r="11"/><circle cx="8" cy="-6" r="12"/><circle cx="6" cy="9" r="10"/><circle cx="-5" cy="-10" r="9"/></g><circle cx="1" cy="0" r="5" fill="#f5b53a"/>`);
 for(let i=0;i<13;i++){const k=1+i%2,p=fr(t*k+rnd(i)),dir=(rnd(i+3)-.5)*470,x=400+dir*p,y=290-4*(200+rnd(i+8)*70)*p*(1-p)+260*p*p;o+=corn(x,y,720*p*(dir>0?1:-1),.9+rnd(i)*.5)}
 for(let i=0;i<9;i++)o+=corn(318+i*21,296+(i%2)*10-6*Math.abs(sin(TAU*(t*3+i/9))),i*40,1.25);
 const sq=1+.02*sin(TAU*t*6);
 o+=`<g transform="translate(400 540) scale(${2-sq} ${sq}) translate(-400 -540)"><path d="M290 305H510L482 545H318z" fill="#fff"/>${[0,2,4].map(i=>`<path d="M${304+i*41} 305H${341+i*41}L${344+i*29} 545H${320+i*29+2}z" fill="#d8262f"/>`).join('')}<ellipse cx="400" cy="420" rx="62" ry="54" fill="#fff"/>${ic('pelis',400,420,74,'#d9771a','#fff')}</g>`;
 return o+name('Películas')}
function sport(t){let o=base('s');
 o+=`<path d="M0 400H620V540H0z" fill="#0f6b38"/>`;for(let i=0;i<6;i++)o+=`<path d="M${i*124-40} 540L${i*124+30-(i-3)*0} 400h52L${i*124+30} 540z" fill="#fff" opacity=".05"/>`;
 for(let r=0;r<4;r++)for(let i=0;i<16;i++){const wave=Math.max(0,sin(TAU*(t*2-i/16)))**3;o+=`<circle cx="${20+i*40+(r%2)*18}" cy="${250+r*34-wave*22}" r="15" fill="${['#ffffff','#ffd95c','#8ff0b5','#0c5a30'][(i*7+r*3)%4]}" opacity=".${4+r}"/>`}
 o+=`<rect y="376" width="620" height="26" fill="#0a4a27"/>`;
 const p=fr(t*2),h=4*p*(1-p),x=390+70*sin(TAU*t),y=430-h*270,sq=p<.06||p>.94?.82:1;
 o+=`<ellipse cx="${x}" cy="492" rx="${74-36*h}" ry="${13-6*h}" fill="#000" opacity="${.45-.25*h}"/>`;
 o+=`<g transform="translate(${x} ${y+ (1-sq)*60}) scale(${2-sq} ${sq}) rotate(${360*t})">${ic('deportes',0,0,150,'#fff','#17452b')}</g>`;
 for(let i=0;i<14;i++){const q=fr(t+rnd(i));o+=at(rnd(i+20)*620,q*600-30,360*(t*3+rnd(i)),1,`<rect x="-5" y="-8" width="10" height="16" rx="2" fill="${['#ffd95c','#ff7a90','#80b4ff','#fff'][i%4]}" opacity=".85"/>`)}
 return o+name('Deportes')}
function vivo(t){let o=base('v');
 for(let i=0;i<4;i++){const p=fr(t*2+i/4);o+=`<circle cx="360" cy="150" r="${40+p*330}" fill="none" stroke="#fff" stroke-width="${7*(1-p)+1}" opacity="${.35*(1-p)}"/>`}
 const ch=Math.floor(t*4),q=fr(t*4),st=q<.14,wob=st?3*sin(q*200):0;
 o+=`<g transform="translate(${wob} ${4*sin(TAU*t*2)})"><path d="M360 165L300 70M360 165L425 60" stroke="#fff" stroke-width="10" stroke-linecap="round"/><circle cx="300" cy="70" r="12" fill="#fff"/><circle cx="425" cy="60" r="12" fill="#fff"/><path d="M250 445l-22 40M470 445l22 40" stroke="#fff" stroke-width="16" stroke-linecap="round"/><rect x="190" y="160" width="340" height="290" rx="58" fill="#fff"/><clipPath id="tv"><rect x="216" y="186" width="228" height="238" rx="42"/></clipPath><g clip-path="url(#tv)">`;
 if(st){o+=`<rect x="216" y="186" width="228" height="238" fill="#777"/>`;for(let i=0;i<150;i++)o+=`<rect x="${216+rnd(i+q*999)*228}" y="${186+rnd(i*3+q*777)*238}" width="16" height="7" fill="${i%2?'#ddd':'#222'}"/>`}
 else{o+=`<rect x="216" y="186" width="228" height="238" fill="${['#2f72dd','#ffcf4a','#1f9d57','#7a45e0'][ch]}"/>`;const b=10*sin(TAU*q*2);
  if(ch==0)o+=`<circle cx="330" cy="275" r="36" fill="#ffe0c2"/><path d="M270 424q0-100 60-100t60 100z" fill="#17336b"/><circle cx="318" cy="270" r="4" fill="#222"/><circle cx="342" cy="270" r="4" fill="#222"/><ellipse cx="330" cy="288" rx="10" ry="${3+Math.abs(b)*.6}" fill="#8a2438"/><rect x="216" y="384" width="228" height="26" fill="#e0305a"/>`;
  if(ch==1)o+=`<g transform="translate(330 ${310-Math.abs(b)*3})">${ic('infantil',0,0,140,'#b4600f','#ffe9b0')}</g>`;
  if(ch==2)o+=`<path d="M216 370H444V424H216z" fill="#0d6b38"/><g transform="translate(${230+q*200} ${350-Math.abs(sin(q*9))*90}) rotate(${q*500})">${ic('deportes',0,0,62,'#fff','#17452b')}</g>`;
  if(ch==3)for(let i=0;i<7;i++)o+=`<rect x="${232+i*29}" y="${400-60-70*Math.abs(sin(TAU*q*2+i))}" width="20" height="${60+70*Math.abs(sin(TAU*q*2+i))}" rx="8" fill="${i%2?'#ff8fd0':'#ffe06b'}"/>`}
 o+=`</g><g transform="translate(487 235) rotate(${ch*90+(st?q/.14*90:90)})"><circle r="24" fill="#e0305a"/><rect x="-3" y="-20" width="6" height="18" rx="3" fill="#fff"/></g><circle cx="487" cy="300" r="10" fill="#e0305a"/>${[0,1,2,3].map(i=>`<rect x="468" y="${340+i*17}" width="38" height="7" rx="3" fill="#e0305a" opacity=".5"/>`).join('')}</g>`;
 return o+name('En Vivo')}
const grads=bg('a','#5b1a63','#e0559b')+bg('p','#4a1f0a','#c96a17')+bg('s','#0b5a35','#37c27a')+bg('v','#7c1636','#ea4a72');
const F=[[anime,'0 0'],[pelis,'636 0'],[sport,'0 556'],[vivo,'636 556']];
const page=t=>`<svg xmlns="http://www.w3.org/2000/svg" width="640" height="560" viewBox="-12 -12 1280 1120" style="display:block;background:#15151b"><defs>${grads}<clipPath id="cl"><rect width="620" height="540" rx="26"/></clipPath></defs>${F.map(([f,p])=>`<g transform="translate(${p})"><g clip-path="url(#cl)">${f(t)}</g></g>`).join('')}</svg>`;
(async()=>{const br=await chromium.launch();const N=80;await Promise.all([0,1,2,3].map(async w=>{const g=await br.newPage({viewport:{width:640,height:560},deviceScaleFactor:1});await g.setContent('<style>*{margin:0;font-family:Roboto,"DejaVu Sans",Arial,sans-serif}</style><div id=d></div>');for(let i=w;i<N;i+=4){await g.evaluate(h=>{document.getElementById('d').innerHTML=h},page(i/N));await g.screenshot({path:`esc/${String(i).padStart(3,'0')}.png`})}}));await br.close()})();
