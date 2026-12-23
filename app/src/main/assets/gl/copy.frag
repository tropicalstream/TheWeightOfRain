in vec2 vP; uniform sampler2D uTex; uniform vec4 uRect; out vec4 o; void main(){o=vec4(texture(uTex,uRect.xy+(vP*.5+.5)*uRect.zw).rgb,1.);}
