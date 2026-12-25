uniform mat4 uViewProj;
uniform vec3 uCenter;
uniform vec2 uOffset;
uniform float uExtent;
attribute vec2 aPos;
varying vec2 vLocal;
varying vec2 vBoard;

void main() {
    vLocal = aPos * uExtent;
    // مختصات شبکه داخل یک دوره‌ی برد
    vBoard = vLocal + uOffset;
    gl_Position = uViewProj * vec4(uCenter.x + vLocal.x, 0.0, uCenter.z + vLocal.y, 1.0);
}
