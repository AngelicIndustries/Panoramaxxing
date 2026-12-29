#version 120
uniform sampler2D DiffuseSampler;
uniform vec2 InTexel;
varying vec2 uv;
void main() {
    // Two linear samples per axis yield a 1:3:3:1 low-pass before decimation.
    vec2 d = 0.75 * InTexel;
    vec2 e = vec2(d.x, -d.y);
    vec3 sum = texture2D(DiffuseSampler, uv - d).rgb + texture2D(DiffuseSampler, uv + d).rgb
             + texture2D(DiffuseSampler, uv - e).rgb + texture2D(DiffuseSampler, uv + e).rgb;
    gl_FragColor = vec4(sum * 0.25, 1.0);
}
