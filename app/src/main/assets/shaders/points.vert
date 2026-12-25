uniform mat4 uViewProj;
uniform float uPointScale;
attribute vec3 aPos;
attribute vec4 aColor;
attribute float aSize;
varying vec4 vColor;

void main() {
    gl_Position = uViewProj * vec4(aPos, 1.0);
    gl_PointSize = clamp(aSize * uPointScale / max(gl_Position.w, 0.1), 1.0, 96.0);
    vColor = aColor;
}
