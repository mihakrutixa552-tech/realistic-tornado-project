#version 150
uniform sampler2D Sampler0;
uniform sampler2D Sampler1;
in vec2 ndc;
out vec4 fragColor;

float dist(vec2 uv) { return 1.0 / max(1.0 - textureLod(Sampler1, uv, 0.0).r, 0.00002); }

// Увеличение облаков до размера экрана с учётом глубины: контуры блоков остаются чёткими.
void main() {
    vec2 size = vec2(textureSize(Sampler0, 0)), px = 1.0 / size;
    vec2 uv = ndc * 0.5 + 0.5;
    // Bilinear reconstruction with depth rejection. Four taps instead of a 3x3 Gaussian.
    vec2 cell=floor(uv*size-0.5)+0.5, f=uv*size-cell;
    float here=dist(uv), w=0.0;
    vec4 sum=vec4(0.0);
    for(int y=0;y<=1;y++) for(int x=0;x<=1;x++) {
        vec2 offset=vec2(float(x),float(y));
        vec2 at=clamp((cell+offset)*px,0.5*px,1.0-0.5*px);
        vec2 weights=mix(1.0-f,f,offset);
        float k=(weights.x*weights.y+0.004)/(0.012+abs(dist(at)-here)/here);
        sum+=textureLod(Sampler0,at,0.0)*k;
        w+=k;
    }
    vec4 c = sum / w;
    if (c.a < 0.003) discard;
    float grain = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715)))) - 0.5;
    fragColor = vec4(max(c.rgb + grain * c.a / 255.0, 0.0), c.a);
}
