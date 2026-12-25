precision mediump float;
varying vec4 vColor;

void main() {
    float d = length(gl_PointCoord - 0.5) * 2.0;
    float soft = smoothstep(1.0, 0.0, d);
    gl_FragColor = vec4(vColor.rgb + soft * soft * 0.2, vColor.a * soft);
}
