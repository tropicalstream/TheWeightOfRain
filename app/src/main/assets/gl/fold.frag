// The torn place in the middle of the gate, and the road that can be seen through it. The inside is a real depth, so each eye sees its own way in.
in vec2 vD; in vec3 vW; uniform vec3 uEye; uniform float uFold,uSlit,uHeat; out vec4 o;
void main(){vec2 ab=vec2(max(uSlit,.004),uFold);float q=length(vD/ab);if(abs(q-1.)<.12)q+=(fbm(vec3(vD*1.31,uTime*.15))-.5)*.10*smoothstep(.12,.05,abs(q-1.));float d=(q-1.)*min(ab.x,ab.y);if(d>.34)discard;
 float in1=smoothstep(.006,-.006,d);vec3 c=vec3(0.);
 if(in1>0.){vec3 r=normalize(vW-uEye);r.z=min(r.z,-.05);vec3 e=vec3(vD,0.);
  for(int k=0;k<2;k++){float R=k==0?1.12:2.3;vec2 a=r.xy;float A=dot(a,a)+1e-6,B=dot(e.xy,a),C=dot(e.xy,e.xy)-R*R;float t=(-B+sqrt(max(B*B-A*C,0.)))/A;if(t>90.)continue;vec3 p=e+r*t;float z=-p.z;float an=atan(p.y,p.x);float zz=z*.42+uTime*(2.2-.45*float(k));
   float tw=an+zz*(.20+.08*float(k))+sin(zz*.31)*.5;vec3 s=vec3(cos(tw),sin(tw),zz*.32)*vec3(.55,.55,1.)+float(k)*.37;float v=n3(s),w=n3(s*2.3+.4);float fil=pow(smoothstep(.095,.0,abs(v-.5)),2.)+.6*pow(smoothstep(.055,.0,abs(w-.5)),2.);float pu=smoothstep(.7,1.,sin(zz*1.7+an*2.)*.5+.5);
   vec3 tint=mix(vec3(.10,.42,.80),vec3(1.,.55,.18),smoothstep(.36,.64,.5+.5*sin(an*2.+zz*.7)));c+=tint*(.05+fil*.55+pu*fil*1.5)*exp(-t*.060);}
  c+=vec3(.7,.9,1.)*(exp(-length(r.xy/r.z)*13.)*1.3+uHeat*.35);}
 // the lip: where two places have been sewn together, and the stitches show
 float ang=atan(vD.y,vD.x);float st=.5,arc=0.;if(abs(d)<.3){st=n3(vec3(cos(ang)*2.1,sin(ang)*2.1,uTime*.5));arc=pow(smoothstep(.07,.0,abs(n3(vec3(vD*1.7,uTime*.45))-.5)),2.)*exp(-abs(d)*13.);}
 float lip=exp(-abs(d)*46.)*(1.1+1.3*st)+.28*exp(-abs(d)*11.);vec3 g=mix(vec3(.45,.80,1.),vec3(1.,.66,.28),smoothstep(.42,.66,st));
 c=c*in1+(g*lip+vec3(.6,.85,1.)*arc*1.5)*(1.+uHeat*1.2)*smoothstep(.34,.12,d);o=vec4(c,in1);}
