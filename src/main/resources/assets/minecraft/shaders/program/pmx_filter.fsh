#version 120
uniform sampler2D DiffuseSampler;
uniform vec2 StepUV;
uniform float Middle;
uniform vec4 Pair0, Pair1, Pair2;
varying vec2 uv;

vec3 taps(vec2 pair) {
    vec2 offset = StepUV * pair.x;
    return pair.y * (texture2D(DiffuseSampler, uv + offset).rgb
                   + texture2D(DiffuseSampler, uv - offset).rgb);
}

void main() {
    vec3 c = texture2D(DiffuseSampler, uv).rgb * Middle;
    c += taps(Pair0.xy) + taps(Pair0.zw);
    c += taps(Pair1.xy) + taps(Pair1.zw);
    c += taps(Pair2.xy) + taps(Pair2.zw);
    gl_FragColor = vec4(c, 1.0);
}
