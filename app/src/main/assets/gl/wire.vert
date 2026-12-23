layout(location=0) in vec3 aP; layout(location=3) in vec4 aC; uniform mat4 uVP; out vec4 vC; void main(){vC=aC;gl_Position=uVP*vec4(aP,1.);gl_PointSize=5.;}
