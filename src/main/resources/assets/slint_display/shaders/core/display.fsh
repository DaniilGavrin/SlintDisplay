#version 150
uniform sampler2D Sampler0;
in vec2 texCoord;
out vec4 fragColor;
void main(){vec4 c=texture(Sampler0,texCoord);if(c.a<0.01)discard;fragColor=vec4(c.rgb*c.a,1.0);}
