uniform mat4 uViewProj;
uniform mat4 uModel;
uniform vec3 uCenter;
attribute vec3 aPos;
attribute vec3 aNormal;
attribute vec4 aColor;
varying vec3 vNormal;
varying vec3 vWorld;
varying vec4 vColor;

void main() {
    vec4 world = uModel * vec4(aPos, 1.0);
    // نسبت به مرکز دید تا عددها کوچک بمانند
    vWorld = world.xyz - uCenter;
    vNormal = mat3(uModel[0].xyz, uModel[1].xyz, uModel[2].xyz) * aNormal;
    vColor = aColor;
    gl_Position = uViewProj * world;
}
