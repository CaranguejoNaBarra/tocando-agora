// Base dos clipes feitos à mão para músicas específicas: letras, medidas, granulado e o roteiro de cada um.
// A letra não fica aqui: ela vem do lrclib na hora, e as cenas só usam a posição dos versos e das palavras.
(()=>{
const{junta,limpa,sorte}=LetraViva.kit;
const PR='#070908',BR='#f4f5ec',AM='#f1e14e',MO='#c9ae33',CI='#4fd3d8',ME='#bef7e9',LI='#a98bd0',VE='#c21f38',LA='#f5a63c',RO='#ff5f93';
const W_='#ece7de';
const F={A:"Anton,Impact,sans-serif"},CAP={A:.86};
let med=new Map;const mc=document.createElement('canvas').getContext('2d');
const larg=(s,f)=>{const k=f+s;let v=med.get(k);if(v==null){mc.font=`100px ${F[f]}`;v=mc.measureText(s).width/100;med.set(k,v)}return v};
const li=(a,b,v)=>a+(b-a)*v,ate=(v,a=0,b=1)=>Math.min(b,Math.max(a,v)),sai=v=>1-Math.pow(1-ate(v),3),entra=v=>Math.pow(ate(v),3),mola=v=>{v=ate(v);return 1+2.2*Math.pow(v-1,3)+1.2*Math.pow(v-1,2)};
const RND=(()=>{const r=sorte(77);return Array.from({length:600},r)})(),rn=i=>RND[((i%600)+600)%600];
const txt=(g,s,x,y,z,o={})=>{g.font=`${z}px ${F[o.f||'A']}`;g.textAlign=o.al||'center';g.textBaseline='alphabetic';if(o.o){g.strokeStyle=o.c||W_;g.lineWidth=o.o;g.lineJoin='round';g.strokeText(s,x,y)}else{g.fillStyle=o.c||W_;g.fillText(s,x,y)}};
const em=(g,x,y,f,a=0,sx=1,sy=sx)=>{g.save();g.translate(x,y);if(a)g.rotate(a);g.scale(sx,sy);f();g.restore()};
const cxa=(g,x,y,w,h,c)=>{g.fillStyle=c;g.fillRect(x,y,w,h)};
const jt=(P,a,b)=>limpa(P.slice(a,b).map(p=>p.x.replace(/[()]/g,'')).join(' '));
const gt=(P,a,b)=>P.slice(a,b).map(p=>p.x.replace(/[(),.]/g,'')).join(' ');
const tp=(P,i)=>P[Math.min(i,P.length-1)]?.t??1e9;
const pedaco=(P,a,b)=>{const k='s'+a+'_'+b;return P[k]??=P.slice(a,b).map(p=>({...p}))};
// ---- texturas
let gr=null;const grao=()=>{if(gr)return gr;gr=[0,1,2].map(k=>{const c=document.createElement('canvas');c.width=c.height=160;const g=c.getContext('2d'),d=g.createImageData(160,160),r=sorte(k+5);for(let i=0;i<d.data.length;i+=4){const v=r()*255|0;d.data[i]=d.data[i+1]=d.data[i+2]=v;d.data[i+3]=r()<.5?26:0}g.putImageData(d,0,0);return c});return gr};
const peso=f=>f=='Y'||f=='T'?'900 ':f=='H'?'700 ':'';
// ---- desenhos guardados: palavra rabiscada, desfocada ou espinhada é feita uma vez só
let cofre=new Map;const guarda=(k,w,h,f)=>{let c=cofre.get(k);if(c){cofre.delete(k);cofre.set(k,c);return c}if(cofre.size>90)cofre.delete(cofre.keys().next().value);const e=1.5;c=document.createElement('canvas');c.width=Math.max(1,Math.ceil(w*e));c.height=Math.max(1,Math.ceil(h*e));c.w=w;c.h=h;const g=c.getContext('2d');g.scale(e,e);f(g);cofre.set(k,c);return c};
const letra=(g,s,x,y,z,f,c,o=0)=>{g.font=peso(f)+z+'px '+F[f];g.letterSpacing=f=='R'?z*.06+'px':'0px';g.textAlign='center';g.textBaseline='alphabetic';g.lineJoin='round';if(o){g.strokeStyle=c;g.lineWidth=o;g.strokeText(s,x,y)}else{g.fillStyle=c;g.fillText(s,x,y)}};
let mp=new Map;const mq=document.createElement('canvas').getContext('2d');const lg=(s,f)=>{const k=f+s;let v=mp.get(k);if(v==null){mq.font=peso(f)+'100px '+F[f];mq.letterSpacing=f=='R'?'6px':'0px';v=Math.max(.2,mq.measureText(s).width/100);mp.set(k,v)}return v};
// sprite: centro no meio da palavra. tipos: '' lisa, 'rab' rabiscada, 'met' com espinhos, 'ade' adesivo
const spr=(s,f,z,c,tipo='',b=0,c2=PR)=>{z=Math.round(z);const w=lg(s,f)*z,m=z*.55+b*3,cp=z*CAP[f];return guarda([s,f,z,c,tipo,b,c2].join('|'),w+m*2,cp+m*2,g=>{const x=m+w/2,y=m+cp;if(b)g.filter=`blur(${b*1.5}px)`;
 if(tipo=='rab'){letra(g,s,x,y,z,f,c2+'99',z*.13);for(let i=0;i<4;i++){g.save();g.translate(x,y-cp/2);g.rotate((rn(i+7)-.5)*.045);g.translate((rn(i*3)-.5)*z*.075,(rn(i*5)-.5)*z*.075);letra(g,s,0,cp/2,z*(1+(rn(i*9)-.5)*.05),f,c,z*(.014+.006*i));if(!i)letra(g,s,0,cp/2,z,f,c);g.restore()}}
 else if(tipo=='met'){const ps=[],L=[...s];let X=x-w/2;L.forEach((ch,i)=>{const q=lg(ch,f)*z;for(const d of[-1,1])for(let j=0;j<2;j++){const l=z*(.12+.3*rn(i*7+j*3+d+2)*(i==0||i==L.length-1?1.25:1)),px=X+q*(.25+.5*j),lado=(px-x)/w*l*1.3;ps.push([px,d<0?y-cp*.86:y-cp*.1,lado,d*l*1.15,z*.045])}X+=q});for(const d of[-1,1])for(let j=0;j<3;j++)ps.push([x+d*w*.48,y-cp*(.2+.3*j),d*m*.75*(j==1?1.1:.6),(j-1)*z*-.14,z*.05]);const pinta=(cor,o)=>{g.fillStyle=g.strokeStyle=cor;g.lineWidth=o||1;g.lineJoin='miter';for(const[a,b2,dx,dy,e]of ps){const n=Math.hypot(dx,dy)||1,ux=-dy/n*e,uy=dx/n*e;g.beginPath();g.moveTo(a-ux,b2-uy);g.quadraticCurveTo(a+dx*.35,b2+dy*.5,a+dx,b2+dy);g.quadraticCurveTo(a+dx*.35,b2+dy*.5,a+ux,b2+uy);g.closePath();o?g.stroke():g.fill()}letra(g,s,x,y,z,f,cor,o)};pinta(c2,z*.13);pinta(c,0)}
 else if(tipo=='ade'){g.translate(x,y-cp/2);g.transform(1,0,-.2,1,0,0);letra(g,s,0,cp/2,z,f,PR,z*.34);letra(g,s,0,cp/2,z,f,'#fff',z*.22);const G=g.createLinearGradient(0,-cp/2,0,cp/2);G.addColorStop(0,'#c9b1e6');G.addColorStop(.5,c);G.addColorStop(1,'#7a57a8');letra(g,s,0,cp/2,z,f,G)}
 else if(tipo=='oco'){letra(g,s,x,y,z,f,c2+'aa',z*.09);letra(g,s,x,y,z,f,c,z*.032)}
 else if(tipo=='liso')letra(g,s,x,y,z,f,c);
 else{letra(g,s,x,y,z,f,c2+'b0',z*.1);letra(g,s,x,y,z,f,c)}})};
const poe=(g,c,x,y,sx=1,sy=sx,a=0,al=1)=>{if(al<=.01)return;g.save();g.globalAlpha*=al;g.translate(x,y);if(a)g.rotate(a);g.scale(sx,sy);g.drawImage(c,-c.w/2,-c.h/2,c.w,c.h);g.restore()};
const cabe=(s,f,w,h=1e9)=>Math.min(w/lg(s,f),h/CAP[f]);
// põe as palavras em linhas que enchem uma caixa; f(palavra, segundos desde que foi cantada, número)
const arruma=(P,b,f='A')=>{const k='A'+[f,b.x|0,b.y|0,b.w|0,b.h|0,b.max|0,b.cru].join();if(P[k]&&P[k].m==mp)return P[k];const L=junta(P).map(q=>q.map(p=>({p,s:b.cru?gt([p],0,1):jt([p],0,1)}))),esp=f=='S'?.28:.24;const O=[],gap=b.h*(b.gap??.045);let zs=L.map(l=>Math.min(b.max||1e9,b.w/(l.reduce((a,o)=>a+lg(o.s,f),0)+(l.length-1)*esp)));const ac=L.map((l,i)=>i&&!b.cru&&l.some(o=>/[ÃÕÔÊÂÁÉÍÓÚ]/.test(o.s))?.2:0),tot=zs.reduce((a,z,i)=>a+z*(CAP[f]+ac[i]),0)+gap*(L.length-1),e=Math.min(1,b.h/tot);let y=b.y+(b.h-tot*e)/2;L.forEach((l,i)=>{const z=zs[i]*e,w=l.reduce((a,o)=>a+lg(o.s,f),0)*z+(l.length-1)*esp*z,h=z*CAP[f];y+=z*ac[i];let x=b.x+(b.w-w)/2;for(const o of l){const ow=lg(o.s,f)*z;O.push({...o,x:x+ow/2,y:y+h/2,z,w:ow,h,l:i});x+=ow+esp*z}y+=h+gap*e});O.m=mp;return P[k]=O};
const bloco=(P,t,b,f,fn)=>{if(P.length)arruma(P,b,f).forEach((o,i)=>{const a=t-o.p.t;if(a>-.02)fn(o,Math.max(0,a),i)})};
// ---- jeitos de entrar
const rabisca=(g,c,x,y,v,a=0)=>{if(v<=0)return;if(v>=1)return poe(g,c,x,y,1,1,a);g.save();g.translate(x,y);if(a)g.rotate(a);const X=-c.w/2+c.w*v*1.1;g.beginPath();g.moveTo(-c.w,-c.h);g.lineTo(X+c.h*.2,-c.h);g.lineTo(X-c.h*.2,c.h);g.lineTo(-c.w,c.h);g.clip();g.drawImage(c,-c.w/2,-c.h/2,c.w,c.h);g.restore()};
const foca=(g,s,f,z,c,x,y,v,al=1)=>{v=ate(v);const N=[[0,'']];const b=[z*.16,z*.06,0],i=v<.5?0:1,u=(v<.5?v:v-.5)*2,e=1+(1-v)*.18;if(v<1)poe(g,spr(s,f,z,c,'liso',b[i]),x,y,e,e,0,al*(i?1-u*.9:1-u*.6));poe(g,b[i+1]?spr(s,f,z,c,'liso',b[i+1]):spr(s,f,z,c),x,y,e,e,0,al*u)};
const rastro=(g,c,x,y,v,W,d=1)=>{v=sai(v);const r=1-v;if(r>.01)for(let i=5;i>0;i--)poe(g,c,x-d*W*(r*1.1+i*.09*r),y,1+r*1.6,1,0,.17);poe(g,c,x-d*W*r*1.1,y,1+r*.8,1,0,ate(v*1.4))};
// traço feito à mão, em duas passadas
const traco=(g,p,v,c,l)=>{v=ate(v);if(v<=0)return;g.lineCap=g.lineJoin='round';for(const[k,cor,w]of[[0,PR+'99',l*2],[0,c,l],[1,c,l*.6]]){g.strokeStyle=cor;g.lineWidth=w;g.beginPath();const n=(p.length-1)*v;for(let i=0;i<=Math.ceil(n);i++){let[a,b]=p[Math.min(i,p.length-1)];if(i>n){const q=p[i-1],u=n-i+1;a=li(q[0],a,u);b=li(q[1],b,u)}if(k){a+=(rn(i*3)-.5)*l*2.4;b+=(rn(i*5)-.5)*l*2.4}i?g.lineTo(a,b):g.moveTo(a,b)}g.stroke()}};
const volta=(x,y,rx,ry,n=2.2,s=0)=>Array.from({length:Math.round(26*n)},(_,i)=>{const a=i/26*6.283-1.9,k=1+(rn((i%13)+s)-.5)*.05+Math.floor(i/26)*.055;return[x+Math.cos(a)*rx*k,y+Math.sin(a)*ry*k]});
const riscoX=(x0,y0,x1,y1,n=5,h=16)=>Array.from({length:n*2},(_,i)=>[i%2?x1:x0,li(y0,y1,i/(n*2-1))+(rn(i)-.5)*h]);
// a cara rabiscada: triste (m=-1) ou rindo (m=1)
const cara=(g,x,y,r,v,m,c,l=r*.05)=>{const u=k=>ate(v*3.4-k);traco(g,volta(x,y,r,r*.92),u(0),c,l);for(const d of[-1,1]){const X=x+d*r*.4,Y=y-r*.2,q=r*.17;traco(g,[[X-q,Y-q],[X+q,Y+q]],u(1),c,l);traco(g,[[X+q,Y-q],[X-q,Y+q]],u(1.4),c,l);}traco(g,Array.from({length:13},(_,i)=>{const a=i/12*2-1;return[x+a*r*.52,y+r*.42+m*r*.24*(1-a*a)-m*r*.08+(rn(i+4)-.5)*r*.03]}),u(2.4),c,l*1.2)};
// legenda laranja, igual à do vídeo
const legenda=(g,W,y,P,t,z=W*.07,cor=LA)=>{const L=[];let a=[],w=0;for(const p of P){const s=gt([p],0,1),q=lg(s+' ','H')*z;if(w+q>W*.86&&a.length){L.push(a);a=[];w=0}a.push({p,s,q});w+=q}if(a.length)L.push(a);L.forEach((l,i)=>{let x=W/2-l.reduce((n,o)=>n+o.q,0)/2;for(const o of l){const v=ate((t-o.p.t)/.12);if(v>0)poe(g,spr(o.s,'H',z,cor!=LA||i?cor:'#ffb84f','',0,cor==LA?PR:'#fff4b0'),x+o.q/2-z*.13,y+i*z*1.35,1,1,0,v);x+=o.q}})};
const halo=(g,x,y,r,c,a=1)=>{const G=g.createRadialGradient(x,y,0,x,y,r);G.addColorStop(0,c);G.addColorStop(.25,c+'88');G.addColorStop(1,c+'00');g.globalAlpha=a;g.fillStyle=G;g.fillRect(x-r,y-r,r*2,r*2);g.globalAlpha=1};
const grad=(g,w,h,c,v=1)=>{const G=v?g.createLinearGradient(0,0,0,h):g.createLinearGradient(0,0,w,h);c.forEach((k,i)=>G.addColorStop(i/(c.length-1),k));g.fillStyle=G;g.fillRect(0,0,w,h)};
// o mundo fica num canvas pequeno por baixo das letras e o granulado num quadro por cima: quem estica e junta é a placa de vídeo
let mini=null,capa=null,camada=null;const LM=100;
const monta=(c,W,H)=>{const p=c.parentNode;if(!p||capa&&capa.parentNode==p&&mini.w==W&&mini.h==H)return;mini?.remove();capa?.remove();mini=document.createElement('canvas');mini.className='clipe';mini.w=W;mini.h=H;mini.width=Math.round(W<H?LM:LM*W/H);mini.height=Math.round(mini.width*H/W);mini.g=mini.getContext('2d');capa=document.createElement('div');capa.className='clipe filme';capa.style.setProperty('--grao',`url(${grao()[0].toDataURL()})`);capa.append(document.createElement('i'));c.before(mini);c.after(capa)};
const fd=(x,nome,esc=0)=>{if(x.seco)return;const{W,H,t,k,vid}=x,m=mini.g,w=mini.width,h=mini.height;m.setTransform(1,0,0,1,0,0);m.globalAlpha=1;if(vid<1)x.mundos[nome](m,w,h,t,k,x);if(vid>0&&x.quadro){m.globalAlpha=vid;m.drawImage(x.quadro,0,0,w,h);m.globalAlpha=1}if(x.baque>.02)halo(m,w/2,h*.46,h*.6,x.luz,x.baque*.55);const e=ate(esc+x.escuro*vid,0,.8);if(e)cxa(m,0,0,w,h,`rgba(5,8,7,${e.toFixed(3)})`)};
// placa cheia com as letras vazadas: o fundo aparece por dentro delas
const vaza=(x,cor,f)=>{const{g,W,H}=x,c=g.canvas;if(x.seco)return;camada??=document.createElement('canvas');const e=Math.min(1,c.width/W);const w=Math.round(W*e),h=Math.round(H*e);if(camada.width!=w||camada.height!=h){camada.width=w;camada.height=h}const m=camada.g??=camada.getContext('2d');m.setTransform(e,0,0,e,0,0);m.globalCompositeOperation='source-over';m.globalAlpha=1;m.clearRect(0,0,W,H);cxa(m,0,0,W,H,cor);m.globalCompositeOperation='destination-out';f(m);g.drawImage(camada,0,0,W,H)};
const filme=t=>{const n=t*8|0;if(capa.n!=n){capa.n=n;capa.firstChild.style.transform=`translate(${-rn(n)*90|0}px,${-rn(n+7)*90|0}px)`}};
const letras=(s,f,z)=>{let X=-lg(s,f)*z/2;return[...s].map(c=>{const w=lg(c,f)*z,o={c,x:X+w/2,w};X+=w;return o})};
const arrumaE=(P,a,b,c)=>arruma(pedaco(P,a,b),c);
// ---- vídeo guardado no aparelho (IndexedDB): nunca sai dele. Toca mudo, num canto, e cada quadro é copiado pequeno para o fundo
const loja=(modo,f)=>new Promise((ok,no)=>{const a=indexedDB.open('tocando-videos',1);a.onupgradeneeded=()=>a.result.createObjectStore('v');a.onerror=()=>no(a.error);a.onsuccess=()=>{const t=a.result.transaction('v',modo),q=f(t.objectStore('v'));t.oncomplete=()=>{a.result.close();ok(q.result)};t.onabort=t.onerror=()=>{a.result.close();no(t.error)}}});
const abreVideo=(arq,dur)=>new Promise((ok,no)=>{const v=document.createElement('video'),u=URL.createObjectURL(arq);v.muted=v.defaultMuted=true;v.playsInline=true;v.preload='auto';v.disableRemotePlayback=true;v.className='vfonte';const erro=e=>{clearTimeout(lim);v.onerror=v.onloadedmetadata=null;v.remove();URL.revokeObjectURL(u);no(Error(e))},lim=setTimeout(()=>erro('abrir'),20000);v.onloadedmetadata=()=>{clearTimeout(lim);v.onerror=v.onloadedmetadata=null;Math.abs(v.duration-dur)>12?erro('outro'):ok(v)};v.onerror=()=>erro('abrir');document.body.append(v);v.src=u;v.load()});
const larga=v=>{v.pause();v.remove();URL.revokeObjectURL(v.src);v.removeAttribute('src');v.load()};
// ch: nome no armário; dur: duração do arquivo; desvio: quanto o vídeo começa antes da música; corte: aproximação, lado e altura do enquadramento
const video=({raiz,pos:posM},{ch:CH,dur:DUR,desvio=0,corte=[1,.5,.5]})=>{const pos=()=>posM()+desvio;let v=null,vez=0,rel=0,ant=-1,salto=0,ganho=.12,novo=false;const q=document.createElement('canvas'),g=q.getContext('2d',{alpha:false});let tem=false;
 const solta=()=>{clearInterval(rel);if(v){larga(v);v=null}tem=novo=false};
 const passo=()=>{if(!v)return;const p=pos(),toca=p!=ant&&!document.hidden&&p<v.duration;ant=p;if(!toca){if(!v.paused)v.pause();if(Math.abs(p-v.currentTime)>.4&&!v.seeking&&p<v.duration)v.currentTime=p;return}if(v.paused)v.play().catch(()=>{});if(v.seeking)return;
  const e=p-v.currentTime,n=performance.now();if(Math.abs(e)>.35){if(n-salto<6000&&n-salto>600)ganho=ate(ganho+e*.5,0,1);if(n-salto>600){salto=n;v.currentTime=Math.min(v.duration,p+ganho)}}else v.playbackRate=Math.abs(e)>.04?1+ate(e*.6,-.12,.12):1};
 const usa=x=>{solta();v=x;raiz.before(v);v.currentTime=Math.min(v.duration-.1,Math.max(0,pos()));rel=setInterval(passo,250);passo();const c=()=>{novo=true;v?.requestVideoFrameCallback?.(c)};v.requestVideoFrameCallback?.(c)};
 return{ch:CH,async entra(){const n=++vez;try{const a=await loja('readonly',s=>s.get(CH));if(a&&n==vez){const x=await abreVideo(a,DUR);n==vez?usa(x):larga(x)}}catch(e){console.warn('vídeo',e)}},sai(){vez++;solta()},
  async guarda(arq){const n=++vez,x=await abreVideo(arq,DUR);await loja('readwrite',s=>s.put(arq,CH)).catch(e=>{larga(x);throw e});navigator.storage?.persist?.().catch(()=>{});if(n==vez)usa(x);else larga(x)},
  tem:()=>!!v,vis:()=>v&&(tem||v.readyState>1&&!v.seeking)?1:0,
  quadro(w,h){if(!v)return;if(v.readyState>1&&!v.seeking&&(novo||!tem||!v.requestVideoFrameCallback||q.height!=h)){novo=false;if(q.width!=w||q.height!=h){q.width=w;q.height=h}const k=Math.min(v.videoWidth/w,v.videoHeight/h)*corte[0],a=w*k,b=h*k;g.imageSmoothingQuality='medium';g.drawImage(v,(v.videoWidth-a)*corte[1],(v.videoHeight-b)*corte[2],a,b,0,0,w,h);tem=true}return tem?q:null}}};
const seco=document.createElement('canvas').getContext('2d');seco.canvas.width=seco.canvas.height=2;
// ---- junta tudo: roteiro + cenas + mundos + batida + vídeo viram um clipe
const limpaTudo=()=>{med=new Map;mp=new Map;cofre=new Map};
const fazClipe=({nome,casa,roteiro,cenas:S,mundos,fontes,min,batida:{bt:BT,t0:T0,baques,forca:FO,mudo=[]},video:vi,luz='#fff6c8',escuro=.3,extra})=>{
 let pediu=0;const pedeFontes=()=>{if(pediu)return;pediu=1;const l=document.createElement('link');l.rel='stylesheet';l.href='https://fonts.googleapis.com/css2?'+fontes.map(f=>'family='+f[0].replace(/ /g,'+')+(f[1]?':wght@'+f[1]:'')).join('&')+'&display=swap';l.onload=()=>Promise.all(fontes.map(f=>document.fonts.load(`${f[1]||''} 50px '${f[0]}'`.trim(),'ção'))).then(limpaTudo).catch(()=>{});document.head.append(l)};
 const forca=t=>{let v=0;for(const[s,f]of FO)if(t>=s)v=f;return v};
 LetraViva.clipes.push({nome,casa,limpa:limpaTudo,cenas:S,mundos,roteiro,
  cria(L,api){const V=[];let ult=-1;for(const l of L){let m=-1,d=1;roteiro.forEach(([s],i)=>{if(i>ult&&Math.abs(s-l.t)<d){d=Math.abs(s-l.t);m=i}});if(m<0)continue;const[,c,n=0]=roteiro[m];if(c!='fim'&&!l.P.length)continue;ult=m;V.push({t:l.t,P:l.P,c,n})}if(V.length<min)return null;const u=roteiro.at(-1);if(V.at(-1).c!='fim'&&u[1]=='fim'&&V.at(-1).t<u[0])V.push({t:u[0],P:[],c:'fim',n:0});pedeFontes();const v0=video(api,vi);let vid=0,mt=performance.now();
  return{alfa:true,entra:v0.entra,sai:v0.sai,video:v0,vivo:()=>Math.abs(vid-v0.vis())>.01,desenha(g,W,H,t){const n=performance.now(),dt=Math.min(.1,(n-mt)/1000);mt=n;vid=ate(vid+(v0.vis()>vid?1:-1)*dt/.9*(v0.vis()==vid?0:1));g.setTransform(g.canvas.width/W,0,0,g.canvas.height/H,0,0);g.globalAlpha=1;g.globalCompositeOperation='source-over';g.clearRect(0,0,W,H);let i=V.length-1;while(i>0&&V[i].t>t+.02)i--;monta(g.canvas,W,H);const v=V[i],b=Math.max(0,(t-T0)/BT),baque=baques.reduce((a,s)=>t>=s?Math.exp(-(t-s)*2.6):a,0),quadro=v0.quadro(mini.width,mini.height),x={g,W,H,t,vid,mundos,luz,escuro,baque,quadro,titulo:L.titulo.toUpperCase(),q:Math.max(0,t-v.t),d:(V[i+1]?.t??v.t+2)-v.t,P:v.P,n:v.n,b,k:Math.exp(-(b%1)*5)*forca(t),...extra?.(t)};g.save();try{S[v.c](x)}finally{g.restore()}g.globalAlpha=1;const s0=mudo.reduce((a,[i,f])=>Math.max(a,t<f?ate((t-i)/.12):0),0);if(s0)cxa(g,0,0,W,H,`rgba(3,4,4,${s0*.9})`);filme(t);// o som some um instante antes do último baque

   // letras do verso seguinte ficam prontas antes da hora, um pedacinho por quadro
   const u=V[i+1];if(u&&u.P.length){if(u.r==null||u.rm!=mp||u.rw!=W){u.r=0;u.rm=mp;u.rw=W}if(u.r<u.P.length*2){const p=u.P[u.r>>1],T=p.t+(u.r&1?.3:.03);u.r++;seco.setTransform(1,0,0,1,0,0);seco.save();try{S[u.c]({...x,g:seco,seco:1,t:T,q:T-u.t,d:(V[i+2]?.t??u.t+2)-u.t,P:u.P,n:u.n})}catch{}finally{seco.restore()}}}return v.c}}}
 });
};
// ---- roteiro: segundo de cada verso e a cena dele
const HOOK=(a,b,c,d,n)=>[[a,'estrada',n],[b,'vazia',n],[c,'recorte',n],[d,'chorar',n]];
const OUTRA=[[.58,'abre'],[7.36,'abre2'],...HOOK(9.93,12.13,15.14,17.87,0),[19.65,'adesivo'],[21.89,'fumaca'],[24.08,'fresta'],[26.93,'risca'],[29.16,'semana'],[31.8,'onda'],[34.27,'mosaico'],[36.58,'peixe'],[37.61,'cromo'],[39.97,'faixas'],[42.5,'facul'],[45.05,'galera'],[47.54,'letreiro'],[50.25,'anime'],[52.67,'metal'],[55.17,'mente'],[57.54,'bebado'],
...HOOK(60.57,62.47,65.48,68.34,1),...HOOK(70.83,72.78,75.76,78.43,2),...HOOK(81.07,82.82,85.86,88.6,3),...HOOK(91.07,92.93,95.96,98.66,4),[100.21,'colagem',0],[103.39,'colagem',1],[105.63,'colagem',2],[108.22,'colagem',3],[111.67,'sinal',0],[113.92,'olho',0],[118.23,'fatal',0],[121.64,'sinal',1],[124.23,'olho',1],[128.29,'fatal',1],[130.49,'fim']];
LetraViva.clipes.kit={F,CAP,larg,li,ate,sai,entra,mola,rn,txt,em,cxa,jt,gt,tp,pedaco,grao,OUTRA,PR,BR,AM,MO,CI,ME,LI,VE,LA,RO,guarda,letra,lg,spr,poe,cabe,arruma,arrumaE,bloco,rabisca,foca,rastro,traco,volta,riscoX,cara,legenda,halo,grad,fd,vaza,letras,fazClipe};
})();
