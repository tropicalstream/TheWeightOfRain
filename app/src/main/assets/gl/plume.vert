layout(location=0) in vec4 aP; uniform mat4 uVP,uModel; out vec2 vU; out vec3 vL; void main(){vU=vec2(aP.w,aP.z);vL=aP.xyz;gl_Position=uVP*uModel*vec4(aP.xyz,1.);}
