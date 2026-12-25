package com.SnapToonAI.tahir.engine

import android.content.Context
import android.net.Uri
import android.util.Base64
import com.SnapToonAI.tahir.model.CartoonProject
import com.SnapToonAI.tahir.model.VideoStyleMode
import org.json.JSONArray
import org.json.JSONObject

object SnapToonStageBuilder {

    fun buildStageHtml(
        context: Context,
        project: CartoonProject,
        previewAutoPlay: Boolean = true
    ): String {
        if (project.mode == VideoStyleMode.THREE_D_WEBGL) {
            return WebGL3DStageBuilder.buildStageHtml(project, previewAutoPlay)
        }
        val w = project.format.width
        val h = project.format.height

        val charsJson = JSONArray()
        project.characters.forEach { ch ->
            charsJson.put(JSONObject().apply {
                put("id", ch.id)
                put("name", ch.name)
                put("role", ch.role)
                put("shirtHex", ch.shirtHex)
                put("pantsHex", ch.pantsHex)
                put("skinHex", ch.skinHex)
                put("hairHex", ch.hairHex)
                put("hatType", ch.hatType)
                put("accessory", ch.accessory)
                put("species", ch.species)
                put("hairStyle", ch.hairStyle)
                put("outfit", ch.outfit)
                put("handProp", ch.handProp)
                put("pose", ch.pose)
            })
        }

        val scenesJson = JSONArray()
        project.scenes.forEach { sc ->
            val imgData = sc.uploadedImageUri?.let { encodeImageDataUrl(context, Uri.parse(it)) } ?: ""
            scenesJson.put(JSONObject().apply {
                put("sceneNumber", sc.sceneNumber)
                put("title", sc.title)
                put("place", sc.place)
                put("activeCharacterIds", JSONArray(sc.activeCharacterIds))
                put("props", JSONArray(sc.props))
                put("accentHex", sc.accentHex)
                put("bgDrawJs", sc.bgDrawJs)
                put("customDrawJs", sc.customDrawJs)
                put("imgDataUrl", imgData)
                put("chromaKeyEnabled", sc.chromaKeyEnabled)
            })
        }

        val safeChars = charsJson.toString()
            .replace("</script", "<\\/script", ignoreCase = true)
            .replace("\u2028", "\\u2028")
            .replace("\u2029", "\\u2029")
        val safeScenes = scenesJson.toString()
            .replace("</script", "<\\/script", ignoreCase = true)
            .replace("\u2028", "\\u2028")
            .replace("\u2029", "\\u2029")
        val safeTitle = JSONObject.quote(project.title)

        return """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width, initial-scale=1.0, user-scalable=no" />
<style>
  * { margin: 0; padding: 0; box-sizing: border-box; }
  html, body { width: 100%; height: 100%; background: #E0F2FE; overflow: hidden; }
  canvas { width: 100%; height: 100%; display: block; object-fit: contain; }
</style>
</head>
<body>
<canvas id="stage" width="$w" height="$h"></canvas>
<script>
const W = $w;
const H = $h;
const MODE = "${project.mode.name}";
const PROJECT_TITLE = $safeTitle;
const CHARS = $safeChars;
const SCENES = $safeScenes;

const canvas = document.getElementById('stage');
const ctx = canvas.getContext('2d');

// Pre-compile optional AI custom scene draw functions safely
const BG_FNS = SCENES.map(sc => {
  if (!sc.bgDrawJs || !sc.bgDrawJs.trim()) return null;
  try { return new Function('ctx', 'w', 'h', 't', 'p', 'camShift', sc.bgDrawJs); }
  catch (e) { return null; }
});

const CUSTOM_FNS = SCENES.map(sc => {
  if (!sc.customDrawJs || !sc.customDrawJs.trim()) return null;
  try { return new Function('ctx', 'w', 'h', 't', 'p', 'mouth', 'emotion', sc.customDrawJs); }
  catch (e) { return null; }
});

function drawCleanBackdrop(c, w, h, accentHex, t, camShift, isPencil) {
  if (isPencil) {
    c.fillStyle = '#FFFFFF'; c.fillRect(0, 0, w, h);
    c.strokeStyle = 'rgba(15, 23, 42, 0.06)'; c.lineWidth = 1;
    for (let y = 44; y < h; y += 44) { c.beginPath(); c.moveTo(0, y); c.lineTo(w, y); c.stroke(); }
    c.strokeStyle = '#0F172A'; c.lineWidth = 2.6;
    roughLine(c, 24, h * 0.72, w - 24, h * 0.72, Math.floor(t * 6) + 7, 2.0);
    return;
  }
  const g = c.createLinearGradient(0, 0, 0, h);
  g.addColorStop(0, '#E0F2FE');
  g.addColorStop(0.65, '#F8FAFC');
  g.addColorStop(1, accentHex || '#CBD5E1');
  c.fillStyle = g; c.fillRect(0, 0, w, h);
  c.fillStyle = 'rgba(15,23,42,0.08)';
  c.fillRect(0, h * 0.73, w, h * 0.27);
}

// Preload uploaded images for Image-to-Video / Chroma Studio
const LOADED_IMGS = {};
SCENES.forEach((sc, idx) => {
  if (sc.imgDataUrl) {
    const img = new Image();
    img.src = sc.imgDataUrl;
    LOADED_IMGS[idx] = img;
  }
});

// Universal rounded-rectangle helper (zero roundRect compatibility crashes on older WebViews!)
function rrPath(c, x, y, w, h, r) {
  const rad = Math.max(0, Math.min(r, Math.abs(w) / 2, Math.abs(h) / 2));
  c.beginPath();
  c.moveTo(x + rad, y);
  c.lineTo(x + w - rad, y);
  c.quadraticCurveTo(x + w, y, x + w, y + rad);
  c.lineTo(x + w, y + h - rad);
  c.quadraticCurveTo(x + w, y + h, x + w - rad, y + h);
  c.lineTo(x + rad, y + h);
  c.quadraticCurveTo(x, y + h, x, y + h - rad);
  c.lineTo(x, y + rad);
  c.quadraticCurveTo(x, y, x + rad, y);
  c.closePath();
}

// Deterministic pseudo-random helper for Rough.js-style Line Boil (holds seed for 4 frames)
function boilRand(seed) {
  const x = Math.sin(seed * 127.1 + 311.7) * 43758.5453123;
  return x - Math.floor(x) - 0.5;
}

function roughLine(c, x1, y1, x2, y2, seed, amp) {
  const a = amp || 2.2;
  const mx = (x1 + x2) / 2 + boilRand(seed + 1) * a * 2.2;
  const my = (y1 + y2) / 2 + boilRand(seed + 2) * a * 2.2;
  c.beginPath();
  c.moveTo(x1 + boilRand(seed + 3) * a, y1 + boilRand(seed + 4) * a);
  c.quadraticCurveTo(mx, my, x2 + boilRand(seed + 5) * a, y2 + boilRand(seed + 6) * a);
  c.stroke();
}

function roughRect(c, x, y, bw, bh, seed, amp) {
  roughLine(c, x, y, x + bw, y, seed + 1, amp);
  roughLine(c, x + bw, y, x + bw, y + bh, seed + 11, amp);
  roughLine(c, x + bw, y + bh, x, y + bh, seed + 21, amp);
  roughLine(c, x, y + bh, x, y, seed + 31, amp);
}

function roughCircle(c, cx, cy, r, seed, amp) {
  const a = amp || 1.9;
  const steps = 16;
  c.beginPath();
  for (let i = 0; i <= steps; i++) {
    const ang = (i / steps) * Math.PI * 2;
    const rr = r + boilRand(seed + i * 3.1) * a * 2;
    const px = cx + Math.cos(ang) * rr;
    const py = cy + Math.sin(ang) * rr;
    if (i === 0) c.moveTo(px, py); else c.lineTo(px, py);
  }
  c.closePath();
  c.stroke();
}

function hatchRect(c, x, y, bw, bh, gap, seed) {
  c.save();
  c.beginPath(); c.rect(x, y, bw, bh); c.clip();
  c.lineWidth = Math.max(1, c.lineWidth * 0.42);
  c.globalAlpha = 0.24;
  for (let d = -bh; d < bw + bh; d += gap) {
    roughLine(c, x + d, y + bh, x + d + bh * 0.72, y, seed + d * 0.1, 1.0);
  }
  c.restore();
}

function drawCloud(c, cx, cy, scale, color) {
  c.save();
  c.fillStyle = color || 'rgba(255,255,255,0.92)';
  c.beginPath();
  c.arc(cx, cy, 26 * scale, 0, Math.PI * 2);
  c.arc(cx + 26 * scale, cy - 10 * scale, 30 * scale, 0, Math.PI * 2);
  c.arc(cx + 56 * scale, cy, 24 * scale, 0, Math.PI * 2);
  c.fill();
  c.restore();
}

function drawPineTree(c, x, groundY, s, col) {
  c.save();
  c.fillStyle = '#78350F';
  c.fillRect(x - 7 * s, groundY - 38 * s, 14 * s, 40 * s);
  c.fillStyle = col || '#15803D';
  for (let k = 0; k < 3; k++) {
    const ty = groundY - (32 + k * 28) * s;
    const tw = (48 - k * 10) * s;
    c.beginPath();
    c.moveTo(x, ty - 48 * s);
    c.lineTo(x - tw, ty);
    c.lineTo(x + tw, ty);
    c.closePath();
    c.fill();
  }
  c.restore();
}

function normalizePlace(raw) {
  const p = (raw || 'farm_barn').toLowerCase();
  if (p.includes('bus') || p.includes('rain') || p.includes('stop') || p.includes('বৃষ্টি') || p.includes('বাস')) return 'bus_stop';
  if (p.includes('space') || p.includes('moon') || p.includes('star') || p.includes('planet') || p.includes('alien')) return 'space_night';
  if (p.includes('city') || p.includes('road') || p.includes('street') || p.includes('town') || p.includes('car')) return 'city_road';
  if (p.includes('desert') || p.includes('sand') || p.includes('dune') || p.includes('cactus')) return 'desert';
  if (p.includes('forest') || p.includes('jungle') || p.includes('wood') || p.includes('park')) return 'forest';
  if (p.includes('office') || p.includes('work') || p.includes('studio') || p.includes('home') || p.includes('room')) return 'office';
  if (p.includes('class') || p.includes('school') || p.includes('college') || p.includes('study')) return 'classroom';
  if (p.includes('ocean') || p.includes('sea') || p.includes('beach') || p.includes('water') || p.includes('boat')) return 'ocean';
  return 'farm_barn';
}

// --- ALL 8 LAYERED PARALLAX 2D CARTOON BACKGROUNDS ---
function drawPlace(c, w, h, rawPlace, t, camShift) {
  const place = normalizePlace(rawPlace);
  const pxSlow = (camShift || 0) * 0.25;
  const pxMid = (camShift || 0) * 0.55;

  if (place === 'bus_stop') {
    const g = c.createLinearGradient(0, 0, 0, h * 0.72);
    g.addColorStop(0, '#0B1224'); g.addColorStop(0.65, '#1E293B'); g.addColorStop(1, '#334155');
    c.fillStyle = g; c.fillRect(0, 0, w, h);
    // Soft moon halo
    c.fillStyle = 'rgba(254,240,138,0.16)';
    c.beginPath(); c.arc(w * 0.8 + pxSlow, h * 0.16, 62, 0, Math.PI * 2); c.fill();
    c.fillStyle = '#FEF9C3';
    c.beginPath(); c.arc(w * 0.8 + pxSlow, h * 0.16, 26, 0, Math.PI * 2); c.fill();
    // Street lamp + warm light cone
    const lx = w * 0.18 + pxMid, ly = h * 0.34;
    c.fillStyle = '#475569'; c.fillRect(lx - 5, ly, 10, h * 0.4);
    c.fillStyle = '#64748B'; c.fillRect(lx - 4, ly, 58, 9);
    const lg = c.createRadialGradient(lx + 46, ly + 10, 6, lx + 46, ly + 110, 200);
    lg.addColorStop(0, 'rgba(254,240,138,0.45)'); lg.addColorStop(1, 'rgba(254,240,138,0)');
    c.fillStyle = lg; c.fillRect(0, 0, w, h);
    c.fillStyle = '#FEF08A'; c.beginPath(); c.arc(lx + 46, ly + 12, 12, 0, Math.PI * 2); c.fill();
    // Bus shelter back glass, roof, sign & bench
    const sx = w * 0.24, sy = h * 0.42, sw = w * 0.56, sh = h * 0.31;
    c.fillStyle = 'rgba(56,189,248,0.14)'; rrPath(c, sx, sy, sw, sh, 8); c.fill();
    c.strokeStyle = '#64748B'; c.lineWidth = 4; rrPath(c, sx, sy, sw, sh, 8); c.stroke();
    c.fillStyle = '#0F172A'; rrPath(c, sx - 16, sy - 22, sw + 32, 26, 8); c.fill();
    c.fillStyle = '#0EA5E9'; rrPath(c, sx + sw * 0.2, sy - 50, sw * 0.6, 28, 6); c.fill();
    c.fillStyle = '#FFFFFF'; c.font = '800 ' + Math.max(14, Math.round(sw * 0.06)) + 'px sans-serif';
    c.textAlign = 'center'; c.fillText('BUS STOP · 42', sx + sw * 0.5, sy - 30);
    // Wooden bench
    c.fillStyle = '#92400E'; rrPath(c, sx + 28, sy + sh - 44, sw - 56, 16, 4); c.fill();
    c.fillStyle = '#334155'; c.fillRect(sx + 48, sy + sh - 28, 10, 28); c.fillRect(sx + sw - 58, sy + sh - 28, 10, 28);
    // Sidewalk + wet asphalt + puddles
    c.fillStyle = '#475569'; c.fillRect(0, h * 0.72, w, h * 0.05);
    c.fillStyle = '#0F172A'; c.fillRect(0, h * 0.77, w, h * 0.23);
    c.fillStyle = 'rgba(250,204,21,0.18)';
    c.beginPath(); c.ellipse(lx + 46, h * 0.86, 68, 14, 0, 0, Math.PI * 2); c.fill();
    // Rain streaks
    c.strokeStyle = 'rgba(186,230,253,0.45)'; c.lineWidth = 2;
    for (let i = 0; i < 42; i++) {
      const rx = ((i * 73 + t * 180) % (w + 60)) - 30;
      const ry = ((i * 119 + t * 620) % (h + 60)) - 30;
      c.beginPath(); c.moveTo(rx, ry); c.lineTo(rx - 8, ry + 24); c.stroke();
    }
    return;
  }

  if (place === 'space_night') {
    const g = c.createLinearGradient(0, 0, 0, h);
    g.addColorStop(0, '#0F172A'); g.addColorStop(0.6, '#1E1B4B'); g.addColorStop(1, '#312E81');
    c.fillStyle = g; c.fillRect(0, 0, w, h);
    // Soft nebula glow
    const ng = c.createRadialGradient(w * 0.72 + pxSlow, h * 0.24, 10, w * 0.72 + pxSlow, h * 0.24, Math.min(w, h) * 0.45);
    ng.addColorStop(0, 'rgba(139, 92, 246, 0.28)'); ng.addColorStop(1, 'rgba(139, 92, 246, 0)');
    c.fillStyle = ng; c.fillRect(0, 0, w, h);
    // Twinkling stars
    for (let i = 0; i < 42; i++) {
      const sx = ((i * 97 + pxSlow * 0.6) % (w + 40) + w + 40) % (w + 40) - 20;
      const sy = (i * 59) % Math.floor(h * 0.68);
      const r = 1.4 + Math.abs(Math.sin(t * 2.4 + i * 1.3)) * 2.3;
      c.fillStyle = i % 5 === 0 ? '#FDE047' : '#FFFFFF';
      c.beginPath(); c.arc(sx, sy, r, 0, Math.PI * 2); c.fill();
    }
    // Ringed planet
    c.save(); c.translate(w * 0.78 + pxSlow, h * 0.2);
    c.strokeStyle = '#FDBA74'; c.lineWidth = 6;
    c.beginPath(); c.ellipse(0, 0, 74, 18, -0.25, 0, Math.PI * 2); c.stroke();
    c.fillStyle = '#FB923C'; c.beginPath(); c.arc(0, 0, 38, 0, Math.PI * 2); c.fill();
    c.fillStyle = 'rgba(255,255,255,0.22)'; c.beginPath(); c.arc(-10, -10, 12, 0, Math.PI * 2); c.fill();
    c.restore();
    // Rocky alien moon floor
    c.fillStyle = '#334155'; c.fillRect(0, h * 0.72, w, h * 0.28);
    c.fillStyle = '#475569';
    for (let k = 0; k < 5; k++) {
      c.beginPath(); c.ellipse(w * (0.14 + k * 0.2) + pxMid, h * 0.8 + (k % 2) * 26, 48, 13, 0, 0, Math.PI * 2); c.fill();
    }
    return;
  }

  if (place === 'city_road') {
    const g = c.createLinearGradient(0, 0, 0, h * 0.68);
    g.addColorStop(0, '#60A5FA'); g.addColorStop(1, '#DBEAFE');
    c.fillStyle = g; c.fillRect(0, 0, w, h);
    drawCloud(c, ((w * 0.2 + t * 14 + pxSlow) % (w + 180)) - 90, h * 0.14, 1.0);
    drawCloud(c, ((w * 0.72 + t * 9 + pxSlow) % (w + 180)) - 90, h * 0.22, 0.8);
    // Far skyline
    c.fillStyle = '#93C5FD';
    for (let i = 0; i < 8; i++) {
      const bx = i * (w / 7) - 10 + pxSlow;
      const bh = h * (0.18 + (i % 3) * 0.08);
      c.fillRect(bx, h * 0.66 - bh, w / 8 + 12, bh);
    }
    // Near buildings with windows
    for (let i = 0; i < 6; i++) {
      const bx = i * (w / 5.4) + pxMid;
      const bw = w / 6.2;
      const bh = h * (0.24 + ((i + 1) % 3) * 0.09);
      c.fillStyle = i % 2 === 0 ? '#64748B' : '#475569';
      c.fillRect(bx, h * 0.68 - bh, bw, bh);
      c.fillStyle = '#FEF08A';
      for (let r = 0; r < 4; r++) {
        for (let col = 0; col < 3; col++) {
          if ((i + r + col) % 3 !== 0) {
            c.fillRect(bx + 10 + col * (bw / 3.4), h * 0.68 - bh + 18 + r * 28, bw / 5.8, 14);
          }
        }
      }
    }
    // Sidewalk + asphalt road
    c.fillStyle = '#CBD5E1'; c.fillRect(0, h * 0.67, w, h * 0.06);
    c.fillStyle = '#334155'; c.fillRect(0, h * 0.73, w, h * 0.27);
    c.fillStyle = '#FACC15';
    const dashW = w * 0.1;
    for (let x = -dashW; x < w + dashW; x += dashW * 1.8) {
      c.fillRect(x + ((t * 40) % (dashW * 1.8)), h * 0.85, dashW, 8);
    }
    return;
  }

  if (place === 'desert') {
    const g = c.createLinearGradient(0, 0, 0, h * 0.72);
    g.addColorStop(0, '#F59E0B'); g.addColorStop(0.55, '#FCD34D'); g.addColorStop(1, '#FEF3C7');
    c.fillStyle = g; c.fillRect(0, 0, w, h);
    c.fillStyle = '#FFFBEB'; c.beginPath(); c.arc(w * 0.5 + pxSlow, h * 0.26, Math.min(w, h) * 0.11, 0, Math.PI * 2); c.fill();
    // Distant dunes
    c.fillStyle = '#FBBF24';
    c.beginPath(); c.moveTo(0, h); c.quadraticCurveTo(w * 0.25 + pxSlow, h * 0.5, w * 0.6 + pxSlow, h * 0.64);
    c.quadraticCurveTo(w * 0.85 + pxSlow, h * 0.55, w, h * 0.66); c.lineTo(w, h); c.closePath(); c.fill();
    // Foreground sand
    c.fillStyle = '#D97706';
    c.beginPath(); c.moveTo(0, h * 0.7); c.quadraticCurveTo(w * 0.5 + pxMid, h * 0.63, w, h * 0.72); c.lineTo(w, h); c.lineTo(0, h); c.closePath(); c.fill();
    // Cartoon cactus
    const cx = w * 0.16 + pxMid, cy = h * 0.72;
    c.fillStyle = '#15803D';
    rrPath(c, cx - 10, cy - 95, 20, 96, 10); c.fill();
    rrPath(c, cx - 34, cy - 68, 28, 14, 7); c.fill();
    rrPath(c, cx - 34, cy - 86, 14, 30, 7); c.fill();
    rrPath(c, cx + 6, cy - 52, 28, 14, 7); c.fill();
    rrPath(c, cx + 20, cy - 72, 14, 32, 7); c.fill();
    return;
  }

  if (place === 'forest') {
    const g = c.createLinearGradient(0, 0, 0, h * 0.7);
    g.addColorStop(0, '#38BDF8'); g.addColorStop(1, '#DCFCE7');
    c.fillStyle = g; c.fillRect(0, 0, w, h);
    // Soft sunbeams
    c.save(); c.fillStyle = 'rgba(255,251,235,0.22)';
    for (let i = 0; i < 3; i++) {
      c.beginPath(); c.moveTo(w * (0.1 + i * 0.3), 0); c.lineTo(w * (0.2 + i * 0.3), 0);
      c.lineTo(w * (0.35 + i * 0.3), h); c.lineTo(w * (0.16 + i * 0.3), h); c.closePath(); c.fill();
    }
    c.restore();
    // Far pine silhouettes
    for (let i = 0; i < 9; i++) drawPineTree(c, i * (w / 7.5) + pxSlow, h * 0.7, 0.85, '#16A34A');
    // Ground
    c.fillStyle = '#4ADE80'; c.fillRect(0, h * 0.68, w, h * 0.32);
    c.fillStyle = '#22C55E'; c.fillRect(0, h * 0.76, w, h * 0.24);
    // Foreground edge pines
    drawPineTree(c, w * 0.08 + pxMid, h * 0.74, 1.35, '#14532D');
    drawPineTree(c, w * 0.92 + pxMid, h * 0.75, 1.25, '#166534');
    // Floating pollen sparkles
    for (let i = 0; i < 14; i++) {
      const fx = (i * 73 + Math.sin(t * 1.4 + i) * 28) % w;
      const fy = h * 0.25 + ((i * 53 + t * 18) % (h * 0.55));
      c.fillStyle = 'rgba(254, 240, 138, 0.78)';
      c.beginPath(); c.arc(fx, fy, 3.2, 0, Math.PI * 2); c.fill();
    }
    return;
  }

  if (place === 'office') {
    c.fillStyle = '#EEF2FF'; c.fillRect(0, 0, w, h);
    // Wall baseboard + wood floor
    c.fillStyle = '#E2E8F0'; c.fillRect(0, h * 0.66, w, h * 0.03);
    c.fillStyle = '#F5DEB3'; c.fillRect(0, h * 0.69, w, h * 0.31);
    // Large sunny window
    c.fillStyle = '#BAE6FD'; rrPath(c, w * 0.1 + pxSlow, h * 0.14, w * 0.36, h * 0.34, 16); c.fill();
    c.strokeStyle = '#FFFFFF'; c.lineWidth = 8; rrPath(c, w * 0.1 + pxSlow, h * 0.14, w * 0.36, h * 0.34, 16); c.stroke();
    drawCloud(c, w * 0.24 + pxSlow, h * 0.28, 0.65);
    // Framed chart art
    c.fillStyle = '#FFFFFF'; rrPath(c, w * 0.62 + pxSlow, h * 0.16, w * 0.26, h * 0.2, 12); c.fill();
    c.strokeStyle = '#CBD5E1'; c.lineWidth = 4; rrPath(c, w * 0.62 + pxSlow, h * 0.16, w * 0.26, h * 0.2, 12); c.stroke();
    c.fillStyle = '#6366F1'; c.fillRect(w * 0.66 + pxSlow, h * 0.28, 18, 28);
    c.fillStyle = '#F43F5E'; c.fillRect(w * 0.72 + pxSlow, h * 0.24, 18, 42);
    c.fillStyle = '#10B981'; c.fillRect(w * 0.78 + pxSlow, h * 0.2, 18, 56);
    // Potted plant
    c.fillStyle = '#D97706'; rrPath(c, w * 0.84 + pxMid, h * 0.6, 44, 52, 8); c.fill();
    c.fillStyle = '#16A34A'; c.beginPath(); c.arc(w * 0.87 + pxMid, h * 0.56, 26, 0, Math.PI * 2); c.fill();
    return;
  }

  if (place === 'classroom') {
    c.fillStyle = '#FFFBEB'; c.fillRect(0, 0, w, h);
    // Green chalkboard
    const bx = w * 0.12 + pxSlow, by = h * 0.14, bw = w * 0.76, bh = h * 0.34;
    c.fillStyle = '#14532D'; rrPath(c, bx, by, bw, bh, 12); c.fill();
    c.strokeStyle = '#92400E'; c.lineWidth = 10; rrPath(c, bx, by, bw, bh, 12); c.stroke();
    c.fillStyle = 'rgba(255,255,255,0.75)';
    c.font = '700 ' + Math.round(Math.min(w, h) * 0.042) + 'px sans-serif';
    c.fillText('A + B = C', bx + 28, by + bh * 0.42);
    c.fillText('1 + 1 = 2', bx + 28, by + bh * 0.72);
    // Floor
    c.fillStyle = '#D97706'; c.fillRect(0, h * 0.7, w, h * 0.3);
    c.fillStyle = '#B45309'; c.fillRect(0, h * 0.69, w, 8);
    // Wall clock
    c.fillStyle = '#FFFFFF'; c.beginPath(); c.arc(w * 0.84, h * 0.09, 26, 0, Math.PI * 2); c.fill();
    c.strokeStyle = '#334155'; c.lineWidth = 4; c.stroke();
    c.beginPath(); c.moveTo(w * 0.84, h * 0.09); c.lineTo(w * 0.84, h * 0.09 - 14); c.moveTo(w * 0.84, h * 0.09); c.lineTo(w * 0.84 + 10, h * 0.09 + 4); c.stroke();
    return;
  }

  if (place === 'ocean') {
    const g = c.createLinearGradient(0, 0, 0, h * 0.56);
    g.addColorStop(0, '#0EA5E9'); g.addColorStop(1, '#BAE6FD');
    c.fillStyle = g; c.fillRect(0, 0, w, h);
    c.fillStyle = '#FDE047'; c.beginPath(); c.arc(w * 0.82 + pxSlow, h * 0.16, 42, 0, Math.PI * 2); c.fill();
    drawCloud(c, ((w * 0.25 + t * 12) % (w + 180)) - 90, h * 0.18, 0.95);
    // Layered rolling ocean waves
    const waveCols = ['#0284C7', '#0369A1', '#0EA5E9'];
    for (let layer = 0; layer < 3; layer++) {
      c.fillStyle = waveCols[layer];
      const baseY = h * (0.52 + layer * 0.065);
      c.beginPath(); c.moveTo(0, h);
      for (let x = 0; x <= w; x += 24) {
        const y = baseY + Math.sin(x * 0.02 + t * (2.0 + layer * 0.5) + layer) * (10 + layer * 3);
        c.lineTo(x, y);
      }
      c.lineTo(w, h); c.closePath(); c.fill();
    }
    // Sailboat bobbing gently
    const bx = w * 0.28 + Math.sin(t * 0.7) * 20, by = h * 0.5 + Math.sin(t * 2.2) * 5;
    c.fillStyle = '#B91C1C'; c.beginPath(); c.moveTo(bx - 42, by); c.lineTo(bx + 42, by); c.lineTo(bx + 28, by + 18); c.lineTo(bx - 28, by + 18); c.closePath(); c.fill();
    c.fillStyle = '#FFFFFF'; c.beginPath(); c.moveTo(bx, by - 56); c.lineTo(bx + 36, by - 2); c.lineTo(bx, by - 2); c.closePath(); c.fill();
    // Sandy foreground shore
    c.fillStyle = '#FDE68A';
    c.beginPath(); c.moveTo(0, h * 0.76); c.quadraticCurveTo(w * 0.5, h * 0.71, w, h * 0.78); c.lineTo(w, h); c.lineTo(0, h); c.closePath(); c.fill();
    return;
  }

  // Default: farm_barn (sunny hills, red barn, silo, white fence, drifting clouds!)
  const g = c.createLinearGradient(0, 0, 0, h * 0.65);
  g.addColorStop(0, '#60A5FA'); g.addColorStop(1, '#DBEAFE');
  c.fillStyle = g; c.fillRect(0, 0, w, h);
  c.fillStyle = '#FDE047'; c.beginPath(); c.arc(w * 0.84 + pxSlow, h * 0.14, 40, 0, Math.PI * 2); c.fill();
  drawCloud(c, ((w * 0.22 + t * 12 + pxSlow) % (w + 180)) - 90, h * 0.15, 0.95);
  drawCloud(c, ((w * 0.68 + t * 8 + pxSlow) % (w + 180)) - 90, h * 0.23, 0.75);
  // Rolling hills
  c.fillStyle = '#4ADE80';
  c.beginPath(); c.moveTo(0, h); c.quadraticCurveTo(w * 0.25 + pxSlow, h * 0.5, w * 0.58 + pxSlow, h * 0.64);
  c.quadraticCurveTo(w * 0.85 + pxSlow, h * 0.52, w, h * 0.62); c.lineTo(w, h); c.closePath(); c.fill();
  c.fillStyle = '#22C55E'; c.fillRect(0, h * 0.67, w, h * 0.33);
  // Red barn + white roof trim
  const bx = w * 0.58 + pxMid, by = h * 0.44, bw = Math.min(w * 0.28, 220), bh = h * 0.24;
  c.fillStyle = '#DC2626'; c.fillRect(bx, by, bw, bh);
  c.fillStyle = '#7F1D1D'; c.beginPath(); c.moveTo(bx - 16, by + 4); c.lineTo(bx + bw / 2, by - bh * 0.48); c.lineTo(bx + bw + 16, by + 4); c.closePath(); c.fill();
  c.strokeStyle = '#FFFFFF'; c.lineWidth = 6; c.strokeRect(bx + bw * 0.28, by + bh * 0.36, bw * 0.44, bh * 0.64);
  // Wooden white fence
  c.fillStyle = '#FEF3C7';
  const fy = h * 0.65;
  c.fillRect(0, fy, w, 10); c.fillRect(0, fy + 22, w, 10);
  for (let fx = 16; fx < w; fx += 56) c.fillRect(fx + pxMid * 0.5, fy - 12, 12, 54);
}

// --- ALL 12 MODULAR CARTOON PROPS ---
function drawProps(c, w, h, props, t) {
  if (!Array.isArray(props)) return;
  const cy = h * 0.72;
  props.forEach((raw, idx) => {
    const p = (raw || '').toLowerCase();
    const px = w * (0.2 + ((idx * 0.31) % 0.62));

    if (p.includes('cow')) {
      c.save(); c.translate(px, cy - 12);
      c.fillStyle = '#FFFFFF'; c.strokeStyle = '#1E293B'; c.lineWidth = 3.5;
      rrPath(c, -54, -36, 108, 56, 20); c.fill(); c.stroke();
      c.fillStyle = '#1E293B';
      c.beginPath(); c.arc(-18, -14, 14, 0, Math.PI * 2); c.arc(20, -2, 11, 0, Math.PI * 2); c.fill();
      c.fillStyle = '#FFFFFF'; rrPath(c, -82, -52, 44, 40, 12); c.fill(); c.stroke();
      c.fillStyle = '#FDA4AF'; rrPath(c, -82, -30, 44, 18, 9); c.fill(); c.stroke();
      c.fillStyle = '#1E293B'; c.fillRect(-40, 18, 12, 34); c.fillRect(26, 18, 12, 34);
      c.restore();
    } else if (p.includes('car')) {
      c.save(); const move = Math.sin(t * 2.2) * 18; c.translate(px + move, cy + 4);
      c.fillStyle = '#EF4444'; rrPath(c, -64, -32, 128, 40, 14); c.fill();
      rrPath(c, -42, -62, 80, 34, 12); c.fill();
      c.fillStyle = '#BAE6FD'; rrPath(c, -30, -54, 56, 22, 8); c.fill();
      c.fillStyle = '#0F172A'; c.beginPath(); c.arc(-36, 10, 18, 0, Math.PI * 2); c.arc(36, 10, 18, 0, Math.PI * 2); c.fill();
      c.fillStyle = '#CBD5E1'; c.beginPath(); c.arc(-36, 10, 7, 0, Math.PI * 2); c.arc(36, 10, 7, 0, Math.PI * 2); c.fill();
      c.restore();
    } else if (p.includes('rocket') || p.includes('jet')) {
      c.save(); const ry = h * 0.28 + Math.sin(t * 4 + idx) * 18; c.translate(px, ry);
      c.fillStyle = '#F97316'; c.beginPath(); c.moveTo(-10, 40); c.lineTo(10, 40); c.lineTo(0, 68 + Math.sin(t * 24) * 10); c.closePath(); c.fill();
      c.fillStyle = '#F8FAFC'; rrPath(c, -18, -32, 36, 74, 18); c.fill();
      c.fillStyle = '#EF4444'; c.beginPath(); c.moveTo(-18, -18); c.lineTo(18, -18); c.lineTo(0, -58); c.closePath(); c.fill();
      c.fillStyle = '#38BDF8'; c.beginPath(); c.arc(0, -4, 10, 0, Math.PI * 2); c.fill();
      c.restore();
    } else if (p.includes('ufo')) {
      c.save(); const uy = h * 0.26 + Math.sin(t * 3) * 16; c.translate(px, uy);
      c.fillStyle = 'rgba(250, 204, 21, 0.22)'; c.beginPath(); c.moveTo(-24, 12); c.lineTo(24, 12); c.lineTo(64, 150); c.lineTo(-64, 150); c.closePath(); c.fill();
      c.fillStyle = '#94A3B8'; c.beginPath(); c.ellipse(0, 0, 56, 18, 0, 0, Math.PI * 2); c.fill();
      c.fillStyle = '#38BDF8'; c.beginPath(); c.arc(0, -8, 26, Math.PI, 0); c.fill();
      c.restore();
    } else if (p.includes('phone')) {
      // Skipped floating phone (handheld props now attach to character hand socket!)
    } else if (p.includes('tree')) {
      drawPineTree(c, px, h * 0.72, 1.15, '#15803D');
    } else if (p.includes('exclamation') || p.includes('!')) {
      c.save(); const sc = 1 + Math.sin(t * 10) * 0.14; c.translate(px, h * 0.22); c.scale(sc, sc);
      c.fillStyle = '#FACC15'; c.strokeStyle = '#0F172A'; c.lineWidth = 4;
      c.beginPath(); c.arc(0, 0, 28, 0, Math.PI * 2); c.fill(); c.stroke();
      c.fillStyle = '#0F172A'; c.font = '900 34px sans-serif'; c.textAlign = 'center'; c.fillText('!', 0, 12);
      c.restore();
    }
  });
}

// --- PRO 2D CARTOON CHARACTER (Squash & Stretch + Blink + Lip-Sync + Emotion FX) ---
function drawFlatCharacter(c, cx, groundY, sc, ch, isSpeaking, mouth, emotion, t) {
  const breathe = Math.sin(t * 3.2 + cx * 0.01) * 0.02;
  const speakBounce = isSpeaking ? Math.abs(Math.sin(t * 12)) * 10 * sc : 0;
  const squashY = 1 + breathe + (isSpeaking ? mouth * 0.06 : 0);
  const stretchX = 1 / Math.sqrt(squashY);

  c.save();
  // Ground contact shadow
  c.fillStyle = 'rgba(15, 23, 42, 0.22)';
  c.beginPath(); c.ellipse(cx, groundY + 6 * sc, 52 * sc * stretchX, 12 * sc, 0, 0, Math.PI * 2); c.fill();

  // Active speaker soft glow ring
  if (isSpeaking) {
    c.strokeStyle = 'rgba(250, 204, 21, 0.65)';
    c.lineWidth = 5 * sc;
    c.beginPath(); c.ellipse(cx, groundY + 6 * sc, 60 * sc, 15 * sc, 0, 0, Math.PI * 2); c.stroke();
  }

  c.translate(cx, groundY - speakBounce);
  c.scale(stretchX, squashY);

  // Legs + shoes
  c.fillStyle = ch.pantsHex || '#1E293B';
  rrPath(c, -26 * sc, -78 * sc, 20 * sc, 78 * sc, 8 * sc); c.fill();
  rrPath(c, 6 * sc, -78 * sc, 20 * sc, 78 * sc, 8 * sc); c.fill();
  c.fillStyle = '#0F172A';
  rrPath(c, -32 * sc, -12 * sc, 28 * sc, 13 * sc, 6 * sc); c.fill();
  rrPath(c, 4 * sc, -12 * sc, 28 * sc, 13 * sc, 6 * sc); c.fill();

  // Torso + outline
  const bodyTop = -176 * sc;
  c.fillStyle = ch.shirtHex || '#3B82F6';
  c.strokeStyle = '#0F172A'; c.lineWidth = 3 * sc;
  rrPath(c, -42 * sc, bodyTop, 84 * sc, 108 * sc, 24 * sc); c.fill(); c.stroke();

  // Accessory
  if (ch.accessory === 'tie') {
    c.fillStyle = '#EF4444';
    c.beginPath(); c.moveTo(-6 * sc, bodyTop + 12 * sc); c.lineTo(6 * sc, bodyTop + 12 * sc);
    c.lineTo(9 * sc, bodyTop + 72 * sc); c.lineTo(0, bodyTop + 86 * sc); c.lineTo(-9 * sc, bodyTop + 72 * sc); c.closePath(); c.fill();
  } else if (ch.accessory === 'vest') {
    c.fillStyle = '#1E293B';
    c.fillRect(-38 * sc, bodyTop + 8 * sc, 22 * sc, 94 * sc);
    c.fillRect(16 * sc, bodyTop + 8 * sc, 22 * sc, 94 * sc);
  } else if (ch.accessory === 'bag') {
    c.fillStyle = '#D97706';
    rrPath(c, 22 * sc, bodyTop + 68 * sc, 34 * sc, 30 * sc, 6 * sc); c.fill();
  } else if (ch.accessory === 'cape') {
    c.fillStyle = '#DC2626';
    c.beginPath(); c.moveTo(-40 * sc, bodyTop + 10 * sc); c.lineTo(-68 * sc, bodyTop + 115 * sc); c.lineTo(68 * sc, bodyTop + 115 * sc); c.lineTo(40 * sc, bodyTop + 10 * sc); c.closePath(); c.fill();
  }

  // Animated expressive arms
  const armWave = isSpeaking ? Math.sin(t * 10) * 24 * sc : Math.sin(t * 2.5) * 6 * sc;
  c.strokeStyle = ch.shirtHex || '#3B82F6'; c.lineWidth = 18 * sc; c.lineCap = 'round';
  c.beginPath(); c.moveTo(-36 * sc, bodyTop + 26 * sc); c.lineTo(-76 * sc, bodyTop + 70 * sc - armWave); c.stroke();
  c.beginPath(); c.moveTo(36 * sc, bodyTop + 26 * sc); c.lineTo(76 * sc, bodyTop + 70 * sc + armWave); c.stroke();
  c.fillStyle = ch.skinHex || '#F6C7A3';
  c.beginPath(); c.arc(-76 * sc, bodyTop + 70 * sc - armWave, 10 * sc, 0, Math.PI * 2); c.arc(76 * sc, bodyTop + 70 * sc + armWave, 10 * sc, 0, Math.PI * 2); c.fill();

  // Head
  const hy = -236 * sc;
  c.fillStyle = ch.skinHex || '#F6C7A3'; c.strokeStyle = '#0F172A'; c.lineWidth = 3 * sc;
  c.beginPath(); c.arc(0, hy, 56 * sc, 0, Math.PI * 2); c.fill(); c.stroke();

  // Rosy cheeks
  c.fillStyle = 'rgba(244, 63, 94, 0.25)';
  c.beginPath(); c.ellipse(-28 * sc, hy + 10 * sc, 9 * sc, 5 * sc, 0, 0, Math.PI * 2);
  c.ellipse(28 * sc, hy + 10 * sc, 9 * sc, 5 * sc, 0, 0, Math.PI * 2); c.fill();

  // Auto-detect species from explicit field or Bengali/Hindi/English name/role
  function detectSpecies(charObj) {
    const sp = (charObj.species || '').toLowerCase().trim();
    if (sp && sp !== 'human') return sp;
    const hint = ((charObj.name || '') + ' ' + (charObj.role || '')).toLowerCase();
    if (hint.includes('cat') || hint.includes('billi') || hint.includes('বিড়াল') || hint.includes('বিড়াল') || hint.includes('বilli') || hint.includes('बिल्ली')) return 'cat';
    if (hint.includes('dog') || hint.includes('kutta') || hint.includes('tommy') || hint.includes('কুকুর') || hint.includes('টমি') || hint.includes('कुत्ता')) return 'dog';
    if (hint.includes('bird') || hint.includes('crow') || hint.includes('parrot') || hint.includes('পাখি') || hint.includes('কাক') || hint.includes('चिड़िया')) return 'bird';
    if (hint.includes('rabbit') || hint.includes('bunny') || hint.includes('খরগোশ') || hint.includes('खरगोश')) return 'rabbit';
    if (hint.includes('robot') || hint.includes('রোবট') || hint.includes('रोबोट')) return 'robot';
    return 'human';
  }
  const species = detectSpecies(ch);

  // Tail behind body for cat/dog
  if (species === 'cat' || species === 'dog') {
    const wag = Math.sin(t * (isSpeaking ? 9 : 4)) * 18 * sc;
    c.save();
    c.strokeStyle = ch.hairHex || ch.shirtHex || '#64748B';
    c.lineWidth = (species === 'cat' ? 11 : 13) * sc;
    c.lineCap = 'round';
    c.beginPath();
    c.moveTo(32 * sc, -92 * sc);
    c.quadraticCurveTo(72 * sc, -110 * sc + wag * 0.4, (species === 'cat' ? 84 : 68) * sc, (species === 'cat' ? -168 : -138) * sc + wag);
    c.stroke();
    c.restore();
  }

  // Species-specific ears / hair / hats
  if (species === 'cat') {
    const earFill = ch.skinHex || '#94A3B8';
    c.fillStyle = earFill; c.strokeStyle = '#0F172A'; c.lineWidth = 3 * sc;
    // Left pointy cat ear
    c.beginPath(); c.moveTo(-48 * sc, hy - 22 * sc); c.lineTo(-56 * sc, hy - 78 * sc); c.lineTo(-14 * sc, hy - 46 * sc); c.closePath(); c.fill(); c.stroke();
    // Right pointy cat ear
    c.beginPath(); c.moveTo(48 * sc, hy - 22 * sc); c.lineTo(56 * sc, hy - 78 * sc); c.lineTo(14 * sc, hy - 46 * sc); c.closePath(); c.fill(); c.stroke();
    // Pink inner ears
    c.fillStyle = '#FDA4AF';
    c.beginPath(); c.moveTo(-42 * sc, hy - 30 * sc); c.lineTo(-47 * sc, hy - 63 * sc); c.lineTo(-22 * sc, hy - 44 * sc); c.closePath(); c.fill();
    c.beginPath(); c.moveTo(42 * sc, hy - 30 * sc); c.lineTo(47 * sc, hy - 63 * sc); c.lineTo(22 * sc, hy - 44 * sc); c.closePath(); c.fill();
    // Whiskers
    c.strokeStyle = '#0F172A'; c.lineWidth = 2.4 * sc;
    c.beginPath();
    c.moveTo(-26 * sc, hy + 10 * sc); c.lineTo(-68 * sc, hy + 4 * sc);
    c.moveTo(-26 * sc, hy + 16 * sc); c.lineTo(-68 * sc, hy + 18 * sc);
    c.moveTo(26 * sc, hy + 10 * sc); c.lineTo(68 * sc, hy + 4 * sc);
    c.moveTo(26 * sc, hy + 16 * sc); c.lineTo(68 * sc, hy + 18 * sc);
    c.stroke();
    // Cute triangular nose
    c.fillStyle = '#FB7185';
    c.beginPath(); c.moveTo(-7 * sc, hy + 8 * sc); c.lineTo(7 * sc, hy + 8 * sc); c.lineTo(0, hy + 15 * sc); c.closePath(); c.fill();
  } else if (species === 'dog') {
    c.fillStyle = ch.hairHex || '#78350F'; c.strokeStyle = '#0F172A'; c.lineWidth = 3 * sc;
    c.beginPath(); c.ellipse(-54 * sc, hy - 8 * sc, 16 * sc, 36 * sc, 0.25, 0, Math.PI * 2); c.fill(); c.stroke();
    c.beginPath(); c.ellipse(54 * sc, hy - 8 * sc, 16 * sc, 36 * sc, -0.25, 0, Math.PI * 2); c.fill(); c.stroke();
    // Snout + nose
    c.fillStyle = '#FEF3C7';
    c.beginPath(); c.ellipse(0, hy + 14 * sc, 22 * sc, 14 * sc, 0, 0, Math.PI * 2); c.fill();
    c.fillStyle = '#0F172A';
    c.beginPath(); c.ellipse(0, hy + 8 * sc, 9 * sc, 6 * sc, 0, 0, Math.PI * 2); c.fill();
  } else if (species === 'rabbit') {
    c.fillStyle = ch.skinHex || '#F1F5F9'; c.strokeStyle = '#0F172A'; c.lineWidth = 3 * sc;
    c.beginPath(); c.ellipse(-24 * sc, hy - 82 * sc, 14 * sc, 42 * sc, -0.15, 0, Math.PI * 2); c.fill(); c.stroke();
    c.beginPath(); c.ellipse(24 * sc, hy - 82 * sc, 14 * sc, 42 * sc, 0.15, 0, Math.PI * 2); c.fill(); c.stroke();
    c.fillStyle = '#FDA4AF';
    c.beginPath(); c.ellipse(-24 * sc, hy - 82 * sc, 6 * sc, 26 * sc, -0.15, 0, Math.PI * 2); c.fill();
    c.beginPath(); c.ellipse(24 * sc, hy - 82 * sc, 6 * sc, 26 * sc, 0.15, 0, Math.PI * 2); c.fill();
  } else if (species === 'bird') {
    // Feather crest + orange beak
    c.fillStyle = ch.hairHex || '#F59E0B';
    c.beginPath(); c.moveTo(-8 * sc, hy - 52 * sc); c.lineTo(0, hy - 78 * sc); c.lineTo(10 * sc, hy - 52 * sc); c.closePath(); c.fill();
    c.fillStyle = '#F97316'; c.strokeStyle = '#0F172A'; c.lineWidth = 2.5 * sc;
    c.beginPath(); c.moveTo(-12 * sc, hy + 4 * sc); c.lineTo(12 * sc, hy + 4 * sc); c.lineTo(0, hy + 20 * sc); c.closePath(); c.fill(); c.stroke();
  } else if (species === 'robot') {
    c.strokeStyle = '#0F172A'; c.lineWidth = 4 * sc;
    c.beginPath(); c.moveTo(0, hy - 54 * sc); c.lineTo(0, hy - 86 * sc); c.stroke();
    c.fillStyle = '#38BDF8';
    c.beginPath(); c.arc(0, hy - 90 * sc, 10 * sc, 0, Math.PI * 2); c.fill(); c.stroke();
  } else {
    // Human hair
    c.fillStyle = ch.hairHex || '#1E293B';
    c.beginPath(); c.arc(0, hy - 14 * sc, 56 * sc, Math.PI * 1.05, Math.PI * 1.95); c.fill();
  }
  if (ch.hatType === 'cap') {
    c.fillStyle = '#EF4444';
    c.beginPath(); c.arc(0, hy - 22 * sc, 56 * sc, Math.PI, 0); c.fill();
    c.fillRect(-10 * sc, hy - 26 * sc, 72 * sc, 12 * sc);
  } else if (ch.hatType === 'straw_hat') {
    c.fillStyle = '#FACC15';
    c.beginPath(); c.ellipse(0, hy - 34 * sc, 76 * sc, 14 * sc, 0, 0, Math.PI * 2); c.fill();
    rrPath(c, -36 * sc, hy - 68 * sc, 72 * sc, 36 * sc, 10 * sc); c.fill();
  } else if (ch.hatType === 'crown') {
    c.fillStyle = '#FACC15'; c.beginPath();
    c.moveTo(-36 * sc, hy - 42 * sc); c.lineTo(-26 * sc, hy - 78 * sc); c.lineTo(0, hy - 56 * sc);
    c.lineTo(26 * sc, hy - 78 * sc); c.lineTo(36 * sc, hy - 42 * sc); c.closePath(); c.fill();
  }

  // Blinking expressive eyes
  const blink = (t + cx * 0.01) % 3.8 > 3.65;
  c.fillStyle = '#0F172A'; c.strokeStyle = '#0F172A'; c.lineWidth = 4 * sc;
  if (blink) {
    c.beginPath(); c.moveTo(-26 * sc, hy - 4 * sc); c.lineTo(-10 * sc, hy - 4 * sc);
    c.moveTo(10 * sc, hy - 4 * sc); c.lineTo(26 * sc, hy - 4 * sc); c.stroke();
  } else {
    c.beginPath(); c.arc(-18 * sc, hy - 4 * sc, 7.5 * sc, 0, Math.PI * 2); c.arc(18 * sc, hy - 4 * sc, 7.5 * sc, 0, Math.PI * 2); c.fill();
    c.fillStyle = '#FFFFFF';
    c.beginPath(); c.arc(-16 * sc, hy - 7 * sc, 2.5 * sc, 0, Math.PI * 2); c.arc(20 * sc, hy - 7 * sc, 2.5 * sc, 0, Math.PI * 2); c.fill();
  }

  // Emotion eyebrows
  c.lineWidth = 4 * sc;
  const browTilt = emotion === 'angry' ? 8 * sc : (emotion === 'shocked' || emotion === 'excited' ? -8 * sc : 0);
  c.beginPath();
  c.moveTo(-30 * sc, hy - 22 * sc - browTilt * 0.4); c.lineTo(-8 * sc, hy - 22 * sc + browTilt * 0.5);
  c.moveTo(8 * sc, hy - 22 * sc + browTilt * 0.5); c.lineTo(30 * sc, hy - 22 * sc - browTilt * 0.4);
  c.stroke();

  if (ch.hatType === 'glasses') {
    c.strokeStyle = '#0F172A'; c.lineWidth = 3.5 * sc;
    c.strokeRect(-32 * sc, hy - 14 * sc, 24 * sc, 18 * sc);
    c.strokeRect(8 * sc, hy - 14 * sc, 24 * sc, 18 * sc);
  }

  // Lip-synced talking mouth
  const mOpen = (isSpeaking ? (5 + mouth * 20) : 3) * sc;
  c.fillStyle = '#7F1D1D';
  c.beginPath(); c.ellipse(0, hy + 24 * sc, 14 * sc, Math.max(2 * sc, mOpen * 0.58), 0, 0, Math.PI * 2); c.fill();
  if (isSpeaking && mouth > 0.35) {
    c.fillStyle = '#FB7185';
    c.beginPath(); c.ellipse(0, hy + 28 * sc, 8 * sc, 4 * sc, 0, 0, Math.PI * 2); c.fill();
  }

  // Comic emotion badge above speaking head
  if (isSpeaking && (emotion === 'shocked' || emotion === 'excited' || emotion === 'scared')) {
    const sym = emotion === 'scared' ? '!' : (emotion === 'shocked' ? '?!' : '★');
    c.fillStyle = '#FACC15'; c.strokeStyle = '#0F172A'; c.lineWidth = 3 * sc;
    c.beginPath(); c.arc(54 * sc, hy - 58 * sc, 20 * sc, 0, Math.PI * 2); c.fill(); c.stroke();
    c.fillStyle = '#0F172A'; c.font = '900 ' + Math.round(22 * sc) + 'px sans-serif';
    c.textAlign = 'center'; c.fillText(sym, 54 * sc, hy - 51 * sc);
  }

  c.restore();
}

// --- AUTHENTIC MONOCHROME GRAPHITE PENCIL SKETCH ENGINE (Line Boil + Cross-Hatch + Exact Background!) ---
function drawPencilSketchScene(c, w, h, sc, t, p, mouth, emotion, fn) {
  const boilSeed = Math.floor(t * 6); // 4-frame authentic hand-drawn line boil!

  // Only clear paper when no custom AI monochrome bgDrawJs ran beforehand
  if (!sc || !sc.bgDrawJs || !sc.bgDrawJs.trim()) {
    c.fillStyle = '#FFFFFF';
    c.fillRect(0, 0, w, h);
    c.strokeStyle = 'rgba(15, 23, 42, 0.06)';
    c.lineWidth = 1;
    for (let y = 44; y < h; y += 44) { c.beginPath(); c.moveTo(0, y); c.lineTo(w, y); c.stroke(); }
  }

  c.save();
  c.strokeStyle = '#0F172A';
  c.fillStyle = '#0F172A';
  c.lineCap = 'round';
  c.lineJoin = 'round';

  // Hand-drawn graphite scene title with double underline
  const sceneTitle = (sc && sc.title) ? sc.title : PROJECT_TITLE;
  if (sceneTitle) {
    c.font = '800 ' + Math.round(Math.min(w, h) * 0.048) + 'px sans-serif';
    c.textAlign = 'center';
    c.fillText(sceneTitle, w / 2, h * 0.105);
    const tw = Math.min(w * 0.72, c.measureText(sceneTitle).width + 26);
    c.lineWidth = 2.6;
    roughLine(c, w / 2 - tw / 2, h * 0.122, w / 2 + tw / 2, h * 0.120, boilSeed + 10, 1.8);
    roughLine(c, w / 2 - tw / 2 + 8, h * 0.130, w / 2 + tw / 2 - 8, h * 0.131, boilSeed + 20, 1.5);
  }

  // Exact matching monochrome sketch background for the scene!
  const place = normalizePlace(sc && sc.place);
  const gY = h * 0.72;
  c.lineWidth = 2.8;
  roughLine(c, 24, gY, w - 24, gY, boilSeed + 40, 2.2);

  if (place === 'space_night') {
    roughCircle(c, w * 0.78, h * 0.24, 34, boilSeed + 50, 1.8);
    roughLine(c, w * 0.68, h * 0.27, w * 0.88, h * 0.21, boilSeed + 55, 1.5);
    for (let i = 0; i < 8; i++) {
      const sx = w * (0.12 + (i * 0.11) % 0.8), sy = h * (0.2 + (i * 0.09) % 0.35);
      roughLine(c, sx - 8, sy, sx + 8, sy, boilSeed + i, 0.8);
      roughLine(c, sx, sy - 8, sx, sy + 8, boilSeed + i + 3, 0.8);
    }
  } else if (place === 'city_road') {
    roughRect(c, w * 0.08, h * 0.42, w * 0.16, gY - h * 0.42, boilSeed + 61, 1.8);
    hatchRect(c, w * 0.08, h * 0.42, w * 0.16, gY - h * 0.42, 18, boilSeed + 62);
    roughRect(c, w * 0.74, h * 0.34, w * 0.18, gY - h * 0.34, boilSeed + 65, 1.8);
    hatchRect(c, w * 0.74, h * 0.34, w * 0.18, gY - h * 0.34, 18, boilSeed + 66);
  } else if (place === 'farm_barn') {
    roughRect(c, w * 0.62, h * 0.46, w * 0.24, gY - h * 0.46, boilSeed + 71, 2.0);
    roughLine(c, w * 0.60, h * 0.46, w * 0.74, h * 0.35, boilSeed + 72, 2.0);
    roughLine(c, w * 0.74, h * 0.35, w * 0.88, h * 0.46, boilSeed + 73, 2.0);
    hatchRect(c, w * 0.62, h * 0.46, w * 0.24, gY - h * 0.46, 20, boilSeed + 74);
  } else if (place === 'classroom') {
    roughRect(c, w * 0.14, h * 0.19, w * 0.72, h * 0.24, boilSeed + 81, 1.8);
    hatchRect(c, w * 0.14, h * 0.19, w * 0.72, h * 0.24, 24, boilSeed + 82);
  } else if (place === 'ocean') {
    for (let k = 0; k < 2; k++) {
      roughLine(c, 30, gY - 24 - k * 24, w - 30, gY - 28 - k * 24, boilSeed + 90 + k * 7, 5.0);
    }
  } else if (place === 'forest') {
    roughLine(c, w * 0.14, gY, w * 0.14, h * 0.4, boilSeed + 95, 2.2);
    roughCircle(c, w * 0.14, h * 0.38, 42, boilSeed + 96, 2.8);
    roughLine(c, w * 0.86, gY, w * 0.86, h * 0.42, boilSeed + 97, 2.2);
    roughCircle(c, w * 0.86, h * 0.40, 38, boilSeed + 98, 2.8);
  }

  // Main hand-drawn graphite character with progressive draw-on + cross-hatch shirt shading!
  const reveal = Math.min(1, p * 1.55);
  const s = Math.min(w, h) * 0.00205;
  const cx = w * 0.5, cy = h * 0.5 + Math.sin(t * 4.5) * 5 * s;

  c.save();
  c.translate(cx, cy);
  c.lineWidth = Math.max(3, 4.6 * s);

  // Head
  roughCircle(c, 0, -86 * s, 56 * s, boilSeed + 101, 2.1);

  // Expressive eyes + lip-sync mouth
  if (reveal > 0.22) {
    const blink = (t % 3.6) > 3.45;
    if (blink) {
      roughLine(c, -24 * s, -94 * s, -10 * s, -94 * s, boilSeed + 105, 0.8);
      roughLine(c, 10 * s, -94 * s, 24 * s, -94 * s, boilSeed + 106, 0.8);
    } else {
      c.beginPath(); c.arc(-17 * s, -94 * s, 6.5 * s, 0, Math.PI * 2); c.arc(17 * s, -94 * s, 6.5 * s, 0, Math.PI * 2); c.fill();
    }
    const mo = (4 + mouth * 18) * s;
    c.beginPath(); c.ellipse(0, -60 * s, 14 * s, mo * 0.55, 0, 0, Math.PI * 2); c.stroke();
  }

  // Torso + authentic cross-hatch shading
  if (reveal > 0.35) {
    roughRect(c, -44 * s, -22 * s, 88 * s, 108 * s, boilSeed + 110, 2.2);
    hatchRect(c, -44 * s, -22 * s, 88 * s, 108 * s, 14 * s, boilSeed + 112);
  }
  // Waving arms + legs
  if (reveal > 0.52) {
    roughLine(c, -44 * s, 6 * s, -98 * s, 44 * s + Math.sin(t * 8) * 18 * s, boilSeed + 120, 2.0);
    roughLine(c, 44 * s, 6 * s, 98 * s, 44 * s - Math.sin(t * 8) * 18 * s, boilSeed + 122, 2.0);
    roughLine(c, -22 * s, 86 * s, -30 * s, 158 * s, boilSeed + 124, 2.0);
    roughLine(c, 22 * s, 86 * s, 30 * s, 158 * s, boilSeed + 126, 2.0);
  }
  c.restore();

  // Optional AI custom sketch stroke layer (still forced monochrome graphite!)
  if (fn) {
    try { c.save(); c.strokeStyle = '#0F172A'; c.fillStyle = '#0F172A'; fn(c, w, h, t, p, mouth, emotion); c.restore(); } catch (e) {}
  }
  c.restore();

  // Monochrome hand-drawn graphite pencil gliding while sketching
  if (p < 0.94) {
    const px = w * 0.5 + Math.cos(t * 7.2) * (w * 0.22) * (1 - p * 0.2);
    const py = h * 0.46 + Math.sin(t * 8.6) * (h * 0.14);
    c.save();
    c.translate(px, py);
    c.rotate(-0.68);
    c.fillStyle = '#FFFFFF'; c.strokeStyle = '#0F172A'; c.lineWidth = 3;
    c.fillRect(18, -10, 96, 20); c.strokeRect(18, -10, 96, 20);
    c.beginPath(); c.moveTo(18, -3); c.lineTo(114, -3); c.moveTo(18, 3); c.lineTo(114, 3); c.stroke();
    c.beginPath(); c.moveTo(0, 0); c.lineTo(18, -10); c.lineTo(18, 10); c.closePath(); c.fill(); c.stroke();
    c.fillStyle = '#0F172A';
    c.beginPath(); c.moveTo(0, 0); c.lineTo(7, -4); c.lineTo(7, 4); c.closePath(); c.fill();
    c.restore();
  }
}

// --- Karaoke Word-Highlighted Subtitles ---
function drawKaraokeSubtitles(c, w, h, subtitle, p, isLightPaper) {
  if (!subtitle || !subtitle.trim()) return;
  const clean = subtitle.replace(/<[^>]+>/g, '').trim();
  const words = clean.split(/\s+/);
  const activeIdx = Math.min(words.length - 1, Math.floor(p * words.length));

  const fontSize = Math.round((w > h ? h : w) * 0.052);
  c.font = '900 ' + fontSize + 'px sans-serif';
  c.textAlign = 'center';

  const start = Math.max(0, Math.floor(activeIdx / 4) * 4);
  const chunk = words.slice(start, start + 4);
  const y = h * 0.88;

  const fullText = chunk.join(' ');
  const totalW = c.measureText(fullText).width;
  let curX = (w - totalW) / 2;

  c.save();
  c.textAlign = 'left';
  chunk.forEach((word, i) => {
    const isCurrent = (start + i) === activeIdx;
    c.lineWidth = fontSize * 0.19;
    c.strokeStyle = isLightPaper ? '#FFFFFF' : '#0F172A';
    c.strokeText(word, curX, y);
    c.fillStyle = isCurrent ? (isLightPaper ? '#0F172A' : '#FACC15') : (isLightPaper ? '#475569' : '#FFFFFF');
    c.fillText(word, curX, y);
    curX += c.measureText(word + ' ').width;
  });
  c.restore();
}

window.renderFrame = function(sceneIdx, t, p, mouth, emotion, speakerId, subtitle) {
  const idx = Math.max(0, Math.min(sceneIdx, SCENES.length - 1));
  const sc = SCENES[idx] || {};
  const fn = CUSTOM_FNS[idx];

  // Smooth parallax drift & subtle zoom on scene start (0.35s pop-zoom transition!)
  const camShift = Math.sin(t * 0.55) * 18;
  const transProgress = Math.min(1, p * 6.0);
  const camZoom = (MODE === 'PENCIL_SKETCH') ? 1.0 : (1.0 + 0.03 * Math.sin(t * 0.7) + (1 - transProgress) * 0.04);

  ctx.save();
  ctx.clearRect(0, 0, W, H);
  ctx.translate(W / 2, H / 2); ctx.scale(camZoom, camZoom); ctx.translate(-W / 2, -H / 2);

  const bgFn = BG_FNS[idx];
  const img = LOADED_IMGS[idx];
  if (MODE === 'PENCIL_SKETCH') {
    if (bgFn) {
      drawCleanBackdrop(ctx, W, H, sc.accentHex, t, camShift, true);
      try { ctx.save(); ctx.strokeStyle = '#0F172A'; ctx.fillStyle = '#0F172A'; bgFn(ctx, W, H, t, p, camShift); ctx.restore(); }
      catch (e) { drawCleanBackdrop(ctx, W, H, sc.accentHex, t, camShift, true); }
    }
    drawPencilSketchScene(ctx, W, H, sc, t, p, mouth, emotion, fn);
  } else if (MODE === 'IMAGE_TO_VIDEO' && img && img.complete && img.naturalWidth > 0) {
    const scale = 1.0 + 0.08 * p;
    ctx.translate(W / 2, H / 2); ctx.scale(scale, scale); ctx.translate(-W / 2, -H / 2);
    const ratio = Math.max(W / img.naturalWidth, H / img.naturalHeight);
    ctx.drawImage(img, (W - img.naturalWidth * ratio) / 2, (H - img.naturalHeight * ratio) / 2, img.naturalWidth * ratio, img.naturalHeight * ratio);
  } else if (MODE === 'MOTION_EXPLAINER' && fn) {
    if (bgFn) {
      ctx.save();
      try { bgFn(ctx, W, H, t, p, camShift); }
      catch (e) { ctx.restore(); ctx.save(); drawPlace(ctx, W, H, sc.place, t, camShift); }
      finally { ctx.restore(); }
    } else {
      drawPlace(ctx, W, H, sc.place, t, camShift);
    }
    try { fn(ctx, W, H, t, p, mouth, emotion); } catch (e) {}
  } else {
    if (bgFn) {
      try { ctx.save(); bgFn(ctx, W, H, t, p, camShift); ctx.restore(); }
      catch (e) { drawCleanBackdrop(ctx, W, H, sc.accentHex, t, camShift, false); }
    } else {
      drawCleanBackdrop(ctx, W, H, sc.accentHex, t, camShift, false);
    }
    drawProps(ctx, W, H, sc.props, t);

    if (idx === 0 && PROJECT_TITLE && PROJECT_TITLE.trim()) {
      ctx.save();
      const maxW = W - 64;
      let fs = Math.round(Math.min(W, H) * 0.056);
      let lines = [PROJECT_TITLE.trim()];
      while (fs > 22) {
        ctx.font = '900 ' + fs + 'px sans-serif';
        if (ctx.measureText(PROJECT_TITLE).width <= maxW) { lines = [PROJECT_TITLE.trim()]; break; }
        const ws = PROJECT_TITLE.trim().split(/\s+/);
        if (ws.length >= 2) {
          let l1 = '', l2 = '';
          ws.forEach(wd => {
            const test = l1 ? (l1 + ' ' + wd) : wd;
            if (!l2 && ctx.measureText(test).width <= maxW) l1 = test;
            else l2 = l2 ? (l2 + ' ' + wd) : wd;
          });
          if (l1 && l2 && ctx.measureText(l2).width <= maxW) { lines = [l1, l2]; break; }
        }
        fs -= 2;
      }
      ctx.font = '900 ' + fs + 'px sans-serif';
      ctx.textAlign = 'center';
      ctx.textBaseline = 'top';
      lines.forEach((ln, li) => {
        const ty = H * 0.055 + li * (fs * 1.24);
        ctx.lineWidth = Math.max(5, Math.round(fs * 0.18)); ctx.strokeStyle = '#0F172A';
        ctx.strokeText(ln, W / 2, ty);
        ctx.fillStyle = '#FACC15';
        ctx.fillText(ln, W / 2, ty);
      });
      ctx.restore();
    }

    const activeIds = (sc.activeCharacterIds && sc.activeCharacterIds.length) ? sc.activeCharacterIds : CHARS.map(c => c.id).slice(0, 2);
    const cast = activeIds.map(id => CHARS.find(c => c.id === id)).filter(Boolean);
    const groundY = (W > H) ? H * 0.82 : H * 0.76;
    const chScale = (W > H) ? H * 0.00205 : (cast.length >= 2 ? W * 0.00192 : W * 0.00235);
    cast.forEach((ch, ci) => {
      const cx = cast.length === 1 ? W * 0.5 : (W * (0.25 + (ci / Math.max(1, cast.length - 1)) * 0.5));
      drawFlatCharacter(ctx, cx, groundY, chScale, ch, ch.id === speakerId, ch.id === speakerId ? mouth : 0, ch.id === speakerId ? emotion : 'happy', t);
    });

    if (fn) { try { fn(ctx, W, H, t, p, mouth, emotion); } catch (e) {} }
  }
  ctx.restore();

  // Crisp smooth fade-in transition at start of each scene
  if (p < 0.08) {
    ctx.save();
    ctx.fillStyle = MODE === 'PENCIL_SKETCH' ? 'rgba(255,255,255,' + (1 - p / 0.08) * 0.55 + ')' : 'rgba(15,23,42,' + (1 - p / 0.08) * 0.45 + ')';
    ctx.fillRect(0, 0, W, H);
    ctx.restore();
  }

  drawKaraokeSubtitles(ctx, W, H, subtitle, p, MODE === 'PENCIL_SKETCH');
  return 'ok';
};

let previewActive = ${if (previewAutoPlay) "true" else "false"};
let pScene = 0, pSpeakerId = '', pSub = '', pEmo = 'happy';
const startTs = performance.now();
window.setPreviewState = function(idx, spkId, sub, emo) { pScene = idx; pSpeakerId = spkId || ''; pSub = sub || ''; pEmo = emo || 'happy'; };
function loop(now) {
  if (!previewActive) return;
  try {
    const t = (now - startTs) / 1000.0;
    const p = (t % 4.5) / 4.5;
    const mouth = Math.abs(Math.sin(t * 10.0)) * 0.85;
    window.renderFrame(pScene, t, p, mouth, pEmo, pSpeakerId, pSub);
  } catch (e) {}
  requestAnimationFrame(loop);
}
try {
  window.renderFrame(0, 0.25, 0.15, 0.2, 'happy', '', '');
} catch (e) {}
if (previewActive) requestAnimationFrame(loop);
</script>
</body>
</html>
        """.trimIndent()
    }

    private fun encodeImageDataUrl(context: Context, uri: Uri): String? {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }
}
