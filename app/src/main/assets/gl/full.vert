out vec2 vP; void main(){vP=vec2(float((gl_VertexID<<1)&2),float(gl_VertexID&2))*2.-1.;gl_Position=vec4(vP,.99999,1.);}
