// Letra animada. Cada movimento é uma cena: recebe as palavras da linha e sabe pôr cada uma na tela (entra) e tirar tudo (sai).
// Para criar outro, basta acrescentar em MOVIMENTOS: {nome, antes: segundos de antecedência, monta(cena) => {entra(k, dur), fim?(), sai()}}
window.LetraViva=(()=>{
const calmo=matchMedia('(prefers-reduced-motion:reduce)').matches,cv=document.createElement('canvas').getContext('2d');
const novo=(c,pai,x)=>{const e=document.createElement('div');e.className=c;if(x!=null)e.textContent=x;pai.append(e);return e};
const anima=(e,f,o)=>e.animate(f,{fill:'both',...o,...(calmo?{duration:1,delay:0}:{})});
const sorte=s=>()=>{s=s+0x6D2B79F5|0;let t=Math.imul(s^s>>>15,1|s);t=t+Math.imul(t^t>>>7,61|t)^t;return((t^t>>>14)>>>0)/4294967296};
const MOLA='cubic-bezier(.2,1.35,.35,1)',FORA='cubic-bezier(.16,1,.3,1)',CAI='cubic-bezier(.55,0,1,.6)';

// texto em Anton recortado bem rente às letras, que pode ser esticado para qualquer tamanho
const recorta=(t,cls='')=>{cv.font='400 200px Anton,Impact,sans-serif';const m=cv.measureText(t),l=m.actualBoundingBoxLeft,w=Math.max(20,l+m.actualBoundingBoxRight),a=m.actualBoundingBoxAscent,h=Math.max(20,a+m.actualBoundingBoxDescent);
 const s=document.createElementNS('http://www.w3.org/2000/svg','svg'),x=document.createElementNS(s.namespaceURI,'text');s.setAttribute('viewBox',`0 0 ${w} ${h}`);s.setAttribute('preserveAspectRatio','none');s.setAttribute('class','rec '+cls);x.setAttribute('x',l);x.setAttribute('y',a);x.textContent=t;s.append(x);return{s,r:w/h}};
const poe=(e,x,y,w,h)=>Object.assign(e.style,{left:x+'px',top:y+'px',width:w+'px',height:h+'px'});

// palavras curtinhas ("o", "de", "que") andam grudadas na seguinte, senão piscam rápido demais
const LIGA=new Set('o a os as um uma uns de do da dos das em no na nos nas num numa e é que se eu tu me te lhe por pra pro com sem ao à aos às ou mas já só tá the an and of to in on at is it i im my me we be so or for a as if el la los las un una y en mi tu su con por'.split(' '));
const junta=P=>{const g=[];let a=[];P.forEach((p,k)=>{a.push(p);if(!LIGA.has(p.x.toLowerCase().replace(/[^\p{L}\p{N}]/gu,''))||a.length>2||k==P.length-1){g.push(a);a=[]}});if(g.length>1&&g.at(-1).length+g.at(-2).length<4&&g.at(-1).every(p=>p.x.length<3))g[g.length-2].push(...g.pop());return g};
// as cenas em grupos recebem k em palavras e só agem quando o grupo começa
const porGrupo=(G,f)=>{const ini=[];let n=0;for(const g of G){ini.push(n);n+=g.length}return(k,d)=>{const i=ini.indexOf(k);if(i>=0)f(i,d*G[i].length)}};
const limpa=t=>t.toLocaleUpperCase('pt-BR').replace(/^[^\p{L}\p{N}]+|[,.;:"”)\]]+$/gu,'')||t;

const MOVIMENTOS=[
{nome:'Pancada',antes:.07,monta({palco,P,W,H,r}){ // uma palavra enorme por vez, que bate na tela
 const G=junta(P),forte=G.reduce((a,g,i)=>g.at(-1).x.length>G[a].at(-1).x.length?i:a,0);let ant=null;const luz=novo('luz',palco);
 return{entra:porGrupo(G,(i,d)=>{const g=G[i],b=novo('pan',palco),grande=recorta(limpa(g.at(-1).x)),w=W*.88,h=Math.min(H*.42,Math.max(w/grande.r,H*.17)),lw=Math.min(w,h*grande.r*1.15),peq=g.slice(0,-1).map(p=>limpa(p.x)).join(' '),inv=i==forte&&G.length>2;
  poe(grande.s,-lw/2,-h/2,lw,h);b.append(grande.s);if(peq){const s=recorta(peq),sh=Math.min(H*.07,lw*.8/s.r);poe(s.s,-lw/2,-h/2-sh-14,sh*s.r,sh);b.append(s.s)}
  b.classList.toggle('inv',inv);anima(luz,{opacity:inv?[0,1]:[getComputedStyle(luz).opacity,0]},{duration:inv?70:200});
  const giro=(r()-.5)*9;anima(b,[{transform:`rotate(${giro*2.4}deg) scale(2.7)`,opacity:0},{opacity:1,offset:.4},{transform:`rotate(${giro}deg) scale(.93)`,offset:.55},{transform:`rotate(${giro}deg) scale(1)`}],{duration:230,easing:'cubic-bezier(.5,0,.8,1)'}).onfinish=()=>anima(b,{transform:[`rotate(${giro}deg) scale(1)`,`rotate(${giro*.4}deg) scale(1.07)`]},{duration:Math.max(500,d*1000+500),easing:'linear'});
  if(ant){const v=ant;anima(v,{transform:[getComputedStyle(v).transform,`translateY(${i%2?-H*.55:H*.55}px) rotate(${-giro*3}deg) scale(.55)`],opacity:[1,0]},{duration:210,easing:CAI}).onfinish=()=>v.remove()}ant=b;}),
  sai(){anima(luz,{opacity:0},{duration:200});if(ant)anima(ant,{transform:[getComputedStyle(ant).transform,'scale(4)'],opacity:[1,0]},{duration:260,easing:CAI})}}}},

{nome:'Quica',antes:.24,monta({palco,P,W,H,r}){ // letras caem do alto, amassam no chão e quicam
 const n=P.reduce((a,p)=>a+p.x.length+1,0);cv.font='800 100px Figtree,sans-serif';const maior=Math.max(...P.map(p=>cv.measureText(p.x).width/100)),fs=Math.min(Math.max(30,Math.sqrt(W*H*.36/(n*.66))),W*.86/maior,W*.25);
 const q=novo('qui',palco);q.style.fontSize=fs+'px';const pal=P.map(p=>{const e=novo('plv',q);const L=[...p.x].map(c=>novo('ltr',e,c));q.append(' ');return{e,L}});let ult=null;
 return{entra(k){const p=pal[k];p.e.classList.add('at');ult?.e.classList.remove('at');
   if(ult)pal.slice(0,k).forEach((v,j)=>anima(v.e,{transform:['none',`translateY(${-fs*.11/(k-j)}px)`,'none']},{duration:260,delay:250,easing:'ease-out',fill:'none'}));ult=p;
   p.L.forEach((l,j)=>{const g=(r()-.5)*70;anima(l,[{transform:`translateY(${-H*.75}px) rotate(${g}deg)`,opacity:1,easing:CAI},{transform:'translateY(14%) scale(1.3,.62)',opacity:1,offset:.4,easing:'cubic-bezier(.2,.7,.4,1)'},{transform:`translateY(-34%) scale(.92,1.12) rotate(${-g*.12}deg)`,offset:.6,easing:'cubic-bezier(.6,0,.8,.4)'},{transform:'translateY(6%) scale(1.12,.86)',offset:.78,easing:'ease-out'},{transform:'translateY(-6%) scale(.98,1.03)',offset:.89},{transform:'none',opacity:1}],{duration:640,delay:j*26})})},
  sai(){pal.forEach(p=>p.L.forEach(l=>anima(l,{transform:['none',`translate(${(r()-.5)*W*.4}px,${H}px) rotate(${(r()-.5)*420}deg)`]},{duration:480+r()*170,delay:r()*110,easing:CAI})))}}}},

{nome:'Câmera',antes:.2,monta({palco,P,W,H,r}){ // a frase é um mapa e a câmera voa de palavra em palavra
 const m=novo('mundo',palco),fs=80,C=[],bate=b=>C.some(c=>Math.abs(c.x-b.x)<(c.bw+b.bw)/2+14&&Math.abs(c.y-b.y)<(c.bh+b.bh)/2+8);
 P.forEach((p,k)=>{const e=novo('cam',m,p.x),f=p.x.length<4?.55+r()*.35:.85+r()*.75;e.style.fontSize=fs*f+'px';const w=e.offsetWidth,h=e.offsetHeight*.86,a=k&&w>h*1.6&&r()<.3?(r()<.5?90:-90):0,bw=a?h:w,bh=a?w:h,v=C.at(-1);let b={x:0,y:0,bw,bh,a,w,h,e};
  if(v){const op=[[(v.bw+bw)/2+20,(v.bh-bh)/2*(r()<.5?1:-1)],[(bw-v.bw)/2+(r()-.3)*60,(v.bh+bh)/2+12],[-(v.bw+bw)/2-20,(v.bh+bh)/4],[(v.bw-bw)/2,-(v.bh+bh)/2-12]];// fica com o lugar que deixa a frase inteira mais parecida com o formato da tela
   let melhor=1/0,cand=b;for(let z=1;z<9&&melhor==1/0;z+=.5)for(const[x,y]of op){const t={...b,x:v.x+x*z,y:v.y+y*z};if(bate(t))continue;const T=[...C,t],lx=Math.max(...T.map(c=>c.x+c.bw/2))-Math.min(...T.map(c=>c.x-c.bw/2)),ly=Math.max(...T.map(c=>c.y+c.bh/2))-Math.min(...T.map(c=>c.y-c.bh/2)),n=Math.max(lx/W,ly/(H*.72))*(1+r()*.12);if(n<melhor){melhor=n;cand=t}}b=cand}
  C.push(b);e.style.transform=`translate(${b.x-w/2}px,${b.y-e.offsetHeight/2}px) rotate(${a}deg)`});
 let onde=null;const voa=(x,y,s,g,ms)=>{const para=`translate(${W/2}px,${H/2}px) scale(${s}) rotate(${g}deg) translate(${-x}px,${-y}px)`,de=onde?getComputedStyle(m).transform:`translate(${W/2}px,${H/2}px) scale(${s*2.2}) rotate(${g+14}deg) translate(${-x}px,${-y}px)`;anima(m,{transform:[de,para]},{duration:ms,easing:onde?'cubic-bezier(.45,.05,.15,1.06)':FORA});onde=para};
 const x0=Math.min(...C.map(c=>c.x-c.bw/2)),x1=Math.max(...C.map(c=>c.x+c.bw/2)),y0=Math.min(...C.map(c=>c.y-c.bh/2)),y1=Math.max(...C.map(c=>c.y+c.bh/2));
 return{entra(k,d){C.forEach((c,j)=>{c.e.classList.toggle('at',j==k);c.e.classList.toggle('ja',j<k)});const c=C[k],s=Math.min(W*.8/c.w,H*.3/c.h,2.6);voa(c.x,c.y,s,-c.a+(r()-.5)*10,Math.min(520,Math.max(260,d*850)));anima(c.e,{scale:[.8,1.12,1]},{duration:420,delay:90,easing:'ease-out',fill:'none'})},
  fim(){C.forEach(c=>{c.e.classList.remove('at');c.e.classList.add('ja')});voa((x0+x1)/2,(y0+y1)/2,Math.min(W*.88/(x1-x0),H*.62/(y1-y0),1.8),0,800)},
  sai(){anima(m,{transform:[getComputedStyle(m).transform,`translate(${W/2}px,${H/2}px) scale(.05) rotate(-50deg)`],opacity:[1,0]},{duration:380,easing:CAI})}}}},

{nome:'Sanfona',antes:.1,monta({palco,P,W,H}){ // a tela é um cartaz: a palavra cantada estica e aperta as outras
 let G=junta(P);while(G.length>6){let m=0;for(let i=1;i<G.length-1;i++)if(G[i].length+G[i+1].length<G[m].length+G[m+1].length)m=i;G.splice(m,2,[...G[m],...G[m+1]])}
 const lw=W*.9,tot=H*.8,gap=H*.012,B=200,L=G.map(g=>{const t=recorta(limpa(g.map(p=>p.x).join(' ')),'san');poe(t.s,W*.05,0,lw,B);t.s.style.transform=`translateY(${H*1.05}px) scaleY(0)`;palco.append(t.s);return{...t,y:H*1.05,z:0}});
 const arruma=(n,at,ms)=>{const q=n+1,util=tot-gap*n,nat=i=>lw/L[i].r;let hs=L.map((l,i)=>i>n?0:at<0?util/q:q==1?Math.min(util*.62,nat(i)*2.4):i==at?util*(q==2?.68:.54):util*(q==2?.32:.46/(q-1)));if(at<0)hs=hs.map((h,i)=>i>n?0:Math.min(h,nat(i)*3));let y=(H-hs.reduce((a,b)=>a+b,0)-gap*n)/2;
  L.forEach((l,i)=>{if(i>n)return;const de=l.s.style.transform;l.s.classList.toggle('at',i==at);l.s.style.transform=`translateY(${y}px) scaleY(${hs[i]/B})`;const daqui=getComputedStyle(l.s).transform;anima(l.s,{transform:[l.a?l.agora():de,l.s.style.transform]},{duration:ms,easing:MOLA});l.a=1;const alvo=l.s;l.agora=()=>getComputedStyle(alvo).transform;y+=hs[i]+gap})};
 return{entra:porGrupo(G,(i,d)=>arruma(i,i,Math.min(520,Math.max(300,d*900)))),fim(){arruma(L.length-1,-1,650)},
  sai(){L.forEach((l,i)=>anima(l.s,{transform:[getComputedStyle(l.s).transform,`translate(${i%2?W*1.1:-W*1.1}px,${H*.1+i*H*.8/L.length}px) scaleY(${H*.1/B})`]},{duration:360,delay:i*28,easing:CAI}))}}}},

{nome:'Eco',antes:.09,monta({palco,P,W,H,r}){ // a palavra no meio espalha cópias de contorno para cima e para baixo
 const G=junta(P);let ant=null;const fecha=(c,ms)=>{c.forEach(({e,j,h})=>{anima(e,{transform:[getComputedStyle(e).transform,`translateY(${j?0:-h*.2}px) scaleY(.05)`],opacity:[getComputedStyle(e).opacity,0]},{duration:ms,easing:CAI}).onfinish=()=>e.remove()})};
 return{entra:porGrupo(G,(i,d)=>{if(ant)fecha(ant,150);const t=limpa(G[i].map(p=>p.x).join(' ')),q=recorta(t),w=Math.min(W*.86,H*.3*q.r),h=Math.min(Math.max(w/q.r,H*.085),H*.3),N=Math.min(6,Math.ceil(H*.5/(h*1.13))),lado=(r()<.5?-1:1)*W*.028,c=[];
   for(let j=N;j>=-N;j--){if(!j)continue;c.push([j])}c.push([0]);
   ant=c.map(([j])=>{const{s}=recorta(t,j?'eco':'meio');poe(s,(W-w)/2,(H-h)/2,w,h);palco.append(s);const a=Math.abs(j),y=j*h*1.13,op=j?Math.max(.1,.8-a*.13):1;
    if(j){anima(s,{transform:['translateY(0) scaleY(.6)',`translate(${j*lado}px,${y*1.16}px)`,`translate(${j*lado}px,${y}px)`],opacity:[0,op,op]},{duration:520,delay:40+a*34,easing:FORA})}
    else anima(s,{transform:['scale(1.25,.1)','scale(.97,1.14)','none'],opacity:[0,1,1]},{duration:330,easing:'ease-out'});return{e:s,j,h}})}),
  sai(){if(ant)ant.forEach(({e,j})=>anima(e,{transform:[getComputedStyle(e).transform,`translateX(${(j%2?1:-1)*W*1.2}px)`]},{duration:380,delay:Math.abs(j)*20,easing:CAI}))}}}}
];

// quanto dura cada palavra: a letra só diz quando a linha começa, então divide o tempo pelas sílabas
const silabas=x=>Math.max(1,(x.match(/[aeiouáàâãéêíóôõúüy]+/gi)||[]).length);
const divide=(t,fim,x)=>{const w=x.split(/\s+/).filter(p=>/[\p{L}\p{N}]/u.test(p)),pes=w.map(p=>silabas(p)+.55),s=pes.reduce((a,b)=>a+b,0),canta=Math.min((fim-t)*.88,Math.max(s*.3,1));let a=t;return w.map((p,i)=>{const d=canta*pes[i]/s,o={x:p,t:a,d};a+=d;return o})};

// as medidas dependem das fontes: espera por elas, mas não para sempre
let pedidas=null;const fontes=()=>pedidas??=Promise.race([Promise.all([document.fonts.load('200px Anton','AÇÃO'),document.fonts.load('800 80px Figtree','ação')]).catch(()=>{}),new Promise(r=>setTimeout(r,2500))]);
const fabrica=(raiz,{pos,aoMudar})=>{
 let V=null,semente=1,fixo=-1,ligada=false,linha=-2,cena=null,palco=null,volta=0,saco=[],mostra=0,clipe=null,tela=null,feito=-1;
 const troca=()=>{const c=cena,v=palco;cena=null;palco=null;if(v){try{c?.o.sai()}catch{}anima(v,{opacity:[1,0]},{duration:260,delay:110,easing:'ease-in'});setTimeout(()=>v.remove(),700)}};
 const cria=()=>{palco=novo('cena',raiz);return palco};
 const recado=(t,s)=>{troca();const e=novo('recado',cria());novo('',e,t);if(s)novo('peq',e,s);anima(e,{opacity:[0,1],transform:['scale(.86)','none']},{duration:600,easing:FORA});aoMudar(null)};
 // sorteia sem repetir: só volta um movimento depois que todos os outros passaram
 let vez=0;const escolhe=P=>{if(fixo>=0)return MOVIMENTOS[fixo];for(let q=0;q<MOVIMENTOS.length;q++){if(!saco.length){const r=sorte(semente+vez++);saco=MOVIMENTOS.map(m=>[r(),m]).sort((a,b)=>a[0]-b[0]).map(x=>x[1])}const k=saco.findIndex(m=>!(m.min>P.length));if(k>=0)return saco.splice(k,1)[0];saco=[]}return MOVIMENTOS[0]};
 // parte a linha: palavra da biblioteca ganha a tela só para ela, o resto vai num movimento genérico
 const parte=(L,ult)=>{const P=L.P,T=[];if(!P.length)return[{t:L.t,fim:L.fim,P}];if(fixo>=0)return[{t:P[0].t,fim:L.fim,P}];
  const dur=k=>(P[k+1]?.t??Math.min(L.fim,P[k].t+2.5))-P[k].t;const nota=x=>Math.min(x.d,.8)+(/^(aneis|luz|nada|exclama|interroga|papel|poeira|faisca)$/.test(x.v.d)?0:.35)-(fabrica.fraca?.(P[x.k].x)?2:0);let c=P.map((p,k)=>({k,v:fabrica.palavra(p.x),d:dur(k)})).filter(x=>x.v&&x.d>=.34).sort((a,b)=>nota(b)-nota(a)||b.k-a.k),us=[];
  for(const x of c)if(us.length<Math.max(1,Math.round(P.length/4.5))&&us.every(u=>Math.abs(u.k-x.k)>2))us.push(x);us.sort((a,b)=>a.k-b.k);
  let i=0;for(const u of us){let j=u.k;while(j>i&&u.k-j<3&&LIGA.has(P[j-1].x.toLowerCase()))j--;if(j-i==1&&u.k-j<3)j=i;if(j>i)T.push({P:P.slice(i,j)});T.push({P:P.slice(j,u.k+1),v:u.v});i=u.k+1}if(i<P.length)T.push({P:P.slice(i)});
  T.forEach((t,k)=>{t.t=t.P[0].t;t.fim=T[k+1]?.P[0].t??L.fim});return T};
 let linhas=null;const prepara=()=>{saco=[];vez=0;V=linhas&&linhas.flatMap(l=>parte(l));linha=-2};
 const mov=t=>t.m??=t.v?fabrica.cenaPalavra(t.v):t.P.length?escolhe(t.P):{antes:0};
 // música com clipe próprio: um canvas só, desenhado conforme o tempo
 const pintaClipe=()=>{const W=raiz.clientWidth,H=raiz.clientHeight,p=pos()+.08;if(!tela?.isConnected){troca();aoMudar(null);tela=document.createElement('canvas');tela.className='clipe';const e=Math.min(devicePixelRatio||1,1.6);tela.width=W*e;tela.height=H*e;cria().append(tela);feito=-1}if(p==feito&&!clipe.vivo?.())return;feito=p;clipe.desenha(tela.g??=tela.getContext('2d',{alpha:!!clipe.alfa}),W,H,p);
  // celular mais fraco: se os quadros demoram, baixa a resolução
  const a=performance.now(),q=a-(tela.a||a);tela.a=a;if(q<120){tela.l=(tela.l||0)+(q>27);if((tela.n=(tela.n||0)+1)>=60){if(tela.l>25&&tela.width>W*.8){tela.width=Math.round(tela.width*.75);tela.height=Math.round(tela.height*.75)}tela.n=tela.l=0}}};
 const quadro=n=>{if(!ligada||n<volta)return;volta=n;requestAnimationFrame(quadro);if(clipe&&!mostra){try{pintaClipe();return}catch(e){console.error(e);clipe=null;linha=-2}}if(!V)return;const p=mostra?(performance.now()-mostra)/1000:pos()+.1;let i=linha>=0&&V[linha]&&V[linha].t-1<=p?linha:-1;while(i+1<V.length&&V[i+1].t-mov(V[i+1]).antes<=p)i++;
  if(i!=linha){linha=i;const L=V[i];if(!L)recado(V.titulo||linhas.titulo,linhas.artista);else if(!L.P.length)recado('♪');else{troca();const W=raiz.clientWidth,H=raiz.clientHeight,m=mov(L);cria();cena={L,m,k:-1,fim:0,o:m.monta({palco,P:L.P,W,H,r:sorte(semente+i*31)})};aoMudar(L.v?'“'+L.P.at(-1).x.replace(/[^\p{L}\p{N}-]/gu,'').toLowerCase()+'”':MOVIMENTOS.indexOf(m)+1+' · '+m.nome)}}
  if(!cena)return;const{L,m}=cena,q=p+m.antes;while(cena.k+1<L.P.length&&L.P[cena.k+1].t<=q){cena.k++;cena.o.entra(cena.k,L.P[cena.k].d)}
  const u=L.P.at(-1);if(!cena.fim&&cena.k==L.P.length-1&&p>u.t+u.d+.15&&L.fim-p>.7){cena.fim=1;cena.o.fim?.()}};
 let guard=null,musica=null,gosto='';
 // a mesma música pode ter mais de um clipe: vale o escolhido, senão o mais novo
 const opcoes=()=>calmo||!musica?[]:fabrica.clipes.filter(c=>c.casa(musica));
 const largaClipe=()=>{clipe?.sai?.();clipe=null;if(tela){tela.remove();tela=null}};
 const escolheClipe=()=>{largaClipe();const o=opcoes(),c=o.find(c=>c.nome==gosto)||o.at(-1);clipe=c?.cria(linhas,{raiz,pos})||null;if(clipe){clipe.nome=c.nome;if(ligada)clipe.entra?.()}};
 return{nomes:MOVIMENTOS.map(m=>m.nome),
  clipes:()=>clipe?opcoes().map(c=>c.nome):[],qual:()=>clipe?.nome,prefere(n){gosto=n;if(clipe&&n!=clipe.nome){escolheClipe();linha=-2}},
  letra(v,m,dur){largaClipe();linhas=v&&v.map(([t,x],i)=>({t,fim:v[i+1]?.[0]??dur??t+6,P:divide(t,v[i+1]?.[0]??Math.min(dur||t+6,t+8),x||'')}));if(linhas){linhas.titulo=m.t;linhas.artista=m.a;musica=m;escolheClipe();semente=[...m.t+m.a].reduce((a,c)=>a*31+c.codePointAt(0)|0,7)}if(mostra){guard=linhas}else prepara()},
  aviso(t){largaClipe();musica=null;linhas=null;guard=null;if(mostra)return;V=null;linha=-2;recado(t)},
  usa(n){if(mostra){mostra=0;linhas=guard}fixo=n;prepara();if(!linhas)recado('Nenhuma letra para animar agora.')},
  // passa as palavras da biblioteca uma atrás da outra, sem precisar de música
  desfile(lista,s=1.9){if(!mostra)guard=linhas;mostra=performance.now();fixo=-1;V=lista.map((x,i)=>({t:.3+i*s,fim:.3+(i+1)*s,P:[{x,t:.3+i*s,d:s*.6}],v:fabrica.palavra(x)}));linhas={titulo:'♪'};linha=-2},
  liga(v){if(v==ligada)return;ligada=v;linha=-2;if(v){clipe?.entra?.();fontes().then(()=>{linha=-2;requestAnimationFrame(quadro)})}else{clipe?.sai?.();if(mostra){mostra=0;linhas=guard;prepara()}cena=palco=null;raiz.replaceChildren()}},refaz(){linha=-2;if(tela){troca();tela=null}}}};
fabrica.kit={novo,anima,recorta,poe,junta,porGrupo,limpa,sorte,silabas,LIGA,cv,calmo,MOLA,FORA,CAI};fabrica.MOVIMENTOS=MOVIMENTOS;fabrica.palavra=()=>null;fabrica.clipes=[];return fabrica})();
