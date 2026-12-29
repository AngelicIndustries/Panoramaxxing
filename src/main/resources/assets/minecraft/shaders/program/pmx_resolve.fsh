#version 120
uniform sampler2D DiffuseSampler;
uniform vec2 Crop;
uniform float Amount;
uniform vec3 RedRow, GreenRow, BlueRow;
varying vec2 uv;
void main() {
    vec3 c = texture2D(DiffuseSampler, (uv - 0.5) * Crop + 0.5).rgb;
    vec3 tint = vec3(dot(c, RedRow), dot(c, GreenRow), dot(c, BlueRow));
    gl_FragColor = vec4(mix(c, clamp(tint, 0.0, 1.0), Amount), 1.0);
}
