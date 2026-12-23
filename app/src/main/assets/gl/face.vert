layout(location=0) in vec3 aP; layout(location=1) in vec4 aN; layout(location=3) in vec4 aC; layout(location=4) in uvec4 aM;
layout(location=5) in vec4 d0; layout(location=6) in vec4 d1; layout(location=7) in vec4 d2; layout(location=8) in vec4 d3; layout(location=9) in vec4 d4; layout(location=10) in vec4 d5;
uniform mat4 uVP,uModel; uniform float uW[6]; uniform vec3 uTurn,uEyeL,uEyeR; out vec3 vW,vN,vO,vEn; out vec4 vC; flat out int vMat;
mat3 rot(vec3 a){float cy=cos(a.y),sy=sin(a.y),cx=cos(a.x),sx=sin(a.x),cz=cos(a.z),sz=sin(a.z);return mat3(cy,0.,-sy,0.,1.,0.,sy,0.,cy)*mat3(1.,0.,0.,0.,cx,sx,0.,-sx,cx)*mat3(cz,sz,0.,-sz,cz,0.,0.,0.,1.);}
void main(){vec3 p=aP+d0.xyz*uW[0]+d1.xyz*uW[1]+d2.xyz*uW[2]+d3.xyz*uW[3]+d4.xyz*uW[4]+d5.xyz*uW[5];vO=aP;vMat=int(aM.x);vEn=aN.xyz;
 float k=smoothstep(-.21,-.10,aP.y);vec3 pv=vec3(0.,-.15,-.07);mat3 R=rot(uTurn*k);p=R*(p-pv)+pv;vec4 w=uModel*vec4(p,1.);vW=w.xyz;vN=mat3(uModel)*(R*aN.xyz);vC=aC;gl_Position=uVP*w;}
