// Every round thing: planets, moons, stars, neutron stars and rings. Analytic spheres, never polygons.
in vec2 vP; uniform mat3 uCam; uniform vec2 uTan; uniform float uShift; uniform vec3 uEye,uPos,uSun,uAtm,uTint; uniform float uR,uSpinA,uKind,uCloud,uNight,uRing,uLit; uniform vec3 uAxis; uniform sampler2D uTex,uTexC,uTexN; layout(location=0) out vec4 o;
vec2 eq(vec3 n){return vec2(atan(n.z,n.x)/6.28318+.5+uSpinA,.5-asin(clamp(n.y,-1.,1.))/3.14159);}
vec3 tx(sampler2D s,vec2 u){vec2 a=dFdx(u),b=dFdy(u);if(abs(a.x)>.5)a.x-=sign(a.x);if(abs(b.x)>.5)b.x-=sign(b.x);vec3 c=textureGrad(s,u,a,b).rgb;return c*c;}
void main(){vec3 d=normalize(uCam*vec3((vP.x-uShift)*uTan.x,vP.y*uTan.y,-1.));vec3 oc=uEye-uPos;float b=dot(oc,d),c=dot(oc,oc)-uR*uR,h=b*b-c;vec3 ax=normalize(uAxis),e1=normalize(cross(ax,vec3(.3,.1,1.))),e2=cross(ax,e1);mat3 W=mat3(e1,ax,e2);
 float rm=sqrt(max(dot(oc,oc)-b*b,0.));vec3 S=normalize(uSun);vec4 col=vec4(0.);float t=-b-sqrt(max(h,0.));
 if(uKind>=20.){ // a star: granulation, limb darkening, prominences
  float g=0.;if(h>0.&&t>0.){vec3 n=(oc+d*t)/uR;float mu=sqrt(max(dot(n,-d),0.));vec3 q=n*vec3(1.,1.,1.);float f=fz(q*.9+uTime*.004)+.6*nz(q*3.1-uTime*.01);float spot=smoothstep(.40,.30,nz(q*.35+.3));col=vec4(uTint*(.35+1.1*f)*(.25+.75*mu)*(1.-.8*spot)*uLit,1.);}
  float x=max(rm/uR-1.,0.);vec3 pn=normalize(oc+d*max(-b,0.));float st=fz(pn*.8+vec3(0.,uTime*.006,0.));float cor=exp(-x*5.)*(.25+1.6*st*st)+.05/(x*x*8.+.25)*.25;if(b<0.)col.rgb+=uTint*cor*uLit*(1.-col.a)*(1.+uCloud*4.*smoothstep(.45,.75,st)*exp(-x*2.));
  o=vec4(col.rgb,max(col.a,min(1.,cor)));return;}
 if(h>0.&&t>0.){vec3 n=(oc+d*t)/uR;vec3 l=transpose(W)*n;float nl=dot(n,S);vec3 a;float spec=0.;vec3 em=vec3(0.);float day=smoothstep(-.08,.25,nl);
  if(uKind<.5){vec2 u=eq(l);a=tx(uTex,u)*uTint;if(uCloud>0.){float cl=tx(uTexC,u+vec2(uTime*.0006,0.)).r;float oc2=step(a.r*1.15,a.b)*step(a.g,a.b*1.25);vec3 H=normalize(S-d);float gl=max(dot(n,H),0.);spec=(pow(gl,420.)*.30+pow(gl,38.)*.07)*(.55+.9*nz(l*9.+uTime*.004))*oc2*(1.-cl);a=mix(a*1.15,vec3(.86),cl*uCloud);}if(uNight>0.)em=tx(uTexN,u)*vec3(1.6,1.1,.55)*uNight*(1.-day)*2.2;}
  else if(uKind<1.5){ // Harbor: green tidal mats, orange evening seas
   float hgt=fz(l*.42+.17)+.32*nz(l*1.7);float land=smoothstep(.60,.63,hgt);float mat1=smoothstep(.585,.61,hgt)*(1.-land);vec3 sea=mix(vec3(.004,.022,.045),vec3(.01,.10,.12),smoothstep(.45,.6,hgt));a=mix(sea,vec3(.07,.16,.05),mat1);a=mix(a,mix(vec3(.14,.10,.07),vec3(.05,.13,.04),nz(l*3.)),land);float cl=smoothstep(.48,.72,fz(l*vec3(.8,2.2,.8)+uTime*.0009+.4));a=mix(a,vec3(.8),cl*.85);vec3 H=normalize(S-d);spec=pow(max(dot(n,H),0.),160.)*(1.-land)*(1.-cl)*.9;}
  else if(uKind<2.5){float f=fz(l*.7+uCloud);float g=nz(l*4.+uCloud);a=uTint*(.25+1.2*f*g*2.);a=mix(a,vec3(.5),smoothstep(.75,.95,abs(l.y)+.2*g)*.6);if(uNight>0.)em=vec3(1.,.28,.05)*smoothstep(.05,.0,abs(nz(l*.9+uCloud)-.5))*uNight*(1.2-day);}
  else{float bd=nz(vec3(.1,l.y*1.4+.1*nz(l*1.1),uCloud));a=uTint*(.4+1.1*bd);}
  vec3 lim=mix(vec3(1.),vec3(1.2,.55,.3),smoothstep(.3,.0,nl)*step(.01,dot(uAtm,uAtm)));vec3 lit=a*max(nl,0.)*lim*1.5+spec*vec3(1.,.9,.7)*day;float fr=pow(1.-max(dot(n,-d),0.),3.);
  if(uRing>0.){vec3 sp=n*uR;float k=dot(ax,S);float q=-dot(ax,sp)/k;if(q>0.){float rr=length(sp+S*q)/uR;if(rr>1.24&&rr<2.27)lit*=1.-.75*smoothstep(1.24,1.5,rr)*(1.-smoothstep(1.95,1.955,rr)+smoothstep(2.02,2.025,rr));}}
  col=vec4((lit+em+uAtm*fr*(day*1.6+.02))*uLit,1.);}
 else if(b<0.){float x=(rm-uR)/uR;vec3 n=normalize(oc-d*b);float day=smoothstep(-.25,.35,dot(n,S));float a=exp(-x*38.)*dot(uAtm,vec3(.33))*2.;col=vec4(uAtm*exp(-x*38.)*1.5*day*uLit,clamp(a,0.,1.)*.5);}
 if(uRing>0.){float dn=dot(d,ax);float q=-dot(oc,ax)/dn;if(q>0.&&(h<0.||q<t||t<0.)){vec3 p=oc+d*q;float r=length(p)/uR;if(r>1.24&&r<2.27){float w=fwidth(r);float n=mix(.5+.5*sin(r*140.)*sin(r*47.+2.),.5,smoothstep(.01,.05,w));n=.35+.65*n*nz(vec3(r*2.7,.2,.3))*1.7;float c1=smoothstep(1.24,1.30,r)*mix(.35,1.,smoothstep(1.50,1.53,r));float cas=1.-smoothstep(1.945,1.955,r)*smoothstep(2.03,2.02,r)*.96;float enk=1.-smoothstep(.006,.002,abs(r-2.214));float A=n*c1*cas*enk*smoothstep(2.27,2.26,r);
   float grain=nz(vec3(p.xz*.9,.5));A*=.8+.4*grain;float bs=dot(-p,S);float shd=bs>0.&&length(cross(p,S))<uR?.03:1.;float lit=abs(dot(ax,S))*.8+.3;float fwd=pow(max(dot(d,S),0.),6.)*1.4;vec3 rc=vec3(.80,.68,.52)*A*lit*shd*(1.+fwd);col=vec4(mix(col.rgb,rc*uLit,clamp(A*1.3,0.,1.)),max(col.a,A));}}}
 o=col;}
