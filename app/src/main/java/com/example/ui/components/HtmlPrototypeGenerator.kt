package com.example.ui.components

import android.graphics.Color as AndroidColor
import com.example.domain.model.ForgeProject
import com.example.domain.model.WebLayoutTemplate

object HtmlPrototypeGenerator {

    fun generateHtml(project: ForgeProject): String {
        val cfg = project.webConfig
        val style = cfg.surfaceStyle
        val radius = cfg.cornerRadiusDp
        val accent = cfg.accentHex

        // Serialize subset of mesh vertices & faces so the exported HTML prototype renders a real interactive 3D canvas!
        val vertsJson = project.meshData.vertices.joinToString(",") {
            "[${"%.3f".format(it.x)},${"%.3f".format(it.y)},${"%.3f".format(it.z)}]"
        }
        val facesJson = project.meshData.faces.take(360).joinToString(",") { face ->
            val idxStr = face.indices.joinToString(",")
            val hex = String.format("#%06X", 0xFFFFFF and face.argbColor)
            """{"i":[$idxStr],"c":"$hex"}"""
        }

        val layoutCss = when (cfg.layoutTemplate) {
            WebLayoutTemplate.HERO_SHOWCASE -> ".hero { display:grid; grid-template-columns:1fr; gap:20px; text-align:center; }"
            WebLayoutTemplate.EDITORIAL_SPLIT -> ".hero { display:grid; grid-template-columns:repeat(auto-fit,minmax(260px,1fr)); gap:24px; align-items:center; text-align:left; }"
            WebLayoutTemplate.PRODUCT_LOOKBOOK -> ".hero { display:flex; flex-direction:column-reverse; gap:20px; text-align:left; }"
        }

        val specsHtml = if (cfg.showSpecsTable) {
            """
            <div class="specs">
              <div class="spec-item"><span>Vertices</span><strong>${project.meshData.vertexCount}</strong></div>
              <div class="spec-item"><span>Triangles</span><strong>${project.meshData.triangleCount}</strong></div>
              <div class="spec-item"><span>UV Packing</span><strong>${project.meshData.uvCoveragePercent}%</strong></div>
              <div class="spec-item"><span>Roughness</span><strong>${"%.2f".format(project.meshData.avgRoughness)}</strong></div>
            </div>
            """.trimIndent()
        } else ""

        val wireframeBtnHtml = if (cfg.showWireframeToggle) {
            """<button class="btn-ghost" onclick="toggleWire()">Wireframe</button>"""
        } else ""

        val controlsHtml = if (cfg.showTurntableControls) {
            """
            <div class="stage-bar">
              <button class="btn-ghost" onclick="toggleSpin()">Auto-Spin</button>
              $wireframeBtnHtml
            </div>
            """.trimIndent()
        } else ""

        return """
<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0" />
<title>${escapeHtml(cfg.headline)}</title>
<style>
  :root {
    --bg: ${style.bgHex};
    --card: ${style.cardHex};
    --text: ${style.textHex};
    --accent: $accent;
    --radius: ${radius}px;
  }
  * { box-sizing: border-box; margin: 0; padding: 0; }
  body {
    font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
    background: var(--bg);
    color: var(--text);
    line-height: 1.5;
    padding: 20px;
  }
  .container { max-width: 960px; margin: 0 auto; }
  .badge {
    display: inline-block;
    padding: 6px 12px;
    border-radius: 999px;
    background: color-mix(in srgb, var(--accent) 18%, transparent);
    color: var(--accent);
    font-size: 11px;
    font-weight: 700;
    letter-spacing: 0.08em;
    margin-bottom: 12px;
  }
  h1 { font-size: clamp(1.7rem, 4vw, 2.7rem); line-height: 1.15; margin-bottom: 12px; }
  .sub { opacity: 0.8; font-size: 0.95rem; margin-bottom: 20px; }
  .cta {
    display: inline-block;
    background: var(--accent);
    color: #08101E;
    font-weight: 700;
    padding: 12px 22px;
    border-radius: var(--radius);
    border: none;
    cursor: pointer;
    font-size: 0.95rem;
  }
  $layoutCss
  .stage-card {
    background: var(--card);
    border: 1px solid rgba(128,150,200,0.22);
    border-radius: var(--radius);
    padding: 14px;
    position: relative;
  }
  canvas { width: 100%; height: 260px; display: block; border-radius: calc(var(--radius) - 4px); background: radial-gradient(circle at center, #18233E 0%, #090E1B 100%); }
  .stage-bar { display: flex; gap: 8px; margin-top: 10px; justify-content: center; }
  .btn-ghost {
    background: transparent;
    border: 1px solid rgba(128,150,200,0.35);
    color: var(--text);
    padding: 6px 12px;
    border-radius: 999px;
    font-size: 12px;
    cursor: pointer;
  }
  .features { display: grid; grid-template-columns: repeat(auto-fit, minmax(210px, 1fr)); gap: 14px; margin-top: 24px; }
  .card {
    background: var(--card);
    border: 1px solid rgba(128,150,200,0.2);
    border-radius: var(--radius);
    padding: 16px;
  }
  .card h3 { font-size: 1rem; margin-bottom: 6px; color: var(--accent); }
  .card p { font-size: 0.85rem; opacity: 0.8; }
  .specs { display: grid; grid-template-columns: repeat(4, 1fr); gap: 10px; margin-top: 18px; }
  .spec-item { background: var(--card); border-radius: calc(var(--radius) - 4px); padding: 10px; text-align: center; border: 1px solid rgba(128,150,200,0.18); }
  .spec-item span { display: block; font-size: 11px; opacity: 0.65; }
  .spec-item strong { font-size: 14px; color: var(--accent); }
</style>
</head>
<body>
<div class="container">
  <section class="hero">
    <div>
      <span class="badge">${escapeHtml(cfg.badgeText)}</span>
      <h1>${escapeHtml(cfg.headline)}</h1>
      <p class="sub">${escapeHtml(cfg.subheadline)}</p>
      <button class="cta">${escapeHtml(cfg.ctaText)}</button>
    </div>
    <div class="stage-card">
      <canvas id="stage"></canvas>
      $controlsHtml
    </div>
  </section>
  $specsHtml
  <section class="features">
    <div class="card"><h3>${escapeHtml(cfg.feature1Title)}</h3><p>${escapeHtml(cfg.feature1Desc)}</p></div>
    <div class="card"><h3>${escapeHtml(cfg.feature2Title)}</h3><p>${escapeHtml(cfg.feature2Desc)}</p></div>
    <div class="card"><h3>${escapeHtml(cfg.feature3Title)}</h3><p>${escapeHtml(cfg.feature3Desc)}</p></div>
  </section>
</div>
<script>
const V = [$vertsJson];
const F = [$facesJson];
const c = document.getElementById('stage');
const ctx = c.getContext('2d');
let yaw = 0.6, pitch = -0.25, spin = ${cfg.autoRotate3D}, wire = false, drag = false, lx = 0, ly = 0;
c.addEventListener('pointerdown', e => { drag = true; lx = e.clientX; ly = e.clientY; });
window.addEventListener('pointerup', () => drag = false);
window.addEventListener('pointermove', e => {
  if (!drag) return;
  yaw += (e.clientX - lx) * 0.01;
  pitch = Math.max(-1.2, Math.min(1.2, pitch + (e.clientY - ly) * 0.01));
  lx = e.clientX; ly = e.clientY;
});
function toggleSpin() { spin = !spin; }
function toggleWire() { wire = !wire; }
function draw() {
  const w = c.width = c.clientWidth * devicePixelRatio;
  const h = c.height = c.clientHeight * devicePixelRatio;
  ctx.clearRect(0, 0, w, h);
  if (spin && !drag) yaw += 0.015;
  const cy = Math.cos(yaw), sy = Math.sin(yaw), cp = Math.cos(pitch), sp = Math.sin(pitch);
  const scale = Math.min(w, h) * 0.62, dist = 3.2;
  const tv = V.map(v => {
    const x1 = v[0]*cy + v[2]*sy, z1 = -v[0]*sy + v[2]*cy;
    const y2 = v[1]*cp - z1*sp, z2 = v[1]*sp + z1*cp;
    const f = scale / Math.max(0.7, dist - z2);
    return [w/2 + x1*f, h/2 - y2*f, z2];
  });
  const sorted = F.map(f => {
    let az = 0;
    for (const idx of f.i) az += tv[idx][2];
    return { f, az: az / f.i.length };
  }).sort((a,b) => a.az - b.az);
  for (const item of sorted) {
    const pts = item.f.i.map(idx => tv[idx]);
    ctx.beginPath();
    ctx.moveTo(pts[0][0], pts[0][1]);
    for (let k=1; k<pts.length; k++) ctx.lineTo(pts[k][0], pts[k][1]);
    ctx.closePath();
    ctx.fillStyle = wire ? 'rgba(15,23,42,0.25)' : item.f.c;
    ctx.fill();
    ctx.strokeStyle = wire ? '$accent' : 'rgba(255,255,255,0.12)';
    ctx.lineWidth = wire ? 1.5 : 0.7;
    ctx.stroke();
  }
  requestAnimationFrame(draw);
}
draw();
</script>
</body>
</html>
        """.trimIndent()
    }

    private fun escapeHtml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
