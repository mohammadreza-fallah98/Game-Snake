uniform mat4 uViewProj;
uniform mat4 uModel;
attribute vec3 aPos;
attribute vec4 aColor;
varying float vAlpha;

void main() {
    vAlpha = aColor.a;
    gl_Position = uViewProj * uModel * vec4(aPos, 1.0);
}
