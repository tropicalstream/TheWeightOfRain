// How living things move. Each gait is one people's way of being: the vertex moves, the model does not.
uniform float uFlex,uArm,uGait,uBeat; uniform vec4 uHand; uniform vec3 uPivot;
vec3 bend(vec3 o){if(uFlex<=0.||uGait<.5)return o;int g=int(uGait+.5);float T=uBeat;
 if(g==1){ // Keepers: a tending arm bends from the shoulder. A slow sway always, and one hand that goes where the work is
  float r=length(o.xz);if(r<2.8||o.y>1.32)return o;float k=(r-2.8)/4.4;float a=atan(o.z,o.x);vec3 p=o;p.y+=sin(T*1.3+a*2.)*k*k*.75*uFlex;p.xz*=1.-.05*k*uFlex*(1.+sin(T*.9+a*3.));
  if(uHand.w>0.){float d=abs(atan(sin(a-uArm),cos(a-uArm)));float w=smoothstep(.46,.30,d)*uHand.w;vec3 tip=vec3(cos(uArm)*7.1,-1.05,sin(uArm)*7.1);p=mix(p,o+(uHand.xyz-tip)*k*k*(1.6-.6*k),w);}return p;}
 if(g==2){ // the Choir: one long wave from throat to tail, and the fins a little behind it
  float w=T*.42,z=o.z/550.,tail=smoothstep(-.35,1.,z);float ax=abs(o.x)-64.;o.y+=sin(w-z*2.2)*(7.+46.*tail*tail)*uFlex;
  if(ax>0.){float u=ax/330.,s=sin(w-z*1.5+.9);o.y+=s*pow(u,1.35)*150.*uFlex;o.x*=1.-.10*u*abs(s)*uFlex;o.z+=cos(w-z*1.5+.9)*u*u*46.*uFlex;}return o;}
 if(g==3){ // a calf: the same wave, in a hurry
  vec3 d=o-uPivot;float ax=abs(d.x)-7.;d.y+=sin(T*2.1-d.z*.045)*(.5+(d.z+45.)*.07)*uFlex;if(ax>0.)d.y+=sin(T*2.1+.8)*pow(ax/37.,1.2)*17.*uFlex;return d+uPivot;}
 if(g==4){ // the orchard: it sways as if there were weather, and it leans toward whoever is there
  float r=length(o)/330.;float k=min(r*r,1.6);return o+(vec3(sin(T*.31+o.y*.010),.45*sin(T*.23+o.x*.011),cos(T*.27+o.z*.010))*15.*uFlex+uHand.xyz*uHand.w*62.)*k;}
 if(g==5){ // the Listener: breath, a tired head, and ears that never stop turning
  vec3 c=vec3(0.,-.25,-2.8),d=o-c;if(length(d)>1.5)return o;float b=sin(T*.75);if(d.y<.25)d.xz*=1.+.05*b*smoothstep(-1.2,-.3,d.y)*uFlex;d.y+=.014*b*smoothstep(-1.2,-.2,d.y)*uFlex;
  if(d.y>.12){float s=d.x<0.?-1.:1.,ax=abs(d.x)-.22;if(ax>0.){float a=(.42*sin(T*.47+s*1.4)+.30*sin(T*1.13+s*2.6)+.16*sin(T*2.9+s))*smoothstep(0.,.22,ax)*uFlex;vec2 p=mat2(cos(a),sin(a),-sin(a),cos(a))*vec2(ax,d.z);d.x=s*(.22+p.x);d.z=p.y;}
   float n=.09*sin(T*.29)*smoothstep(.12,.45,d.y)*uFlex;d.xy=vec2(d.x+n*(d.y-.12),d.y-n*d.x);}return c+d;}
 if(g==6){ // grown ships: they swim, and open and close like a hand
  float w=T*1.15,r=length(o.xy);if(o.z<-14.5&&r>4.5){float k=smoothstep(-14.,-38.,o.z);o.xy*=1.+.42*sin(w)*k*uFlex;o.z-=4.*cos(w)*k*uFlex;}o.y+=sin(w-o.z*.10)*(.5+3.4*smoothstep(-10.,30.,o.z))*uFlex;o.x+=cos(w*.5-o.z*.05)*1.6*smoothstep(-5.,30.,o.z)*uFlex;return o;}
 if(g==7){ // light pilgrims: hands held open, and the light fills them
  float r=length(o.xy);if(o.z<17.){float k=r*r/1936.,b=.5+.5*sin(T*.45);o.z+=k*(4.+11.*b+.9*sin(r*.22-T*1.7))*uFlex;o.xy*=1.-.13*k*b*uFlex;}return o;}
 if(g==8){ // the port: soft fingers that never tire of learning a new shape
  float r=length(o.xz);if(r<236.5||r>258.||abs(o.y)>12.5)return o;float a=atan(o.z,o.x),n=.2243995,c=floor(a/n+.5)*n;float k=smoothstep(236.5,250.,r)*(.5+.5*sin(T*.55+c*9.));float q=1.-.5*k*uFlex;o.y*=q;a=c+(a-c)*q;o.xz=r*vec2(cos(a),sin(a));return o;}
 return o;}
