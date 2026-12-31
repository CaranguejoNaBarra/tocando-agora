// Base dos clipes feitos à mão para músicas específicas: letras, medidas, granulado e o roteiro de cada um.
// A letra não fica aqui: ela vem do lrclib na hora, e as cenas só usam a posição dos versos e das palavras.
(()=>{
const{junta,limpa,sorte}=LetraViva.kit;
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
// ---- roteiro: segundo de cada verso e a cena dele
const HOOK=(a,b,c,d,n)=>[[a,'estrada',n],[b,'vazia',n],[c,'recorte',n],[d,'chorar',n]];
const OUTRA=[[.58,'abre'],[7.36,'abre2'],...HOOK(9.93,12.13,15.14,17.87,0),[19.65,'adesivo'],[21.89,'fumaca'],[24.08,'fresta'],[26.93,'risca'],[29.16,'semana'],[31.8,'onda'],[34.27,'mosaico'],[36.58,'peixe'],[37.61,'cromo'],[39.97,'faixas'],[42.5,'facul'],[45.05,'galera'],[47.54,'letreiro'],[50.25,'anime'],[52.67,'metal'],[55.17,'mente'],[57.54,'bebado'],
...HOOK(60.57,62.47,65.48,68.34,1),...HOOK(70.83,72.78,75.76,78.43,2),...HOOK(81.07,82.82,85.86,88.6,3),...HOOK(91.07,92.93,95.96,98.66,4),[100.21,'colagem',0],[103.39,'colagem',1],[105.63,'colagem',2],[108.22,'colagem',3],[111.67,'sinal',0],[113.92,'olho',0],[118.23,'fatal',0],[121.64,'sinal',1],[124.23,'olho',1],[128.29,'fatal',1],[130.49,'fim']];
LetraViva.clipes.kit={F,CAP,larg,li,ate,sai,entra,mola,rn,txt,em,cxa,jt,gt,tp,pedaco,grao,OUTRA,zera:()=>med=new Map};
})();
