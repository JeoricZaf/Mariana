#version 430
// Port of Tidewater Breakers.js lip sheet (MIT (c) 2026 DRG Software Solutions LLC): a ballistic
// curtain leaving the crest horizontally and falling in front of the concave face, extruded along
// the crest between neighbouring stations. No vertex buffer: gl_VertexID picks the station segment,
// the wave slot, the side and the profile vertex (2 on the back of the crest + NV - 2 on the curtain).
layout(std430, binding = 1) readonly buffer Crests { vec4 crests[]; };
uniform mat4 u_projectionView;
uniform int u_nv;        // profile vertices across the lip (8 / 12 / 16)
uniform float u_spacing; // station spacing (m)
out vec3 v_world;
out vec3 v_lipN;
out vec4 v_lip; // profile parameter, b, along-crest distance, curtain length
out float v_fade;

void main() {
    int perStrip = (u_nv - 1) * 6;
    int strip = gl_VertexID / perStrip;
    int r = gl_VertexID - strip * perStrip;
    int quad = r / 6, corner = r - quad * 6;
    // triangles (a, c, b) (b, c, d): a = (side 0, k), b = (side 0, k + 1), c = (side 1, k), d = (side 1, k + 1)
    uint side = (corner == 1 || corner == 4 || corner == 5) ? 1u : 0u;
    float k = float(quad + ((corner == 2 || corner == 3 || corner == 5) ? 1 : 0));
    uint seg = uint(strip >> 1), slot = uint(strip & 1);
    uint st = seg + side, ot = seg + 1u - side;
    uint e = st * 6u + slot * 3u, eo = ot * 6u + slot * 3u;
    vec4 c0 = crests[e], c1 = crests[e + 1u], c2 = crests[e + 2u];
    float mOther = crests[eo + 2u].w, bOther = crests[eo].w;
    // both ends of the segment must be the same wave and still a lip (else a quad collapses to one side)
    bool valid = c2.w > 0.5 && abs(mOther - c2.w) < 0.5 && c0.w < 1.25 && bOther < 1.25;

    vec3 root = c0.xyz;
    float b = c0.w;
    vec3 back = c1.xyz;
    float H = c1.w;
    vec3 d3 = vec3(c2.x, 0.0, c2.y);
    float trough = c2.z;
    float q = clamp(b / 0.9, 0.0, 1.35);
    float Xi = max(H * 0.8, 0.05);
    float Yi = max(root.y - trough, 0.05);
    // profile parameter: -1, -0.45 on the back of the crest, then 0..1 along the curtain
    float pv = k < 0.5 ? -1.0 : (k < 1.5 ? -0.45 : (k - 2.0) / float(u_nv - 3));
    float xl = Xi * q * max(pv, 0.0);
    float fl = xl / Xi;
    vec3 onLip = root + d3 * xl + vec3(0.0, -Yi * fl * fl, 0.0); // ballistic: leaves the crest horizontally
    vec3 onCap = mix(root, back, max(-pv, 0.0)) + vec3(0.0, 0.012, 0.0);
    v_world = pv < 0.0 ? onCap : onLip;
    // outward normal of the curtain (upper surface of the lip)
    v_lipN = normalize(vec3(0.0, 1.0, 0.0) + d3 * (Yi * 2.0 * xl / (Xi * Xi)));
    v_lip = vec4(pv, b, float(st) * u_spacing, Xi * q + Yi * q * q);
    // the cap fades in over the crest; once the jet has re-entered the water the curtain is gone
    v_fade = smoothstep(-1.0, -0.1, pv) * smoothstep(0.02, 0.12, q) * (1.0 - smoothstep(1.0, 1.2, b));
    gl_Position = valid ? u_projectionView * vec4(v_world, 1.0) : vec4(2.0, 2.0, 2.0, 1.0);
}
