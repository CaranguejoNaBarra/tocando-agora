// Biblioteca de palavras com movimento pensado: cada linha é "palavras | gesto | desenho | cor".
// gesto = como a palavra se mexe; desenho = o que aparece em volta; cor = clima da tela.
(()=>{
const{novo,anima,recorta,poe,limpa,LIGA,cv,calmo,MOLA,FORA,CAI,sorte}=LetraViva.kit;
const CORES={ // fundo de cima, fundo de baixo, palavra, desenho
azul:['#0b2a5b','#1677c9','#eaf6ff','#8fd0ff'],mar:['#04364a','#0fa3b1','#f2fffb','#9ff0e4'],noite:['#070a24','#2a2360','#fff6d6','#f7e6a1'],fogo:['#3a0502','#d9480f','#fff0c2','#ffb02e'],sol:['#ff9f1c','#ffd84d','#5a1f00','#fff3c4'],
rosa:['#8a1248','#ff6fa5','#fff','#ffd0e2'],sangue:['#2b0008','#a4001d','#ffe3e3','#ff5a6e'],verde:['#06351f','#2f9e57','#f3ffe9','#b7f08c'],gelo:['#9fd8ef','#e8f8ff','#0c3d5c','#fff'],cinza:['#22252c','#5a606c','#f2f3f5','#b9c0cc'],
preto:['#000','#17131d','#fff','#6b6478'],roxo:['#1f0b45','#7a35c9','#f6eaff','#d3a4ff'],ouro:['#3d2600','#b67a06','#fff3c0','#ffd447'],terra:['#3a1f10','#9c5a2c','#fff1dd','#e3b27c'],branco:['#dfe3ea','#ffffff','#1c1420','#8d95a5'],neon:['#0b0220','#2a0a52','#7dffcf','#ff3fd8'],ceu:['#3f9be8','#bfe6ff','#0b2f55','#fff'],festa:['#4a0d67','#ff5a5f','#fff','#ffe14d']};
const TAU=Math.PI*2;
// ---------- desenhos num canvas só. Cada um recebe g (pincel), t (s), W, H, r (sorteio fixo por peça), c (cor)
const N=(n,f)=>o=>{for(let i=0;i<n;i++)f(o,i,o.R[i*4%400],o.R[(i*4+1)%400],o.R[(i*4+2)%400],o.R[(i*4+3)%400])};
const cor=(g,x,y,s)=>{g.beginPath();g.moveTo(x,y+s*.9);g.bezierCurveTo(x-s*1.4,y,x-s*.8,y-s,x,y-s*.3);g.bezierCurveTo(x+s*.8,y-s,x+s*1.4,y,x,y+s*.9);g.fill()};
const estrela=(g,x,y,s,p=5,q=.42)=>{g.beginPath();for(let i=0;i<p*2;i++){const a=i*Math.PI/p-Math.PI/2,k=i%2?s*q:s;g.lineTo(x+Math.cos(a)*k,y+Math.sin(a)*k)}g.fill()};
const bola=(g,x,y,s)=>{g.beginPath();g.arc(x,y,Math.max(0,s),0,TAU);g.fill()},aro=(g,x,y,s,l)=>{g.lineWidth=l;g.beginPath();g.arc(x,y,Math.max(0,s),0,TAU);g.stroke()};
const risco=(g,a,b,c,d,l)=>{g.lineWidth=l;g.beginPath();g.moveTo(a,b);g.lineTo(c,d);g.stroke()};
const gira=(g,x,y,a,f)=>{g.save();g.translate(x,y);g.rotate(a);f();g.restore()};
const laç=(v,m)=>((v%m)+m)%m,sai=t=>1-Math.pow(1-Math.min(1,t),3);
const cai=(n,f,v=1,s=30)=>N(n,(o,i,a,b,c,d)=>f(o,a*o.W+Math.sin(o.t*2+i)*s*c,laç(b*o.H*1.2+o.t*o.H*(.3+c*.4)*v,o.H*1.2)-o.H*.1,c,d,i));
const estoura=(n,f,v=1)=>N(n,(o,i,a,b,c,d)=>{const k=sai(o.t*.9),g=a*TAU,l=(.15+b*.8)*o.W*v*k;f(o,o.W/2+Math.cos(g)*l,o.H/2+Math.sin(g)*l+o.t*o.t*60,c,d,1-Math.min(1,o.t/2.6))});
const DES={
nada(){},
chuva:N(70,({g,W,H,t},i,a,b,c)=>{g.globalAlpha=.25+c*.5;const y=laç(b*H+t*H*(1.3+c),H*1.1);risco(g,a*W*1.2-y*.12,y-24-c*22,a*W*1.2-y*.12-4,y,1.5+c)}),
temporal:o=>{DES.chuva(o);const{g,W,H,t}=o,k=t%1.6;if(k<.5){g.globalAlpha=.9*(1-k*2);g.lineWidth=5;g.beginPath();g.moveTo(W*.7,0);for(const[x,y]of[[.6,.14],[.72,.17],[.55,.33],[.66,.35],[.48,.56]])g.lineTo(W*x,H*y);g.stroke()}},
raio:o=>{const{g,W,H,t}=o;g.globalAlpha=Math.max(0,1-t*.7);gira(g,W*.5,H*.5,-.1,()=>{g.beginPath();const s=H*.5*Math.min(1,t*6);g.moveTo(s*.12,-s);g.lineTo(-s*.3,s*.1);g.lineTo(-s*.02,s*.05);g.lineTo(-s*.12,s);g.lineTo(s*.32,-s*.2);g.lineTo(s*.05,-s*.13);g.closePath();g.fill()})},
neve:cai(60,({g},x,y,c)=>{g.globalAlpha=.5+c*.5;bola(g,x,y,1.5+c*5)},.6,40),
gelo:N(9,({g,W,H,t},i,a,b,c)=>{const k=sai(t*1.5-b*.4),x=a*W,y=b*H,s=k*(24+c*46);g.globalAlpha=.8;for(let j=0;j<6;j++)gira(g,x,y,j*TAU/6+a,()=>{risco(g,0,0,0,-s,2);risco(g,0,-s*.6,s*.2,-s*.8,2);risco(g,0,-s*.6,-s*.2,-s*.8,2)})}),
fogo:N(64,({g,W,H,t},i,a,b,c)=>{const k=laç(b+t*(.6+c*.5),1),x=W*(a*1.1-.05)+Math.sin(t*4+i)*14*k;g.globalAlpha=(1-k)*.75;g.fillStyle=['#ffdf6b','#ff9a1f','#ff5a1f','#e02a0a'][k*4|0];bola(g,x,H*(1.03-k*.55),(1-k)*(18+c*42))}),
brasa:N(46,({g,W,H,t},i,a,b,c)=>{const k=laç(b+t*(.2+c*.3),1);g.globalAlpha=1-k;bola(g,a*W+Math.sin(t*2+i)*24,H*(1-k),1.5+c*4)}),
faisca:estoura(46,({g,W,H},x,y,c,d,v)=>{g.globalAlpha=v;const a=Math.atan2(y-H/2,x-W/2),l=8+c*22;risco(g,x,y,x-Math.cos(a)*l,y-Math.sin(a)*l,1.5+d*2.5)}),
fumaca:N(18,({g,W,H,t},i,a,b,c)=>{const k=laç(b+t*.16,1);g.globalAlpha=.22*(1-k);bola(g,W*a+Math.sin(t+i)*40,H*(1-k),40+k*110)}),
nuvem:N(6,({g,W,H,t},i,a,b,c)=>{const x=laç(a*W*1.8+t*(16+c*34),W*1.8)-W*.4,y=H*(.08+i*.155),s=26+c*30;g.globalAlpha=.75;for(const[p,q,z]of[[0,0,1],[1,-.35,1.2],[2.1,0,.95],[1,.25,1]])bola(g,x+p*s,y+q*s,s*z)}),
sol:({g,W,H,t})=>{const x=W/2,y=H*.5,s=W*.34*sai(t*1.6);g.globalAlpha=.9;for(let i=0;i<14;i++)gira(g,x,y,i*TAU/14+t*.35,()=>{g.beginPath();g.moveTo(-s*.13,-s*1.15);g.lineTo(0,-s*(1.55+.1*Math.sin(t*3+i)));g.lineTo(s*.13,-s*1.15);g.fill()});g.globalAlpha=.55;bola(g,x,y,s)},
nasce:o=>{const{g,W,H,t}=o,y=H*(1.05-.42*sai(t*.7));g.globalAlpha=.9;bola(g,W/2,y,W*.3);g.globalAlpha=.25;for(let i=1;i<4;i++)bola(g,W/2,y,W*(.3+i*.13+.02*Math.sin(t*2+i)))},
poe:o=>{const{g,W,H,t}=o,y=H*(.42+.36*sai(t*.5));g.globalAlpha=.9;bola(g,W/2,y,W*.3);g.globalAlpha=.8;for(let i=0;i<7;i++){const l=W*(.42-i*.045);risco(g,W/2-l+Math.sin(t*2+i)*9,H*(.8+i*.028),W/2+l+Math.sin(t*2+i)*9,H*(.8+i*.028),5)}},
lua:o=>{DES.estrelas(o);const{g,W,H,t,c}=o,s=W*.27*sai(t*1.5),x=W*.66,y=H*.22;g.globalAlpha=1;bola(g,x,y,s);g.globalCompositeOperation='destination-out';bola(g,x-s*.42,y-s*.16,s*.86);g.globalCompositeOperation='source-over'},
estrelas:N(60,({g,W,H,t},i,a,b,c)=>{g.globalAlpha=.35+.65*Math.abs(Math.sin(t*1.4+i));c>.8?estrela(g,a*W,b*H,5+c*8,4,.25):bola(g,a*W,b*H,.8+c*2)}),
cadente:o=>{DES.estrelas(o);N(5,({g,W,H,t},i,a,b)=>{const k=laç(t*.7+a,1),x=W*(1.2-k*1.5),y=H*(b*.6-.1+k*.45);g.globalAlpha=1-k;risco(g,x,y,x+W*.28,y-H*.075,3);estrela(g,x,y,10)})(o)},
espaco:N(90,({g,W,H,t},i,a,b,c)=>{const k=laç(b+t*.55,1),q=a*TAU,l=k*k*W*1.1;g.globalAlpha=k;risco(g,W/2+Math.cos(q)*l,H/2+Math.sin(q)*l,W/2+Math.cos(q)*l*1.13,H/2+Math.sin(q)*l*1.13,.6+k*2.5)}),
onda:({g,W,H,t})=>{for(let j=0;j<4;j++){g.globalAlpha=.28+j*.1;g.beginPath();g.moveTo(0,H);for(let x=0;x<=W;x+=12)g.lineTo(x,H*(.66+j*.08)+Math.sin(x/W*6+t*(1.6+j*.35)+j*1.7)*H*.03);g.lineTo(W,H);g.fill()}},
mare:o=>{const{g,W,H,t}=o,n=H*(1-.62*sai(t*.6));for(let j=0;j<3;j++){g.globalAlpha=.3;g.beginPath();g.moveTo(0,H);for(let x=0;x<=W;x+=12)g.lineTo(x,n+j*16+Math.sin(x/W*7+t*2+j*2)*13);g.lineTo(W,H);g.fill()}},
bolha:N(30,({g,W,H,t},i,a,b,c)=>{g.globalAlpha=.7;aro(g,a*W+Math.sin(t*2+i)*16,laç(b*H-t*H*(.14+c*.22),H*1.1),4+c*18,2)}),
gota:N(12,({g,W,H,t},i,a,b,c)=>{const k=laç(b+t*.75,1),x=a*W;g.globalAlpha=.9;if(k<.7){const y=k/.7*H*.86;g.beginPath();g.moveTo(x,y-16);g.quadraticCurveTo(x+11,y+4,x,y+8);g.quadraticCurveTo(x-11,y+4,x,y-16);g.fill()}else{const q=(k-.7)/.3;g.globalAlpha=1-q;g.lineWidth=2;g.beginPath();g.ellipse(x,H*.88,q*42,q*12,0,0,TAU);g.stroke()}}),
aneis:({g,W,H,t})=>{for(let i=0;i<6;i++){const k=laç(i/6+t*.42,1);g.globalAlpha=(1-k)*.8;aro(g,W/2,H/2,k*W*.85,3+(1-k)*5)}},
coracao:N(24,({g,W,H,t},i,a,b,c)=>{const k=laç(b+t*(.18+c*.2),1);g.globalAlpha=Math.sin(k*Math.PI);gira(g,a*W+Math.sin(t*2+i)*20,H*(1.05-k*1.1),Math.sin(t+i)*.3,()=>cor(g,0,0,7+c*20))}),
coracaozao:({g,W,H,t})=>{const p=t%.86,k=1+.13*Math.exp(-p*7)*Math.sin(p*20+.5);g.globalAlpha=.5;cor(g,W/2,H*.48,W*.46*sai(t*2.4)*k)},
partido:({g,W,H,t})=>{const s=W*.44,k=sai((t-.35)*1.3)*(t>.35?1:0);for(const d of[-1,1])gira(g,W/2+d*k*W*.11,H*.48+k*34,d*k*.26,()=>{g.globalAlpha=.6;g.beginPath();g.rect(d<0?-W:0,-H,W,H*2);g.save();g.beginPath();g.moveTo(0,-H);for(const[x,y]of[[0,-s*.3],[s*.12,-s*.1],[-s*.1,s*.15],[s*.08,s*.4],[0,s]])g.lineTo(x,y);g.lineTo(0,H);g.lineTo(d*W,H);g.lineTo(d*W,-H);g.clip();cor(g,0,0,s);g.restore()})},
beijo:N(9,({g,W,H,t},i,a,b,c,d)=>{const k=Math.min(1,Math.max(0,t*3-i*.35)),x=W*(.12+a*.76),y=H*(.08+b*.84),s=(16+c*24)*(k?1.3-.3*k:0);g.globalAlpha=.85*k;gira(g,x,y,(d-.5)*1.2,()=>{g.beginPath();g.moveTo(-s,0);g.quadraticCurveTo(-s*.4,-s*.75,0,-s*.35);g.quadraticCurveTo(s*.4,-s*.75,s,0);g.quadraticCurveTo(0,-s*.12,-s,0);g.fill();g.beginPath();g.moveTo(-s,s*.08);g.quadraticCurveTo(0,s*.05,s,s*.08);g.quadraticCurveTo(0,s*1.05,-s,s*.08);g.fill()})}),
petala:cai(34,({g,t},x,y,c,d,i)=>gira(g,x,y,t*1.5+i,()=>{g.globalAlpha=.85;g.beginPath();g.ellipse(0,0,5+c*7,(10+c*12)*Math.abs(Math.cos(t*2+i))+2,0,0,TAU);g.fill()}),.5,60),
flor:N(11,({g,W,H,t},i,a,b,c)=>{const k=sai(t*1.3-c*.5),s=k*(16+c*26);if(k<=0)return;gira(g,W*(.05+a*.9),H*(.05+b*.9),a*6+t*.25,()=>{g.globalAlpha=.9;for(let j=0;j<6;j++)gira(g,0,0,j*TAU/6,()=>{g.beginPath();g.ellipse(0,-s*.75,s*.36,s*.62,0,0,TAU);g.fill()});g.fillStyle='#ffd447';bola(g,0,0,s*.36)})}),
folha:cai(26,({g,t},x,y,c,d,i)=>gira(g,x,y,Math.sin(t*2+i)*1.2+d*6,()=>{const s=10+c*16;g.globalAlpha=.85;g.beginPath();g.moveTo(0,-s);g.quadraticCurveTo(s*.8,0,0,s);g.quadraticCurveTo(-s*.8,0,0,-s);g.fill()}),.45,70),
capim:N(60,({g,W,H,t},i,a,b,c)=>{const x=i/59*W,h=H*(.1+c*.16)*sai(t*2),v=Math.sin(t*1.6+x/60)*16;g.globalAlpha=.7;g.lineWidth=3+b*3;g.beginPath();g.moveTo(x,H);g.quadraticCurveTo(x,H-h*.6,x+v,H-h);g.stroke()}),
arvore:({g,W,H,t})=>{const k=sai(t*1.1),galho=(x,y,a,l,n)=>{if(n>6)return;const m=l*Math.min(1,Math.max(0,k*7-n)),X=x+Math.cos(a)*m,Y=y+Math.sin(a)*m;g.globalAlpha=.6;risco(g,x,y,X,Y,(7-n)*2);if(m<l*.98)return;if(n>4)bola(g,X,Y,5);const v=Math.sin(t*1.5+n)*.03;galho(X,Y,a-.42+v,l*.76,n+1);galho(X,Y,a+.42+v,l*.76,n+1)};galho(W/2,H*1.01,-Math.PI/2,H*.2,0)},
passaro:N(12,({g,W,H,t},i,a,b,c)=>{const x=laç(a*W*1.4+t*W*(.22+c*.2),W*1.4)-W*.2,y=H*(.08+b*.8)+Math.sin(t*2+i)*14,s=9+c*17,f=Math.sin(t*9+i)*s*.7;g.globalAlpha=.9;g.lineWidth=3;g.beginPath();g.moveTo(x-s,y-f);g.quadraticCurveTo(x-s*.4,y-s*.35,x,y);g.quadraticCurveTo(x+s*.4,y-s*.35,x+s,y-f);g.stroke()}),
borboleta:N(9,({g,W,H,t},i,a,b,c)=>{const x=W*a+Math.sin(t*1.2+i*2)*50,y=H*b+Math.cos(t*1.5+i)*40,s=10+c*14,f=Math.abs(Math.cos(t*8+i));g.globalAlpha=.9;gira(g,x,y,Math.sin(t+i)*.5,()=>{for(const d of[-1,1]){g.beginPath();g.ellipse(d*s*.6*f,-s*.35,s*.6*f+.5,s*.6,d*.4,0,TAU);g.fill();g.beginPath();g.ellipse(d*s*.45*f,s*.4,s*.42*f+.5,s*.42,0,0,TAU);g.fill()}})}),
peixe:N(9,({g,W,H,t},i,a,b,c)=>{const x=laç(a*W*1.5-t*W*(.15+c*.2),W*1.5)-W*.25,y=H*b+Math.sin(t*2+i)*12,s=12+c*20;g.globalAlpha=.8;g.beginPath();g.ellipse(x,y,s,s*.5,0,0,TAU);g.fill();g.beginPath();g.moveTo(x+s*.8,y);g.lineTo(x+s*1.6,y-s*.5+Math.sin(t*9+i)*4);g.lineTo(x+s*1.6,y+s*.5+Math.sin(t*9+i)*4);g.fill()}),
nota:N(16,({g,W,H,t},i,a,b,c)=>{const k=laç(b+t*(.16+c*.14),1),x=a*W+Math.sin(t*3+i)*22,y=H*(1.05-k*1.1),s=7+c*8;g.globalAlpha=Math.sin(k*Math.PI);g.beginPath();g.ellipse(x,y,s,s*.75,-.4,0,TAU);g.fill();risco(g,x+s*.9,y,x+s*.9,y-s*3.6,2.5);i%2?risco(g,x+s*.9,y-s*3.6,x+s*2.3,y-s*2.4,3):0}),
equalizador:({g,W,H,t})=>{for(let i=0;i<16;i++){const h=H*(.05+.32*Math.abs(Math.sin(t*(2.2+i%5*.6)+i*1.7)));g.globalAlpha=.6;g.fillRect(W*i/16+3,H-h,W/16-6,h)}},
confete:cai(60,({g,t},x,y,c,d,i)=>gira(g,x,y,t*4+i,()=>{g.globalAlpha=1;g.fillStyle=['#ff4d6d','#ffd447','#3ddc97','#4dabff','#c77dff','#fff'][i%6];g.fillRect(-5,-8*Math.abs(Math.cos(t*4+i)),10,16*Math.abs(Math.cos(t*4+i))+1)}),1,40),
fogos:({g,W,H,t,R})=>{for(let j=0;j<4;j++){const k=(t-j*.42);if(k<0||k>1.7)continue;const x=W*(.2+R[j]*.6),y=H*(.12+R[j+9]*.6);g.fillStyle=['#ffd447','#ff5a7d','#7dffcf','#8fd0ff'][j];for(let i=0;i<26;i++){const a=i*TAU/26,l=sai(k)*W*(i%2?.3:.19);g.globalAlpha=Math.max(0,1-k/1.6);bola(g,x+Math.cos(a)*l,y+Math.sin(a)*l+k*k*36,3.4)}}},
moeda:cai(26,({g,t},x,y,c,d,i)=>{const s=9+c*13;g.globalAlpha=1;g.beginPath();g.ellipse(x,y,Math.max(1.5,s*Math.abs(Math.cos(t*5+i))),s,0,0,TAU);g.fill()},1.5,8),
diamante:N(10,({g,W,H,t},i,a,b,c)=>{const s=(12+c*22)*sai(t*2-c*.6),x=W*a,y=H*b;if(s<=0)return;g.globalAlpha=.5+.5*Math.abs(Math.sin(t*2+i));g.beginPath();g.moveTo(x-s,y-s*.3);g.lineTo(x-s*.5,y-s*.8);g.lineTo(x+s*.5,y-s*.8);g.lineTo(x+s,y-s*.3);g.lineTo(x,y+s);g.closePath();g.fill()}),
velocidade:N(38,({g,W,H,t},i,a,b,c)=>{const x=laç(a*W*2-t*W*(2+c*2),W*2)-W*.5;g.globalAlpha=.2+c*.5;risco(g,x,b*H,x+W*(.1+c*.3),b*H,1+c*4)}),
poeira:N(46,({g,W,H,t},i,a,b,c)=>{g.globalAlpha=.2+c*.4;bola(g,laç(a*W+t*(10+c*40),W),b*H+Math.sin(t+i)*14,1+c*4)}),
areia:N(120,({g,W,H,t},i,a,b,c)=>{const k=laç(a+t*(.3+c*.6),1);g.globalAlpha=.35+c*.4;bola(g,k*W*1.1,H*(.55+b*.45)-Math.sin(k*3)*30,1+c*1.8)}),
cidade:({g,W,H,t,R})=>{for(let i=0;i<9;i++){const w=W/9,h=H*(.14+R[i]*.34)*sai(t*2-i*.07),x=i*w;g.globalAlpha=.32;g.fillRect(x+1,H-h,w-2,h);for(let y=H-h+10;y<H-8;y+=17)for(let q=0;q<2;q++)if(Math.sin(i*7+y*3+q*5+(t*.6|0))>.05){g.globalAlpha=.9;g.fillRect(x+w*(.2+q*.38),y,w*.2,8)}}},
estrada:({g,W,H,t})=>{g.globalAlpha=.25;g.beginPath();g.moveTo(W*.46,H*.42);g.lineTo(W*.54,H*.42);g.lineTo(W*1.1,H);g.lineTo(-W*.1,H);g.fill();g.globalAlpha=.9;for(let i=0;i<8;i++){const k=Math.pow(laç(i/8+t*.8,1),2.2),y=H*(.42+.58*k),w=2+k*18,h=4+k*66;g.fillRect(W/2-w/2,y,w,h)}},
montanha:({g,W,H,t,R})=>{for(let j=0;j<3;j++){g.globalAlpha=.25+j*.13;g.beginPath();g.moveTo(0,H);const k=sai(t*1.4-j*.15);for(let i=0;i<=6;i++)g.lineTo(W*i/6,H-(H*(i%2?.46:.2)*(1-j*.24)+R[i+j*9]*60)*k);g.lineTo(W,H);g.fill()}},
grade:({g,W,H,t})=>{const n=9,k=sai(t*3);g.globalAlpha=.75;for(let i=0;i<n;i++){const x=W*(i+.5)/n;risco(g,x,-H*(1-k),x,H*k,9)}},
corrente:({g,W,H,t})=>{for(const[y,d]of[[.2,1],[.8,-1]])for(let i=-1;i<13;i++){const x=i*W/10+d*sai(t*1.2)*W*.1;g.globalAlpha=.8;g.lineWidth=5;g.beginPath();g.ellipse(x,H*y,W*.062,i%2?5:15,0,0,TAU);g.stroke()}},
cacos:estoura(38,({g,t},x,y,c,d,v)=>gira(g,x,y,t*(c-.5)*9+d*6,()=>{const s=7+c*24;g.globalAlpha=v*.9;g.beginPath();g.moveTo(-s,-s*.4);g.lineTo(s*.8,-s*.7*d);g.lineTo(s*.2,s);g.fill()})),
estouro:o=>{const{g,W,H,t}=o,k=sai(t*1.8);g.globalAlpha=Math.max(0,.9-t*.45);gira(g,W/2,H/2,t*.12,()=>estrela(g,0,0,W*.66*k,14,.66));DES.faisca(o)},
furo:({g,W,H,t})=>{const p=[[.2,.2],[.76,.16],[.5,.3],[.24,.76],[.8,.72],[.52,.84]];p.forEach(([x,y],i)=>{const k=t*7-i*1.1;if(k<0)return;g.globalAlpha=.9;bola(g,x*W,y*H,9);for(let j=0;j<7;j++)gira(g,x*W,y*H,j*.9+i,()=>risco(g,11,0,11+Math.min(1,k)*(12+j%3*11),0,2))})},
olho:({g,W,H,t})=>{const p=t%2.4<.14?.08:1,k=sai(t*2.5)*p,w=W*.42,h=W*.25*k,x=W/2,y=H*.2;g.globalAlpha=.95;g.beginPath();g.moveTo(x-w,y);g.quadraticCurveTo(x,y-h*2,x+w,y);g.quadraticCurveTo(x,y+h*2,x-w,y);g.fill();if(k>.3){g.fillStyle='#1c1420';bola(g,x+Math.sin(t*1.8)*w*.3,y,Math.min(h*.8,W*.13));g.fillStyle='#fff';bola(g,x+Math.sin(t*1.8)*w*.3+8,y-9,6)}},
interroga:N(14,({g,W,H,t},i,a,b,c,d)=>{g.globalAlpha=.6*sai(t*2-c);gira(g,a*W,laç(b*H-t*30,H),Math.sin(t*1.5+i)*.5,()=>{g.font=`${26+c*66}px Anton`;g.fillText('?',0,0)})}),
exclama:N(12,({g,W,H,t},i,a,b,c)=>{g.globalAlpha=.6*sai(t*3-c);gira(g,a*W,b*H,(a-.5)*.9,()=>{g.font=`${(30+c*80)*(1+.1*Math.sin(t*6+i))}px Anton`;g.fillText('!',0,0)})}),
zzz:N(9,({g,W,H,t},i,a,b,c)=>{const k=laç(i/9+t*.2,1);g.globalAlpha=Math.sin(k*Math.PI);g.font=`${16+k*70}px Anton`;g.fillText('Z',W*(.5+k*.34)+Math.sin(k*9)*26,H*(.46-k*.42))}),
relogio:({g,W,H,t})=>{const s=W*.42,x=W/2,y=H/2;g.globalAlpha=.5;aro(g,x,y,s,6);for(let i=0;i<12;i++)gira(g,x,y,i*TAU/12,()=>risco(g,0,-s*.95,0,-s*.84,5));gira(g,x,y,t*5,()=>risco(g,0,14,0,-s*.78,5));gira(g,x,y,t*.42,()=>risco(g,0,10,0,-s*.5,9))},
ampulheta:({g,W,H,t})=>{const k=laç(t*.4,1);g.globalAlpha=.6;for(let i=0;i<30;i++)bola(g,W/2+Math.sin(i*9)*3,laç(i/30*H*.5+t*300,H*.5)+H*.25,2.5);g.beginPath();g.moveTo(W*.1,H*.02);g.lineTo(W*.9,H*.02);g.lineTo(W/2,H*.25);g.fill();g.beginPath();g.moveTo(W/2-W*.42*sai(t*.6),H);g.lineTo(W/2+W*.42*sai(t*.6),H);g.lineTo(W/2,H*(1-.24*sai(t*.6)));g.fill()},
porta:({g,W,H,t})=>{const k=sai(t*1.1);g.globalAlpha=.55;g.fillRect(W*.5-W*.34*k,H*.1,W*.68*k,H*.8);g.globalAlpha=.9;for(const d of[-1,1])risco(g,W/2+d*W*.34*k,H*.1,W/2+d*W*.34*k,H*.9,7)},
escada:({g,W,H,t})=>{for(let i=0;i<9;i++){const k=sai(t*2.4-i*.16);g.globalAlpha=.5;g.fillRect(W*i/9,H*(1-(i+1)*.085)+(1-k)*H,W/9+1,H)}},
seta:N(12,({g,W,H,t},i,a,b,c)=>{const x=a*W,y=laç(b*H-t*H*(.4+c*.5),H*1.2)-H*.1,s=12+c*18;g.globalAlpha=.75;g.lineWidth=5;g.beginPath();g.moveTo(x-s,y+s);g.lineTo(x,y);g.lineTo(x+s,y+s);g.moveTo(x,y);g.lineTo(x,y+s*2.4);g.stroke()}),
setabaixo:o=>{const{g,H}=o;g.save();g.translate(0,H);g.scale(1,-1);DES.seta(o);g.restore()},
pegada:N(10,({g,W,H,t},i)=>{const k=t*5-i;if(k<0)return;const x=W*(.5+(i%2?.13:-.13)),y=H*(.95-i*.095);g.globalAlpha=Math.min(.8,k);gira(g,x,y,i%2?.14:-.14,()=>{g.beginPath();g.ellipse(0,0,10,17,0,0,TAU);g.fill();bola(g,0,25,8)})}),
coroa:({g,W,H,t})=>{const s=W*.24,x=W/2,y=H*(.02+.22*sai(t*1.8));g.globalAlpha=1;g.beginPath();g.moveTo(x-s,y+s*.55);g.lineTo(x-s*1.1,y-s*.35);g.lineTo(x-s*.5,y+s*.08);g.lineTo(x,y-s*.65);g.lineTo(x+s*.5,y+s*.08);g.lineTo(x+s*1.1,y-s*.35);g.lineTo(x+s,y+s*.55);g.fill();for(const[a,b]of[[-1.1,-.43],[0,-.75],[1.1,-.43]])bola(g,x+a*s,y+b*s,8)},
cruz:({g,W,H,t})=>{const k=sai(t*1.4);g.globalAlpha=.3;for(let i=0;i<16;i++)gira(g,W/2,H*.4,i*TAU/16+t*.08,()=>{g.beginPath();g.moveTo(0,0);g.lineTo(-26,-H*k);g.lineTo(26,-H*k);g.fill()})},
asa:({g,W,H,t})=>{const f=Math.sin(t*4)*.22,k=sai(t*1.6);for(const d of[-1,1])for(let i=0;i<7;i++)gira(g,W/2+d*W*.08,H*.5,d*(1.95-i*.24+f),()=>{g.globalAlpha=.5;g.beginPath();g.ellipse(0,-W*.27*k,W*.055,W*(.32-i*.022)*k,0,0,TAU);g.fill()})},
fantasma:N(6,({g,W,H,t},i,a,b,c)=>{const x=W*a+Math.sin(t+i)*30,y=laç(b*H-t*36,H*1.2)-H*.1,s=16+c*22;g.globalAlpha=.45;g.beginPath();g.arc(x,y,s,Math.PI,0);for(let q=0;q<=6;q++)g.lineTo(x+s-q*s/3,y+s*1.3+(q%2?-7:5));g.fill();g.fillStyle='#1c1420';bola(g,x-s*.35,y,s*.15);bola(g,x+s*.35,y,s*.15)}),
veneno:N(26,({g,W,H,t},i,a,b,c)=>{const k=laç(b+t*(.2+c*.2),1);g.globalAlpha=.8*(1-k);bola(g,a*W+Math.sin(t*3+i)*8,H*(1-k*.7),4+c*14)}),
copo:({g,W,H,t})=>{const x=W/2,y=H*.2,s=W*.19;g.globalAlpha=.9;gira(g,x,y,Math.sin(t*2)*.22,()=>{g.lineWidth=5;g.beginPath();g.moveTo(-s,-s*1.1);g.lineTo(-s*.7,s*1.1);g.lineTo(s*.7,s*1.1);g.lineTo(s,-s*1.1);g.stroke();g.globalAlpha=.7;g.beginPath();const n=-s*.9+s*.4*sai(t*.5);g.moveTo(-s*.95,n+Math.sin(t*4)*4);g.lineTo(s*.95,n-Math.sin(t*4)*4);g.lineTo(s*.66,s*.98);g.lineTo(-s*.66,s*.98);g.fill()});DES.bolha({g,W,H,t,R:Array.from({length:400},(_,i)=>(i*.618)%1)})},
carro:({g,W,H,t})=>{const x=laç(t*W*.75+W*.1,W*1.7)-W*.35,y=H*.84,s=W*.13;g.globalAlpha=.4;risco(g,0,y+s*.62,W,y+s*.62,4);g.globalAlpha=1;g.beginPath();g.moveTo(x-s*1.5,y+s*.3);g.lineTo(x-s*1.45,y-s*.1);g.lineTo(x-s*.8,y-s*.2);g.lineTo(x-s*.45,y-s*.72);g.lineTo(x+s*.45,y-s*.72);g.lineTo(x+s*.85,y-s*.2);g.lineTo(x+s*1.5,y-s*.05);g.lineTo(x+s*1.5,y+s*.3);g.fill();g.fillStyle='#1c1420';for(const d of[-.85,.85])bola(g,x+d*s,y+s*.3,s*.3)},
aviao:({g,W,H,t})=>{const k=laç(t*.42,1.1),x=W*(-.2+k*1.4),y=H*(.42-k*.34),s=W*.1;g.globalAlpha=.5;risco(g,x-W*.5,y+H*.12,x-s,y+s*.35,3);g.globalAlpha=1;gira(g,x,y,-.32,()=>{g.beginPath();g.ellipse(0,0,s*1.2,s*.2,0,0,TAU);g.fill();g.beginPath();g.moveTo(s*.25,0);g.lineTo(-s*.5,-s*.95);g.lineTo(-s*.2,0);g.lineTo(-s*.5,s*.95);g.fill();g.beginPath();g.moveTo(-s*.9,0);g.lineTo(-s*1.25,-s*.5);g.lineTo(-s*1.1,0);g.fill()})},
barco:o=>{const{g,W,H,t}=o,x=W*(.5+.16*Math.sin(t*.6)),y=H*.665+Math.sin(t*1.7)*9,s=W*.14;gira(g,x,y,Math.sin(t*1.7+1)*.13,()=>{g.globalAlpha=1;g.beginPath();g.moveTo(-s*1.2,0);g.lineTo(s*1.2,0);g.lineTo(s*.75,s*.5);g.lineTo(-s*.75,s*.5);g.fill();g.beginPath();g.moveTo(0,-s*1.7);g.lineTo(s*.95,-s*.15);g.lineTo(0,-s*.15);g.fill();g.beginPath();g.moveTo(-6,-s*1.4);g.lineTo(-s*.7,-s*.15);g.lineTo(-6,-s*.15);g.fill()});DES.onda(o)},
trem:({g,W,H,t})=>{const x=laç(t*W*1.1,W*4)-W*.6,y=H*.8,w=W*.44,h=H*.09;g.globalAlpha=.6;risco(g,0,y+h+7,W,y+h+7,4);for(let i=0;i<5;i++){g.globalAlpha=.95;g.fillRect(x-i*(w+7),y,w,h);g.fillStyle='#1c1420';for(let q=0;q<4;q++)g.fillRect(x-i*(w+7)+w*(.08+q*.23),y+h*.2,w*.15,h*.34);g.fillStyle=g.c0}},
casa:({g,W,H,t})=>{const k=sai(t*1.7),s=W*.36,x=W/2,y=H*(1.05-.24*k);g.globalAlpha=.55;g.beginPath();g.moveTo(x-s*1.15,y);g.lineTo(x,y-s*.8);g.lineTo(x+s*1.15,y);g.fill();g.fillRect(x-s*.9,y,s*1.8,s*1.6);g.globalAlpha=1;g.fillStyle='#ffd447';g.fillRect(x-s*.6,y+s*.25,s*.36,s*.36);g.fillRect(x+s*.24,y+s*.25,s*.36,s*.36)},
teia:({g,W,H,t})=>{const k=sai(t*1.2);g.globalAlpha=.7;for(let i=0;i<10;i++)gira(g,0,0,i*.175,()=>risco(g,0,0,H*k,0,1.5));for(let j=1;j<9;j++)aro(g,0,0,H*.11*j*k,1.5)},
linha:({g,W,H,t})=>{g.globalAlpha=.9;g.lineWidth=4;g.beginPath();const q=W*laç(t*.75,1.3);for(let x=0;x<Math.min(W,q);x+=3){const u=laç(x/W*3,1),y=u>.4&&u<.6?[0,-1,1.4,-.5,0][(u-.4)/.05|0]||0:0;g.lineTo(x,H*.78-y*H*.08)}g.stroke()},
papel:cai(16,({g,t},x,y,c,d,i)=>gira(g,x,y,Math.sin(t*1.6+i)*.9,()=>{const s=22+c*22;g.globalAlpha=.85;g.fillRect(-s/2,-s*.68,s,s*1.36);g.fillStyle='#0004';for(let q=0;q<4;q++)g.fillRect(-s*.35,-s*.45+q*s*.26,s*(.7-q%2*.2),2.5)}),.55,60),
tv:N(150,({g,W,H,t},i,a,b,c,d)=>{const f=(t*9|0);g.globalAlpha=.14;g.fillRect(laç(a*W+f*61,W),laç(b*H+f*97,H),8+c*34,3)}),
onda_som:({g,W,H,t})=>{for(let j=0;j<5;j++){g.globalAlpha=.75-j*.12;g.lineWidth=3;g.beginPath();for(let x=0;x<=W;x+=7)g.lineTo(x,H/2+Math.sin(x/W*(11+j*2)-t*7)*H*(.3-j*.045)*Math.sin(x/W*Math.PI)*Math.sin(t*2.2+j));g.stroke()}},
labirinto:({g,W,H,t})=>{for(let j=1;j<8;j++){const s=W*.075*j;g.globalAlpha=.6;gira(g,W/2,H/2,t*(j%2?.5:-.5)+j,()=>{g.lineWidth=5;g.beginPath();g.arc(0,0,s*1.15,0,TAU*.82);g.stroke()})}},
luz:({g,W,H,t})=>{const k=sai(t*1.6);for(let i=4;i>0;i--){g.globalAlpha=.16;bola(g,W/2,H/2,W*.2*i*k*(1+.03*Math.sin(t*3)))}},
sombra:({g,W,H,t})=>{const k=sai(t*.9);g.fillStyle='#000';for(let i=0;i<5;i++){g.globalAlpha=.3;g.fillRect(0,0,W*.13*(5-i)*k*.7,H);g.fillRect(W-W*.13*(5-i)*k*.7,0,W,H)}},
arco:({g,W,H,t})=>{['#ff4d4d','#ff9f1c','#ffe14d','#3ddc97','#4dabff','#9b5de5'].forEach((q,i)=>{g.strokeStyle=q;g.globalAlpha=.9;g.lineWidth=W*.045;g.beginPath();g.arc(W/2,H*.62,W*(.62-i*.045),Math.PI,Math.PI*(1+sai(t*1.1-i*.05)));g.stroke()})},
digito:N(26,({g,W,H,t},i,a,b,c)=>{g.globalAlpha=.15+c*.4;g.font=`${16+c*32}px Anton`;g.fillText((i*7+(t*(5+c*9)|0))%10,a*W,laç(b*H+t*H*.22,H))}),
bandeira:({g,W,H,t})=>{const x=W*.16,y=H*.08,w=W*.68,h=H*.17;for(let i=0;i<w;i+=3){const v=Math.sin(i/34-t*5)*8*(i/w);g.globalAlpha=.8;g.fillRect(x+i,y+v,3.5,h)}g.globalAlpha=1;risco(g,x,y-9,x,H*.42,5)}
};
// ---------- gestos: o que a palavra faz ao entrar. x: {L letras, e palavra inteira, W,H,r,fs,d}
const an=(e,f,ms=500,o={})=>anima(e,f,{duration:ms,easing:FORA,...o}),lp=(e,f,ms,o={})=>{if(!calmo)e.animate(f,{duration:ms,iterations:1/0,easing:'ease-in-out',...o})};
const P1='perspective(600px) ';
const GES={
surge:({e})=>an(e,{opacity:[0,1],transform:['scale(.6)','scale(1.05)','none']},380),
cresce:({e})=>{an(e,{opacity:[0,1],transform:['scale(.05)','none']},460);an(e,{scale:[1,1.13]},2200,{delay:420,easing:'linear'})},
encolhe:({e})=>an(e,{opacity:[0,1,1],transform:['scale(3)','none','scale(.42)']},1300,{easing:'cubic-bezier(.2,.8,.3,1)'}),
bate:({e})=>{an(e,{opacity:[0,1],transform:['scale(.5)','none']},260);lp(e,{scale:[1,1.16,.98,1.09,1,1]},860,{delay:260,easing:'ease-out'})},
cai:({L,H})=>L.forEach((l,j)=>an(l,[{transform:`translateY(${-H*.7}px)`,easing:CAI},{transform:'none',offset:.5,easing:'ease-out'},{transform:'translateY(-16%)',offset:.7,easing:'ease-in'},{transform:'none'}],560,{delay:j*30})),
despenca:({L,H,r})=>L.forEach((l,j)=>an(l,[{transform:'none',offset:0},{transform:'none',offset:.35,easing:CAI},{transform:`translateY(${H*.34}px) rotate(${(r()-.5)*170}deg)`,offset:.75},{transform:`translateY(${H*.31}px) rotate(${(r()-.5)*170}deg)`,offset:.85},{transform:`translateY(${H*.34}px) rotate(${(r()-.5)*170}deg)`}],1250,{delay:j*55,easing:'linear'})),
sobe:({L,H})=>L.forEach((l,j)=>{an(l,{opacity:[0,1],transform:[`translateY(${H*.55}px)`,'none']},620,{delay:j*34});an(l,{translate:['0 0',`0 ${-H*.12}px`]},2400,{delay:500+j*50,easing:'ease-out'})}),
flutua:({L})=>L.forEach((l,j)=>{an(l,{opacity:[0,1],transform:['translateY(50px)','none']},600,{delay:j*34});lp(l,{translate:['0 0','0 -13px','0 0','0 10px','0 0']},2600,{delay:-j*230})}),
voa:({L,W,H})=>L.forEach((l,j)=>{an(l,{opacity:[0,1,1],transform:[`translate(${-W}px,${H*.32}px) rotate(-40deg)`,`translate(${-W*.12}px,${-H*.08}px) rotate(14deg)`,'none']},700,{delay:j*32});lp(l,{translate:['0 0','0 -16px','0 0']},1500,{delay:700+j*70})}),
decola:({e,W,H})=>an(e,[{transform:'none',opacity:1},{transform:'none',offset:.4,easing:'ease-in'},{transform:`translate(${W*.9}px,${-H*.6}px) rotate(-24deg) scale(.5)`}],1500,{easing:'linear'}),
gira:({e})=>{an(e,{opacity:[0,1],transform:['rotate(-540deg) scale(.1)','none']},760)},
roda:({L})=>L.forEach((l,j)=>{an(l,{opacity:[0,1]},200,{delay:j*20});lp(l,{rotate:['0deg','360deg']},1500,{delay:j*70,easing:'cubic-bezier(.5,0,.4,1)'})}),
balanca:({e,H})=>{const o='0 -260px';lp(e,{transformOrigin:Array(5).fill(o),rotate:['0deg','9deg','0deg','-9deg','0deg']},2200);an(e,{opacity:[0,1],transform:['translateY(-60px)','none']},420)},
danca:({L})=>L.forEach((l,j)=>{an(l,{opacity:[0,1],transform:['scale(0)','none']},300,{delay:j*28});lp(l,{translate:['0 0',`0 ${j%2?-22:14}px`,'0 0',`0 ${j%2?14:-22}px`,'0 0'],rotate:['0deg',j%2?'9deg':'-9deg','0deg',j%2?'-9deg':'9deg','0deg']},880)}),
pula:({L})=>L.forEach((l,j)=>{an(l,{opacity:[0,1]},160,{delay:j*20});lp(l,[{transform:'scale(1.12,.85)',easing:'cubic-bezier(.2,.7,.4,1)'},{transform:'translateY(-62px) scale(.95,1.08)',offset:.45,easing:'cubic-bezier(.6,0,.8,.4)'},{transform:'scale(1.16,.8)',offset:.88},{transform:'scale(1.12,.85)'}],720,{delay:j*55,easing:'linear'})}),
corre:({e,W})=>an(e,[{transform:`translateX(${-W*1.2}px) skewX(-24deg)`},{transform:'translateX(0) skewX(-14deg)',offset:.35,easing:'linear'},{transform:'translateX(18px) skewX(-14deg)',offset:.8,easing:CAI},{transform:`translateX(${W*1.2}px) skewX(-28deg)`}],1700,{easing:FORA}),
chega:({e,W})=>an(e,{transform:[`translateX(${W*1.2}px) skewX(18deg)`,'translateX(-12px) skewX(-6deg)','none']},620),
parte:({e,W})=>an(e,[{transform:'none',opacity:1},{transform:'none',opacity:1,offset:.35,easing:'ease-in'},{transform:`translateX(${W}px) scale(.7)`,opacity:.2}],1700,{easing:'linear'}),
some:({L,r})=>L.forEach(l=>an(l,[{opacity:1,filter:'blur(0)'},{opacity:1,filter:'blur(0)',offset:.35},{opacity:0,filter:'blur(12px)',transform:'translateY(-20px)'}],1300,{delay:r()*420,easing:'linear'})),
aparece:({L,r})=>L.forEach(l=>an(l,{opacity:[0,1],filter:['blur(14px)','blur(0)']},620,{delay:r()*300,easing:'ease-out'})),
acende:({L})=>L.forEach((l,j)=>an(l,[{opacity:.12},{opacity:1,textShadow:'0 0 34px currentColor',offset:.6},{opacity:1,textShadow:'0 0 16px currentColor'}],480,{delay:j*60,easing:'ease-out'})),
apaga:({L})=>L.forEach((l,j)=>an(l,{opacity:[1,1,.1]},1150,{delay:j*110,easing:'ease-in'})),
quebra:({L,r,H})=>L.forEach(l=>an(l,[{transform:'scale(1.25)'},{transform:'none',offset:.25},{transform:`translate(${(r()-.5)*70}px,${(r()-.3)*H*.13}px) rotate(${(r()-.5)*80}deg)`}],820)),
racha:({e,x})=>{const a=e.cloneNode(true);e.after(a);const s=['polygon(-20% -30%,54% -30%,44% 40%,56% 60%,46% 130%,-20% 130%)','polygon(54% -30%,120% -30%,120% 130%,46% 130%,56% 60%,44% 40%)'];[e,a].forEach((q,i)=>{q.style.clipPath=s[i];an(q,[{transform:'none'},{transform:'none',offset:.3},{transform:`translate(${i?26:-26}px,${i?22:-8}px) rotate(${i?9:-9}deg)`}],900)})},
separa:({L,W,e})=>{const n=L.length;an(e,{scale:[1,1/(1+n*.045)]},1700,{easing:'ease-in-out'});L.forEach((l,j)=>an(l,{transform:['none','none',`translateX(${(j-(n-1)/2)*W*.05}px) scale(.8)`],opacity:[1,1,.75]},1700,{easing:'ease-in-out'}))},
junta:({L,W})=>{const n=L.length;L.forEach((l,j)=>an(l,{opacity:[0,1,1],transform:[`translateX(${(j-(n-1)/2)*W*.4}px)`,`translateX(${-(j-(n-1)/2)*3}px)`,'none']},720))},
encontra:({L,W})=>{const n=L.length;L.forEach((l,j)=>an(l,{transform:[`translateX(${j<n/2?-W:W}px)`,'none']},560,{easing:'cubic-bezier(.3,0,.1,1.15)'}))},
aperta:({e})=>{an(e,{opacity:[0,1],transform:['scaleX(1.7)','scaleX(.72)']},520);lp(e,{scale:['1 1','.94 1.03','1 1']},1500)},
estica:({e})=>an(e,{opacity:1,transform:['scaleX(.15)','scaleX(1.16)','scaleX(.95)','none']},760),
alto:({e})=>{e.style.transformOrigin='50% 100%';an(e,{transform:['scaleY(.05)','scaleY(2.3)','scaleY(2)']},720)},
achata:({e,H})=>{e.style.transformOrigin='50% 100%';an(e,[{transform:'none'},{transform:'none',offset:.25,easing:CAI},{transform:'scale(1.12,.16)',offset:.45},{transform:'scale(1.1,.2)'}],1200)},
afunda:({L,H})=>L.forEach((l,j)=>an(l,{opacity:[1,1,.35],transform:['none',`translateY(14px) rotate(${j%2?5:-5}deg)`,`translateY(${H*.24}px) rotate(${j%2?20:-20}deg)`]},1900,{delay:j*60,easing:'ease-in'})),
derrete:({L,r})=>L.forEach(l=>{l.style.transformOrigin='50% 0';an(l,{transform:['none','scaleY(1.12)',`scaleY(${1.5+r()*.9}) skewX(${(r()-.5)*12}deg)`]},1800,{delay:r()*260,easing:'ease-in'})}),
queima:({L,r})=>L.forEach((l,j)=>{an(l,{opacity:[0,1],transform:['translateY(40px)','none']},340,{delay:j*24});lp(l,{textShadow:['0 -4px 12px #ffb02e,0 -14px 26px #ff5a1f','0 -9px 16px #ffd84d,0 -24px 34px #ff3d0a','0 -4px 12px #ffb02e,0 -14px 26px #ff5a1f']},420+r()*220)}),
congela:({L})=>L.forEach((l,j)=>an(l,{opacity:[0,1,1],transform:[`translateY(-30px) rotate(${j%2?14:-14}deg)`,`translateY(4px) rotate(${j%2?5:-5}deg)`,`translateY(4px) rotate(${j%2?5:-5}deg)`],filter:['brightness(1)','brightness(1)','brightness(1.25)']},700,{delay:j*30,easing:'ease-out'})),
dorme:({e})=>{an(e,{opacity:[0,1],transform:['none','rotate(-7deg) translateY(20px)']},900,{easing:'ease-in-out'});lp(e,{scale:[1,1.05,1]},3000)},
acorda:({e})=>{e.style.transformOrigin='50% 100%';an(e,[{transform:P1+'rotateX(88deg)'},{transform:P1+'rotateX(70deg)',offset:.35},{transform:P1+'rotateX(-14deg)',offset:.7},{transform:'none'}],820)},
tomba:({e})=>{e.style.transformOrigin='100% 100%';an(e,[{transform:'none'},{transform:'none',offset:.3,easing:CAI},{transform:'rotate(24deg)',offset:.6},{transform:'rotate(18deg)',offset:.75},{transform:'rotate(22deg)'}],1100)},
inverte:({e})=>an(e,[{transform:'none'},{transform:'none',offset:.3},{transform:'rotate(180deg)'}],1000,{easing:'cubic-bezier(.4,0,.2,1.15)'}),
vira:({L})=>L.forEach((l,j)=>an(l,{transform:[P1+'rotateY(180deg)',P1+'rotateY(0)'],opacity:[.2,1]},620,{delay:j*46})),
abre:({e})=>an(e,{clipPath:['inset(-20% 50%)','inset(-20% -20%)']},720),
fecha:({e})=>an(e,[{clipPath:'inset(-20% -20%)'},{clipPath:'inset(-20% -20%)',offset:.35},{clipPath:'inset(-20% 34%)'}],1400,{easing:'ease-in-out'}),
esconde:({e,H})=>an(e,{clipPath:['inset(-20% -20% 100%)','inset(-20% -20% 56%)','inset(-20% -20% 56%)','inset(-20% -20% -20%)'],transform:['translateY(90%)','translateY(44%)','translateY(44%)','none']},1500,{easing:'ease-in-out'}),
espia:({L})=>L.forEach((l,j)=>lp(l,{scale:['1 1','1 1','1 .1','1 1','1 1']},2100,{delay:j*30})),
grita:({L})=>{const n=L.length;L.forEach((l,j)=>an(l,{transform:['scale(.4)',`scale(${1.05+.5*j/n}) translateY(${-j*1.2}px)`],opacity:[0,1]},420,{delay:j*30,easing:MOLA}))},
sussurra:({e,L})=>{e.style.scale=.5;L.forEach((l,j)=>an(l,{opacity:[0,.85],transform:['translateX(16px)','none']},700,{delay:j*80,easing:'ease-out'}))},
ri:({L})=>L.forEach((l,j)=>{an(l,{opacity:[0,1]},120);lp(l,{translate:['0 0','0 -20px','0 0'],rotate:['-5deg','5deg','-5deg']},300,{delay:j*46})}),
chora:({L,H})=>L.forEach((l,j)=>{an(l,{opacity:[0,1],transform:['none','translateY(8px)']},500);l.style.transformOrigin='50% 0';an(l,{scale:['1 1',`1 ${1+.25*(j%3)}`]},1900,{delay:300,easing:'ease-in'})}),
escreve:({L,d})=>L.forEach((l,j)=>an(l,{opacity:[0,1]},1,{delay:j*Math.min(85,(d*750)/L.length)})),
multiplica:({e,fs})=>{const H=fs*9.2;for(const j of[-3,-2,-1,1,2,3]){const a=e.cloneNode(true);a.style.opacity=.4;e.after(a);an(a,{opacity:[0,.75-Math.abs(j)*.18],transform:['none',`translateY(${j*H*.125}px)`]},600,{delay:Math.abs(j)*90})}an(e,{opacity:[0,1]},160)},
dois:({e,fs})=>{const H=fs*8;const a=e.cloneNode(true);e.after(a);an(e,{transform:['none',`translate(-14px,${-H*.075}px) rotate(-3deg)`]},620,{easing:MOLA});an(a,{transform:['none',`translate(14px,${H*.075}px) rotate(3deg)`]},620,{easing:MOLA})},
sozinho:({e,H})=>an(e,{opacity:[0,1],transform:['none',`translateY(${H*.12}px) scale(.34)`]},1300,{easing:'ease-out'}),
explode:({L,W,H,r})=>L.forEach(l=>an(l,[{transform:'scale(.3)',opacity:0},{transform:'scale(1.2)',opacity:1,offset:.22},{transform:'none',opacity:1,offset:.42,easing:'cubic-bezier(.1,.7,.4,1)'},{transform:`translate(${(r()-.5)*W*1.3}px,${(r()-.5)*H*.8}px) rotate(${(r()-.5)*500}deg)`,opacity:.15}],1500,{easing:FORA})),
aproxima:({e})=>an(e,{opacity:[0,1],transform:['scale(.08)','scale(1.12)']},2000,{easing:'cubic-bezier(.3,.1,.5,1)'}),
afasta:({e})=>an(e,{opacity:[1,.35],transform:['scale(1.4)','scale(.16)']},2000,{easing:'cubic-bezier(.3,.1,.4,1)'}),
marcha:({L})=>L.forEach((l,j)=>{an(l,{opacity:[0,1]},140,{delay:j*30});lp(l,{translate:['0 0',j%2?'0 -17px':'0 0','0 0',j%2?'0 0':'0 -17px','0 0']},760)}),
reza:({e})=>{an(e,{opacity:[0,1],transform:['translateY(70px)','none']},1000);lp(e,{translate:['0 0','0 -10px','0 0']},3200)},
brilha:({L})=>L.forEach((l,j)=>{an(l,{opacity:[0,1],transform:['scale(.7)','none']},340,{delay:j*24});lp(l,{filter:['brightness(1)','brightness(1.7) drop-shadow(0 0 14px #fff)','brightness(1)','brightness(1)']},1500,{delay:j*90})}),
colore:({L})=>L.forEach((l,j)=>{an(l,{opacity:[0,1],transform:['translateY(-40px)','none']},380,{delay:j*34});lp(l,{color:['#ff4d6d','#ffb02e','#ffe14d','#3ddc97','#4dabff','#c77dff','#ff4d6d']},2600,{delay:-j*230,easing:'linear'})}),
onda:({L})=>L.forEach((l,j)=>{an(l,{opacity:[0,1]},260,{delay:j*24});lp(l,{translate:['0 0','0 -24px','0 0','0 24px','0 0'],rotate:['7deg','0deg','-7deg','0deg','7deg']},1800,{delay:-j*170,easing:'linear'})}),
fantasma:({L,e})=>{L.forEach((l,j)=>lp(l,{opacity:[.2,.85,.2],translate:['0 0','0 -10px','0 0']},2200,{delay:-j*180}));an(e,{opacity:[0,1]},400)},
soco:({e})=>an(e,[{transform:'scale(4)',opacity:0},{transform:'scale(.9)',opacity:1,offset:.45},{transform:'none',opacity:1}],320,{easing:CAI}),
conta:({L,H})=>L.forEach((l,j)=>an(l,{opacity:[0,1],transform:[`translateY(${H*.12}px) rotateX(80deg)`,'none']},340,{delay:j*70})),
puxa:({e,W})=>{e.style.transformOrigin='0 50%';an(e,{transform:['scaleX(0)','scaleX(1.35)','scaleX(.9)','none']},760)},
empurra:({e,W})=>an(e,[{transform:'none'},{transform:'translateX(-16px)',offset:.35,easing:CAI},{transform:`translateX(${W*.05}px) skewX(-12deg)`,offset:.6},{transform:`translateX(${W*.03}px)`}],900),
escorrega:({e})=>an(e,[{transform:'none'},{transform:'rotate(8deg)',offset:.25},{transform:'translate(26px,70px) rotate(13deg)'}],1300,{easing:'ease-in'}),
sobe_escada:({L})=>{const n=L.length;L.forEach((l,j)=>an(l,{opacity:[0,1],transform:['translateY(60px)',`translateY(${(n/2-j)*13}px)`]},340,{delay:j*75,easing:MOLA}))},
desce_escada:({L})=>{const n=L.length;L.forEach((l,j)=>an(l,{opacity:[0,1],transform:['translateY(-60px)',`translateY(${(j-n/2)*13}px)`]},340,{delay:j*75,easing:MOLA}))},
curva:({L})=>{const n=L.length;L.forEach((l,j)=>{const a=(j-(n-1)/2)/n;an(l,{opacity:[0,1],transform:['none',`translateY(${a*a*230-20}px) rotate(${a*62}deg)`]},620,{delay:j*24})})},
sorri:({L})=>{const n=L.length;L.forEach((l,j)=>{const a=(j-(n-1)/2)/n;an(l,{opacity:[0,1],transform:['none',`translateY(${-a*a*230+20}px) rotate(${-a*62}deg)`]},620,{delay:j*24,easing:MOLA})})},
para:({e,W})=>an(e,[{transform:`translateX(${-W*1.2}px)`},{transform:'translateX(0) skewX(20deg)',offset:.5},{transform:'none',offset:.62},{transform:'none'}],800,{easing:'cubic-bezier(.3,0,.2,1)'}),
espera:({L})=>L.forEach((l,j)=>{lp(l,{opacity:[.3,1,.3]},1500,{delay:j*130})}),
enrola:({L})=>L.forEach((l,j)=>an(l,{opacity:[0,1],transform:[`rotate(${-j*90-180}deg) translateX(90px)`,'none']},760,{delay:j*30})),
torce:({L})=>L.forEach((l,j)=>lp(l,{transform:[P1+'rotateY(0)',P1+'rotateY(360deg)']},2100,{delay:j*90}))
};
LetraViva.biblioteca={CORES,DES,GES,D:new Map,junta(txt){for(const l of txt.trim().split('\n')){const[a,g,d,c]=l.split('|').map(x=>x.trim());if(!a||a[0]=='#')continue;for(const w of a.split(/\s+/))if(!this.D.has(w))this.D.set(w,{g,d,c})}}};
const B=LetraViva.biblioteca,chave=x=>x.toLocaleLowerCase('pt-BR').replace(/[^\p{L}\p{N}]/gu,'');
// palavra muito comum só ganha a tela se a frase não tiver outra melhor
const FRACA=new Set('mais não sim tudo quem onde quando porque porquê quê vou vai vem ver vejo sei sabe foi fala falar falo diz dizer digo disse ir vir ficar fica what why who where when go now know see say said take come up out over more one end mente cara ah ai ui oi ei ô oh hey yeah hoje agora nunca sempre passa passar pega tenta quer quero gente todo todos todas'.split(' '));
const semAcento=x=>x.normalize('NFD').replace(/\p{M}/gu,'');let SA=null;
LetraViva.palavra=x=>{const k=chave(x);let v=B.D.get(k);if(!v&&k.length>4){if(k.endsWith('s'))v=B.D.get(k.slice(0,-1));if(!v){if(!SA){SA=new Map;for(const[q,w]of B.D)if(!SA.has(semAcento(q)))SA.set(semAcento(q),w)}v=SA.get(k)}}return v||null};
LetraViva.fraca=x=>FRACA.has(chave(x));
// a cena: pinta o clima, liga o desenho e faz o gesto. As palavrinhas de ligação vão pequenas em cima
LetraViva.cenaPalavra=v=>({nome:'palavra',antes:.12,monta({palco,P,W,H,r}){const[a,b,cp,cd]=CORES[v.c]||CORES.preto,f=novo('todo',palco);f.style.background=`linear-gradient(${a},${b})`;
 const c=document.createElement('canvas');c.width=W;c.height=H;c.className='todo';f.append(c);const g=c.getContext('2d'),R=Array.from({length:400},r),q=P.at(-1),t=limpa(q.x),peq=P.slice(0,-1).map(p=>limpa(p.x)).join(' ');g.textAlign='center';g.lineCap='round';
 cv.font='400 100px Anton';const fs=Math.min(W*.86/(cv.measureText(t).width/100),H*.27),e=novo('pal ant',f);e.style.fontSize=fs+'px';e.style.color=cp;const L=[...t].map(x=>novo('ltx',e,x));
 if(peq){const k=novo('leg ant',f,peq);k.style.color=cp;k.style.top=`calc(50% - ${fs*.62+34}px)`;anima(k,{opacity:[0,.85]},{duration:220})}
 anima(f,{opacity:[0,1]},{duration:130});const t0=performance.now(),des=DES[v.d]||DES.nada,risca=()=>{if(!c.isConnected)return;requestAnimationFrame(risca);g.setTransform(1,0,0,1,0,0);g.globalAlpha=1;g.clearRect(0,0,W,H);g.fillStyle=g.strokeStyle=g.c0=cd;des({g,W,H,R,t:(performance.now()-t0)/1000+.05,c:cd})};risca();
 e.style.opacity=0;let foi=0;const vai=d=>{if(foi)return;foi=1;e.style.opacity=1;(GES[v.g]||GES.surge)({L,e,W,H,r,fs,d})};
 return{entra(k,d){if(k==P.length-1)vai(d)},sai(){anima(f,{opacity:[1,0]},{duration:200})}}}});
})();
