#version 120
attribute vec4 Position;
uniform mat4 ProjMat;
uniform vec2 OutSize;
varying vec2 uv;
void main() {
    gl_Position = vec4((ProjMat * vec4(Position.xy, 0.0, 1.0)).xy, 0.2, 1.0);
    uv = vec2(Position.x / OutSize.x, 1.0 - Position.y / OutSize.y);
}
