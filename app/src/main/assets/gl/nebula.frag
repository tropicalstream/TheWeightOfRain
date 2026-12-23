// Glowing gas in real depth. uKind 0 Orion wall, 1 Carina's two-lobed Homunculus, 2 pulsar wind.
in vec2 vP; uniform mat3 uCam; uniform vec2 uTan; uniform float uShift,uKind; uniform vec3 uEye,uA,uB; uniform sampler2D uImg; layout(location=0) out vec4 o;
void main(){vec3 d=normalize(uCam*vec3((vP.x-uShift)*uTan.x,vP.y*uTan.y,-1.));vec3 c=vec3(0.);float T=1.;float j=fract(52.98*fract(dot(floor(gl_FragCoord.xy),vec2(.06711,.00584))))*.8;
 if(uKind<.5){vec2 q=vec2(atan(d.x,-d.z)*.72,-asin(d.y)*.9)+.5;q=abs(fract(q*.5)*2.-1.);vec3 m=textureLod(uImg,q,.5).rgb;c+=m*m*.6;}
 for(int i=0;i<26;i++){float t=uKind<.5?(float(i)+j)*.17+.25:uKind<1.5?(float(i)+j)*.25+max(length(uEye*.01-vec3(0.,0.,-5.2))-3.2,.2):(float(i)+j)*.24+.2;vec3 p=uEye*.01+d*t;float den=0.;vec3 e=vec3(0.);
  if(T<.04)break;if(uKind<.5){float w=nz(p*.30+.1);float f=fbm(p*.21+vec3(w*.35,uTime*.0012,0.));den=smoothstep(.47,.74,f)*1.5;float ridge=smoothstep(.09,.0,abs(f-.53));e=mix(uA,uB,smoothstep(.35,.65,w))*(den*.055+ridge*.16);T*=1.-clamp(den*.11,0.,.6);}
  else if(uKind<1.5){vec3 q=p-vec3(0.,0.,-5.2);vec3 ax=normalize(vec3(.62,.74,.18));float z=dot(q,ax);float r=length(q-ax*z);float L=abs(z);float prof=1.05*sqrt(max(L*(2.5-L),0.));if(abs(r-prof)>.6&&(abs(z)>.25||r>2.6)&&length(q)>1.)continue;float sh=smoothstep(.42,.0,abs(r-prof)-.05*nz(q*1.4))*step(L,2.6);float f=smoothstep(.30,.72,fbm(q*.34+uTime*.0009));float disk=smoothstep(.22,.0,abs(z))*smoothstep(2.5,.5,r)*f;den=sh*(.12+f*f*1.6)+disk*.8;e=mix(uA*.7,uB,f*f)*den*.17;T*=1.-clamp(den*.13,0.,.6);e+=vec3(.9,.75,.6)*exp(-length(q)*4.5)*.35;}
  else{vec3 q=p-vec3(0.,0.,-3.6);float r=length(q);if(r>3.4)continue;float f=fz(q*.55);float fil=smoothstep(.10,.0,abs(f-.5));den=fil*smoothstep(3.4,1.,r);float tor=exp(-pow((length(q.xz)-1.1-.35*fract(uTime*.12))*6.,2.)-pow(q.y*5.,2.));e=uA*den*.10+uB*(exp(-r*1.4)*.05*f*3.+tor*.10);}
  c+=e*T;}
 o=vec4(c,1.);}
