// Inside the root. Distance is folded, so the walls pass far faster than the ship moves.
in vec2 vP; uniform mat3 uCam; uniform vec2 uTan,uBend; uniform float uShift,uGo,uCalm; uniform vec3 uEye; layout(location=0) out vec4 o;
void main(){vec3 d=normalize(uCam*vec3((vP.x-uShift)*uTan.x,vP.y*uTan.y,-1.));vec3 c=vec3(0.);
 for(int k=0;k<3;k++){float R=k==0?3.2:k==1?5.6:9.5;vec3 e=vec3(uEye.xy*.12,0.);vec2 a=d.xy;float A=dot(a,a),B=dot(e.xy,a),C=dot(e.xy,e.xy)-R*R;float t=(-B+sqrt(max(B*B-A*C,0.)))/max(A,1e-5);if(t>260.)continue;vec3 p=e+d*t;float z=-p.z;p.xy-=uBend*z*z*.0011;float an=atan(p.y,p.x);float zz=z*.16+uGo*(1.4-.3*float(k));
  float twist=an+zz*(.22+.1*float(k))+sin(zz*.31)*.5;vec3 q=vec3(cos(twist),sin(twist),zz*.32)*vec3(.55,.55,1.)+float(k)*.37;float v=n3(q);float w=n3(q*2.3+.4);float fil=pow(smoothstep(.085,.0,abs(v-.5)),2.)+.6*pow(smoothstep(.05,.0,abs(w-.5)),2.);float pulse=smoothstep(.75,1.,sin(zz*1.7+an*2.)*.5+.5);float fade=exp(-t*.030)*smoothstep(.4,3.,t);
  vec3 tint=mix(vec3(.10,.42,.75),vec3(1.,.55,.18),smoothstep(.40,.62,n3(q*.5)));c+=tint*(fil*.30+pulse*fil*1.1)*fade;}
 float core=exp(-length(d.xy-uBend*.02)*16.);c+=vec3(.7,.9,1.)*core*.9;o=vec4(c*uCalm,1.);}
