// A guest with what still lies on them. u_lay is as coarse as the rules are (48 by 60): red the dirt, green the stains, blue the crust (a half and more: there, and how much it still holds), alpha the suds.
// All unevenness comes from u_grit (tools/tile.py).
#ifdef GL_ES
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
#endif
varying vec4 v_color; varying vec2 v_texCoords;
uniform sampler2D u_texture; uniform sampler2D u_lay; uniform sampler2D u_grit; uniform sampler2D u_foam;
uniform float u_flash; uniform float u_slide; uniform float u_moss; uniform float u_hint; uniform vec3 u_stain;
float crust(vec2 at) { return smoothstep(.22, .30, texture2D(u_lay, at).b); }
void main() {
  vec2 uv = v_texCoords; vec4 base = texture2D(u_texture, uv); if (base.a < .01) discard;
  vec2 s1 = uv * vec2(1.6, 2.0); vec2 s2 = uv * vec2(4.0, 5.0) + .37; vec4 g1 = texture2D(u_grit, s1); vec4 g2 = texture2D(u_grit, s2);
  float up1 = g1.r - texture2D(u_grit, s1 + vec2(.010, .012)).r; float up2 = g2.r - texture2D(u_grit, s2 + vec2(.010, .012)).r;
  vec2 torn = uv + (vec2(g1.r, g2.r) - .5) * vec2(.030, .024); vec4 lay = texture2D(u_lay, torn); vec3 c = base.rgb;
  vec2 s3 = uv * vec2(2.4, 3.0) + .61; float hump = texture2D(u_grit, s3).b; float slope = hump - texture2D(u_grit, s3 + vec2(.017, .020)).b;
  // The film of dirt breaks up into patches as it goes.
  float n = (g1.b * .45 + g2.r * .55) * .52; float m = smoothstep(n, n + .20, lay.r * 1.25);
  vec3 mud = mix(vec3(.40, .29, .19), vec3(.55, .43, .29), g1.b) * (.80 + .35 * g2.r) + up2 * .22; c = mix(c, c * vec3(.34, .28, .21) + mud * .66, m * .95);
  // Stains: thick and shining.
  float t = (g1.r * .5 + g2.b * .5) * .55; float ms = smoothstep(t, t + .09, lay.g * 1.4); float in2 = smoothstep(t + .05, t + .30, lay.g * 1.4); c = mix(c, u_stain * (.70 + .5 * hump) + vec3(.62, .64, .66) * smoothstep(.15, .24, slope) * .55 + vec3(.10) * smoothstep(.02, .16, slope) + up2 * .05 + (1.0 - in2) * .05, ms * .97);
  // Crust: lit from the upper left, with a shadow on what lies below, and more cracks the less it holds.
  float k = smoothstep(.22, .30, lay.b); float lee = crust(torn - vec2(.016, .013)); c *= 1.0 - .50 * lee * (1.0 - k);
  float hold = clamp((lay.b - .5) * 2.0, 0.0, 1.0); float gap = smoothstep(.10 + hold * .80, .30 + hold * .80, g1.a); vec3 earth = mix(vec3(.47, .33, .21), vec3(.69, .55, .38), smoothstep(.3, .8, g1.b)); earth = mix(earth, vec3(.36, .45, .20), u_moss * smoothstep(.50, .66, hump + (g2.r - .5) * .30) * (.75 + .5 * g2.r));
  earth *= .84 + .24 * g1.r + up1 * .50 + up2 * .22 + slope * .75; earth += (1.0 - lee) * k * .16; earth *= 1.0 - .80 * gap; c = mix(c, earth, k);
  // Suds: thick lather (u_foam) in heaps with a bubbly edge, a shade where they lie on the skin, and beside them clear bubbles through which the skin is seen.
  vec2 run = vec2(0.0, u_slide); vec2 sb = uv * vec2(1.15, 1.44) - run; float b1 = texture2D(u_grit, sb).g; float lit = b1 - texture2D(u_grit, sb + vec2(.008, .010)).g; float f = lay.a * (1.0 - k);
  vec2 sh = uv * vec2(1.5, 1.88) + .23 - run; float heap = texture2D(u_grit, sh).b; float over = f * 1.18 - heap * .66 - (1.0 - b1) * .34; float cover = smoothstep(-.02, .035, over); float body = smoothstep(.0, .34, over);
  float wet = smoothstep(.04, .30, f); c *= 1.0 - .34 * smoothstep(-.17, .0, over) * (1.0 - cover) * wet; float clear = smoothstep(-.36, -.10, over) * wet * (1.0 - cover);
  float rim = step(.28, b1) * (1.0 - smoothstep(.33, .60, b1)); c = mix(c, vec3(.96, .99, 1.0), clear * (rim * .42 + clamp(lit * 1.6, 0.0, .55) + .06));
  float side = heap - texture2D(u_grit, sh + vec2(.030, .036)).b; vec3 foam = texture2D(u_foam, uv * vec2(1.7, 2.12) - run).rgb * (.86 + .15 * body) + side * .50 + lit * .10 * (1.0 - body); c = mix(c, foam, cover * (.90 + .08 * body));
  // What is left at the end blinks.
  c = mix(c, vec3(.97, .74, .20), clamp(max(max(m, ms), k), 0.0, 1.0) * u_hint);
  // The gleam that runs over a clean guest.
  float band = (uv.x + uv.y * .45) - (u_flash * 1.9 - .2); c += vec3(1.0, 1.0, .95) * (exp(-band * band * 260.0) + .5 * exp(-(band + .13) * (band + .13) * 900.0)) * .85;
  gl_FragColor = vec4(c, base.a) * v_color;
}
