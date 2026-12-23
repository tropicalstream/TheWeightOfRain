in vec3 vW,vO,vN,vNo; in vec2 vU; in vec4 vC; flat in ivec4 vM; flat in float vLayer; in vec4 vS; layout(location=0) out vec4 o;
uniform vec3 uEye,uKey,uKeyC,uRimC,uAmb,uFogC; uniform vec4 uPL[4]; uniform vec3 uPC[4]; uniform sampler2DShadow uShadow; uniform float uWake,uFold,uSlit,uThread,uShadowOn,uPeel,uDet,uGlow,uFog,uHiOn,uScan,uFade; uniform vec3 uHiA,uHiB;
// one line of a grid, antialiased and faded out before it can shimmer
float seam(vec2 u,vec2 cell,float w){vec2 g=abs(fract(u/cell)-.5)*cell;vec2 d=cell*.5-g;vec2 f=fwidth(u)+1e-5;vec2 l=1.-smoothstep(vec2(w),vec2(w)+f*1.2,d);return max(l.x,l.y)*(1.-smoothstep(.18,.5,max(f.x/cell.x,f.y/cell.y)));}
float shadow(){vec3 p=vS.xyz/vS.w*.5+.5;if(uShadowOn<.5||p.x<0.||p.x>1.||p.y<0.||p.y>1.||p.z>1.)return 1.;p.z-=.0016;float s=0.;vec2 t=vec2(1./1024.);
 s+=texture(uShadow,p+vec3(-.6,-.4,0.)*vec3(t,0.));s+=texture(uShadow,p+vec3(.7,-.5,0.)*vec3(t,0.));s+=texture(uShadow,p+vec3(-.5,.7,0.)*vec3(t,0.));s+=texture(uShadow,p+vec3(.6,.6,0.)*vec3(t,0.));return s*.25;}
void main(){
 vec3 burn=vec3(0.);
#ifdef PEEL
 float d=uPeel-vLayer;if(d>0.){if(d>=1.)discard;float n=fbm(vO*.35/uDet);if(n<d*.62+.08)discard;burn=vec3(.2,.8,1.)*smoothstep(.10,.0,n-d*.62-.08)*2.5;}
#endif
 int m=vM.x;float seed=float(vM.z)/255.;float ao=float(vM.w)/255.;vec3 N=normalize(vN);vec3 V=normalize(uEye-vW);if(dot(N,V)<0.)N=-N;
 vec3 c=vC.rgb;c*=c;float glow=vC.a*uGlow;float rough=.6,metal=0.;vec3 em=vec3(0.);vec2 u=vU;float D=uDet;float px=max(fwidth(u.x),fwidth(u.y))/D;float near=1.-smoothstep(.05,.45,px);
 vec3 bump=vec3(0.);
 if(m==13){float s=n3(vO*.045)*.65+n3(vO*.15)*.35;float lay=.5+.5*sin(vO.y*1.4+s*9.);c*=.45+.7*s+.30*lay*n3(vO*.12);bump=nv(vO*.06)*1.5+nv(vO*.21)*.7;rough=.38;}
 else if(m==0||m==1||m==18){
  vec2 cell=vec2(2.2,1.5)*D;vec2 id=floor(u/cell+seed*7.);float r=h21(id+seed*31.);vec2 sub=cell*vec2(r>.5?.5:1.,r>.3&&r<.7?.5:1.);
  float a=seam(u+cell*fract(seed*7.),cell,.022*D),b=seam(u+cell*fract(seed*7.),sub*.5,.010*D);
  float tone=mix(1.,.80+.4*r,near);c*=tone*(1.-.70*a)*(1.-.35*b);
  if(m==0){ // stencils and bolts: service labels in rows, one bolt at each corner of a tile
   vec2 q=fract(u/cell+seed*7.)*cell/D;if(r>.72){float row=step(.5,fract(q.y*9.))*step(.18,q.y)*step(q.y,.52)*step(.25,q.x)*step(q.x,.25+.7*h11(floor(q.y*9.)+r*9.))*step(.35,h21(floor(q*vec2(30.,9.))+r));c=mix(c,vec3(.02),row*.75*(1.-smoothstep(.01,.06,px)));}
   vec2 bq=abs(q-vec2(.12));float bolt=1.-smoothstep(.03,.045,length(bq));c*=1.-.5*bolt*(1.-smoothstep(.01,.05,px));
   float streak=n3(vec3(u.x*1.6/D,u.y*.16/D,seed))*n3(vec3(u*.3/D,seed+.4));c*=1.-.55*smoothstep(.22,.42,streak);c=mix(c,vec3(.10,.055,.03)*.8,smoothstep(.34,.5,streak)*.35);rough=.55+.2*r;}
  if(m==1){metal=.85;rough=.34+.25*r;c*=.9+.35*n3(vec3(u.x*.5/D,u.y*7./D,seed));}
  if(m==18){rough=.12;c*=.7;}
 }else if(m==2){vec3 q=vec3(u*1.7/D,seed);bump=nv(q)*1.7*near;metal=.9;rough=.24;c*=1.-.5*seam(u,vec2(1.6)*D,.02*D);}
 else if(m==3){float fr=pow(1.-abs(dot(N,V)),2.);vec2 q=u/D*2.6;float curtain=step(.55,h21(floor(q*vec2(3.,1.))+seed*99.));float room=.55+.45*n3(vec3(q*.5,seed*5.));float flick=seed>.965?step(.2,h11(floor(uTime*9.)+seed)):1.;em=c*glow*2.3*room*mix(1.,.45,curtain*near)*flick;c*=.05;rough=.08;c+=fr*.03;}
 else if(m==4){float line=seam(u,vec2(.55,9.)*D,.03*D);float fl=.82+.18*sin(u.x*1.2/D-uTime*2.4);em=mix(vec3(.5,.03,.004),vec3(1.8,.55,.10),glow)*glow*1.5*fl*(1.-.65*line);c=vec3(.03);rough=.7;}
 else if(m==5){em=c*(.5+3.0*glow);c*=.1;}
 else if(m==6){c*=.6+.6*step(.5,fract(u.y*4./D));rough=.8;}
 else if(m==7){float g=seam(u,vec2(.9)*D*4.,.05*D);c=mix(c*(.7+.6*h21(floor(u/(3.6*D)))),vec3(.5,.45,.35),g);rough=.16;metal=.4;}
 else if(m==8){float s=n3(vO*.024);float f=n3(vO*.11)*.6+n3(vO*.31)*.4;bump=nv(vO*.05)*1.2+nv(vO*.19)*.8;c*=.5+1.5*f*s*2.;c+=vec3(.16,.22,.26)*smoothstep(.60,.70,f)*.5;rough=.95;}
 else if(m==9){float f=n3(vO*.022)*.65+n3(vO*.07)*.35;float cr=smoothstep(.03,.0,abs(n3(vO*.017)-.5))+.5*smoothstep(.02,.0,abs(n3(vO*.05)-.5));bump=nv(vO*.06)*.7;c=mix(c*.5,vec3(.55,.8,.92),f*.8);em=c*pow(1.-max(dot(N,V),0.),2.)*.35+vec3(.10,.30,.42)*(.10+cr*.35)+c*glow;rough=.12;}
 else if(m==10){float p=.5+.5*sin(length(vO)*.03-uTime*1.3+n3(vO*.01)*9.);float ve=smoothstep(.06,.0,abs(n3(vO*.022/max(D,.5)*8.)-.5));em=c*glow*(.45+1.5*p*p)+c*ve*(.25+p)*1.2;c*=.35;em+=c*pow(1.-abs(dot(N,V)),2.5)*1.2;rough=.3;}
 else if(m==11){float rg=.5+.5*sin(u.y*2.6/D+4.*n3(vO*.05/D));float gr=n3(vec3(u.x*3./D,u.y*.35/D,seed));c*=.5+.45*rg*near+.7*gr;bump=(vec3(gr,n3(vO*.4/D),rg)-.5)*.5*near;float sap=smoothstep(.05,.0,abs(n3(vO*.09/D)-.5));em=vec3(1.,.55,.16)*sap*(.05+glow*1.6)*(.6+.4*sin(uTime*.8+u.y*.3/D));rough=.6;}
 else if(m==14){float w=sin(u.x*90.)*sin(u.y*90.);c*=.8+.12*w*near+.3*n3(vO*2.);rough=.95;}
 else if(m==15){float f=n3(vO*9.);c*=.8+.4*f;rough=.45;em=c*pow(1.-max(dot(N,V),0.),3.)*.25;}
 else if(m==20){ // instruments: orbits, telemetry, levels, traces and a waterfall, each one live
  vec2 q=u/vec2(.36,.24)+seed*vec2(3.,7.);vec2 id=floor(q),f=fract(q);float k=h21(id+seed*13.);float fr=step(.03,f.x)*step(f.x,.97)*step(.04,f.y)*step(f.y,.96);f=clamp((f-.06)/.88,0.,1.);float v=0.;
  if(k<.22){vec2 p=(f-.5)*vec2(1.5,1.);float r=length(p);float a=uTime*.4+k*30.;v=.6*smoothstep(.022,.0,abs(r-.22))+.6*smoothstep(.022,.0,abs(r-.38))+1.6*smoothstep(.055,.03,length(p-.38*vec2(cos(a),sin(a))))+1.6*smoothstep(.05,.025,length(p-.22*vec2(cos(a*2.3),sin(a*2.3))))+smoothstep(.08,.05,r);}
  else if(k<.46){float row=floor(f.y*8.);float s=floor(uTime*(.3+.2*h11(row+k)));v=step(.3,fract(f.y*8.))*step(f.x,.3+.65*h11(row+k*91.))*step(.32,h21(vec2(floor(f.x*22.),row*7.+s)));}
  else if(k<.64){float col=floor(f.x*12.);float h=.12+1.1*n3(vec3(col*.13,uTime*.05,k*9.));v=step(abs(f.y-.5),h*.42)*step(.28,fract(f.x*12.))*.8;}
  else if(k<.82){float y=.5+.36*sin(f.x*20.-uTime*2.6)*n3(vec3(f.x*.8,uTime*.06,k*5.))*1.6;v=1.4*smoothstep(.06,.01,abs(f.y-y))+.18*step(.93,fract(f.x*6.))+.18*step(.92,fract(f.y*4.));}
  else{float w=n3(vec3(f.x*1.1,f.y*.7+uTime*.05,k*3.));v=smoothstep(.45,.85,w)*1.6;}
  em=c*glow*(2.6*v*fr+.07);c*=.04;rough=.1;}
 else if(m==16){rough=.05;c=vec3(.01);}
 else if(m==19){em=c*glow*(1.0+.6*n3(vec3(u*.3/D,uTime*.05)));c*=.5;rough=.3;}
 N=normalize(N+bump*(near*.6+.4));
#ifdef PEEL
 if(uWake<1.){float a=fract(atan(vO.x,vO.y)/6.2832+.5);float f=uWake*1.25-a;float w=smoothstep(0.,.10,f);em*=mix(.02,1.,w)+4.*exp(-pow((f-.06)*16.,2.))*step(.001,uWake);}
 if(m==5&&dot(vO.xy,vO.xy)<2.6){float z=abs(vO.z)/900.;if(uThread<=1.?z<1.-uThread:z>2.-uThread)discard;em*=1.+2.*step(uThread,.999);}
 if(m==10&&uFold>0.){float q=length(vO.xy/(109.*vec2(max(uSlit,.004),uFold)));if(abs(q-1.)<.12)q+=(fbm(vec3(vO.xy*.012,uTime*.15))-.5)*.10*smoothstep(.12,.05,abs(q-1.));if(q<1.)discard;burn+=vec3(.35,.75,1.)*exp(-(q-1.)*14.)*1.6;}
#endif
 float sh=shadow();vec3 L=normalize(uKey);float nl=max(dot(N,L),0.)*sh;vec3 H=normalize(L+V);float a2=rough*rough;a2*=a2;float nh=max(dot(N,H),0.);float dd=nh*nh*(a2-1.)+1.;float spec=a2/(3.14*dd*dd+1e-4)*.25;vec3 F0=mix(vec3(.04),c,metal);vec3 dif=c*(1.-metal*.75);
 vec3 F=F0+(1.-F0)*pow(1.-max(dot(N,V),0.),5.);
 vec3 col=(dif*nl+F*spec*nl*2.2)*uKeyC;
 float rim=pow(1.-max(dot(N,V),0.),3.)*max(dot(N,-L)*.6+.4,0.);col+=(dif+F0*2.)*uRimC*rim*(.3+.7*ao);
 col+=(dif+F0*.6)*uAmb*(.55+.45*N.y)*ao;
 vec3 R=reflect(-V,N);col+=F*uAmb*2.*smoothstep(-.2,.7,R.y)*ao*(1.-rough);
 for(int i=0;i<4;i++){if(uPL[i].w<=0.)continue;vec3 q=uPL[i].xyz-vW;float r2=dot(q,q);vec3 l=q/sqrt(r2);float at=uPL[i].w*uPL[i].w/(r2+uPL[i].w*uPL[i].w*.12);float k=max(dot(N,l),0.);vec3 h=normalize(l+V);col+=(dif*k+F*pow(max(dot(N,h),0.),mix(80.,8.,rough))*k*1.4)*uPC[i]*at*ao;}
 col*=mix(.45,1.,ao);col+=em+burn;
 if(uHiOn>0.){vec3 e=(uHiB-uHiA)*.02+.02;vec3 a=step(uHiA-e,vO)*step(vO,uHiB+e);float in1=a.x*a.y*a.z;float edge=pow(1.-abs(dot(N,V)),1.5);col=mix(col*mix(1.,.42,uHiOn*(1.-in1)),col*1.25+vec3(.16,.62,.78)*(.16+edge*.9),in1*uHiOn);}
 if(uScan>0.){float w=fract(uTime*.25)*400.-200.;col+=vec3(.1,.6,.8)*smoothstep(3.,0.,abs(vO.z-w))*uScan;}
 float dist=length(uEye-vW);col=mix(col,uFogC,1.-exp(-dist*uFog));o=vec4(col*uFade,1.);}
