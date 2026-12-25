package com.SnapToonAI.tahir.engine

import com.SnapToonAI.tahir.model.CartoonProject
import org.json.JSONArray
import org.json.JSONObject

object WebGL3DStageBuilder {

    fun buildStageHtml(
        project: CartoonProject,
        previewAutoPlay: Boolean = true
    ): String {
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
                put("ageGroup", ch.ageGroup)
                put("hairStyle", ch.hairStyle)
                put("outfit", ch.outfit)
                put("handProp", ch.handProp)
                put("pose", ch.pose)
            })
        }

        val scenesJson = JSONArray()
        project.scenes.forEach { sc ->
            scenesJson.put(JSONObject().apply {
                put("sceneNumber", sc.sceneNumber)
                put("title", sc.title)
                put("place", sc.place)
                put("activeCharacterIds", JSONArray(sc.activeCharacterIds))
                put("accentHex", sc.accentHex)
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
  html, body { width: 100%; height: 100%; background: #0f172a; overflow: hidden; }
  #stage { width: 100%; height: 100%; display: block; object-fit: contain; }
</style>
<script src="https://cdnjs.cloudflare.com/ajax/libs/three.js/r128/three.min.js"></script>
</head>
<body>
<canvas id="stage" width="$w" height="$h"></canvas>
<script>
const W = $w;
const H = $h;
const PROJECT_TITLE = $safeTitle;
const CHARS = $safeChars;
const SCENES = $safeScenes;

const stageCanvas = document.getElementById('stage');
const ctx = stageCanvas.getContext('2d');

function detectSpecies(charObj) {
  const sp = (charObj.species || '').toLowerCase().trim();
  if (sp && sp !== 'human') return sp;
  const hint = ((charObj.name || '') + ' ' + (charObj.role || '')).toLowerCase();
  if (hint.includes('cat') || hint.includes('billi') || hint.includes('বিড়াল') || hint.includes('বিড়াল') || hint.includes('বilli') || hint.includes('बिल्ली')) return 'cat';
  if (hint.includes('dog') || hint.includes('kutta') || hint.includes('কুকুর') || hint.includes('कुत्ता')) return 'dog';
  if (hint.includes('bird') || hint.includes('crow') || hint.includes('পাখি') || hint.includes('কাক')) return 'bird';
  if (hint.includes('rabbit') || hint.includes('bunny') || hint.includes('খরগোশ')) return 'rabbit';
  if (hint.includes('robot') || hint.includes('রোবট')) return 'robot';
  return 'human';
}

function normalizePlace(raw) {
  const p = (raw || 'bus_stop').toLowerCase();
  if (p.includes('bus') || p.includes('rain') || p.includes('stop') || p.includes('বৃষ্টি') || p.includes('বাস')) return 'bus_stop';
  if (p.includes('space') || p.includes('moon') || p.includes('star') || p.includes('planet')) return 'space_night';
  if (p.includes('city') || p.includes('road') || p.includes('street')) return 'city_road';
  if (p.includes('desert') || p.includes('sand')) return 'desert';
  if (p.includes('forest') || p.includes('jungle') || p.includes('park')) return 'forest';
  if (p.includes('office') || p.includes('home') || p.includes('room')) return 'office';
  if (p.includes('class') || p.includes('school')) return 'classroom';
  if (p.includes('ocean') || p.includes('sea') || p.includes('beach')) return 'ocean';
  return 'farm_barn';
}

function drawWrappedTitle(c, text, w, h) {
  if (!text || !text.trim()) return;
  const maxW = w - 64;
  let fs = Math.round(Math.min(w, h) * 0.056);
  c.save();
  c.textAlign = 'center';
  c.textBaseline = 'top';
  let lines = [text.trim()];
  while (fs > 22) {
    c.font = '900 ' + fs + 'px sans-serif';
    if (c.measureText(text).width <= maxW) {
      lines = [text.trim()];
      break;
    }
    const words = text.trim().split(/\s+/);
    if (words.length >= 2) {
      let l1 = '', l2 = '';
      words.forEach(wd => {
        const test = l1 ? (l1 + ' ' + wd) : wd;
        if (!l2 && c.measureText(test).width <= maxW) l1 = test;
        else l2 = l2 ? (l2 + ' ' + wd) : wd;
      });
      if (l1 && l2 && c.measureText(l2).width <= maxW) {
        lines = [l1, l2];
        break;
      }
    }
    fs -= 2;
  }
  c.font = '900 ' + fs + 'px sans-serif';
  const y0 = Math.round(h * 0.045);
  const lh = Math.round(fs * 1.24);
  lines.forEach((ln, idx) => {
    c.lineWidth = Math.max(5, Math.round(fs * 0.18));
    c.strokeStyle = 'rgba(15, 23, 42, 0.92)';
    c.strokeText(ln, w / 2, y0 + idx * lh);
    c.fillStyle = '#FACC15';
    c.fillText(ln, w / 2, y0 + idx * lh);
  });
  c.restore();
}

function drawKaraokeSubtitles(c, w, h, subtitle, p) {
  if (!subtitle || !subtitle.trim()) return;
  const clean = subtitle.replace(/<[^>]+>/g, '').trim();
  const words = clean.split(/\s+/);
  const activeIdx = Math.min(words.length - 1, Math.floor(p * words.length));
  const fs = Math.round((w > h ? h : w) * 0.052);
  c.font = '900 ' + fs + 'px sans-serif';
  const start = Math.max(0, Math.floor(activeIdx / 4) * 4);
  const chunk = words.slice(start, start + 4);
  const fullText = chunk.join(' ');
  const totalW = Math.min(w - 48, c.measureText(fullText).width);
  let curX = (w - totalW) / 2;
  const y = h * 0.89;

  c.save();
  // Soft rounded pill backdrop for readability
  c.fillStyle = 'rgba(15, 23, 42, 0.56)';
  const padX = 20, padY = 10;
  c.beginPath();
  c.roundRect ? c.roundRect(curX - padX, y - fs - 4, totalW + padX * 2, fs + padY * 2, 16)
              : c.rect(curX - padX, y - fs - 4, totalW + padX * 2, fs + padY * 2);
  c.fill();

  c.textAlign = 'left';
  chunk.forEach((word, i) => {
    const isCurrent = (start + i) === activeIdx;
    c.lineWidth = Math.max(4, fs * 0.16);
    c.strokeStyle = '#0F172A';
    c.strokeText(word, curX, y);
    c.fillStyle = isCurrent ? '#FACC15' : '#FFFFFF';
    c.fillText(word, curX, y);
    curX += c.measureText(word + ' ').width;
  });
  c.restore();
}

// --- THREE.JS 3D WEBGL ENGINE ---
const hasThree = (typeof THREE !== 'undefined');
let renderer, scene, camera, envGroup, castGroup, rainPoints;
let currentEnvKey = '';
const charRigs = {};

function makeRoadTexture() {
  const cv = document.createElement('canvas'); cv.width = 256; cv.height = 256;
  const g = cv.getContext('2d');
  g.fillStyle = '#1e293b'; g.fillRect(0, 0, 256, 256);
  for (let i = 0; i < 650; i++) {
    g.fillStyle = i % 2 === 0 ? 'rgba(255,255,255,0.04)' : 'rgba(0,0,0,0.12)';
    g.fillRect(Math.random() * 256, Math.random() * 256, 2, 2);
  }
  g.fillStyle = '#facc15'; g.fillRect(118, 16, 20, 90); g.fillRect(118, 150, 20, 90);
  const tx = new THREE.CanvasTexture(cv); tx.wrapS = tx.wrapT = THREE.RepeatWrapping; tx.repeat.set(6, 2);
  return tx;
}

function makeSignTexture(label) {
  const cv = document.createElement('canvas'); cv.width = 256; cv.height = 64;
  const g = cv.getContext('2d');
  g.fillStyle = '#0f172a'; g.fillRect(0, 0, 256, 64);
  g.strokeStyle = '#38bdf8'; g.lineWidth = 6; g.strokeRect(4, 4, 248, 56);
  g.fillStyle = '#f8fafc'; g.font = 'bold 28px sans-serif'; g.textAlign = 'center'; g.textBaseline = 'middle';
  g.fillText(label, 128, 34);
  return new THREE.CanvasTexture(cv);
}

function makeFurTexture(baseHex, stripeHex) {
  const cv = document.createElement('canvas'); cv.width = 128; cv.height = 128;
  const g = cv.getContext('2d');
  g.fillStyle = baseHex || '#f59e0b'; g.fillRect(0, 0, 128, 128);
  g.fillStyle = stripeHex || 'rgba(120,53,15,0.38)';
  for (let y = 8; y < 128; y += 22) {
    g.beginPath(); g.ellipse(64, y, 68, 5, 0, 0, Math.PI * 2); g.fill();
  }
  return new THREE.CanvasTexture(cv);
}

function addMat(color, opts) {
  return new THREE.MeshStandardMaterial(Object.assign({ color: color, roughness: 0.62, metalness: 0.06 }, opts || {}));
}

function buildHandProp(propName) {
  const p = (propName || 'none').toLowerCase();
  const g = new THREE.Group();
  if (p === 'none') return g;
  if (p === 'umbrella') {
    const shaft = new THREE.Mesh(new THREE.CylinderGeometry(0.025, 0.025, 1.35, 10), addMat(0x1e293b, { metalness: 0.6 }));
    shaft.position.y = 0.62; g.add(shaft);
    const dome = new THREE.Mesh(new THREE.ConeGeometry(0.88, 0.34, 8), addMat(0x2563eb, { roughness: 0.45 }));
    dome.position.y = 1.24; g.add(dome);
    const j = new THREE.Mesh(new THREE.TorusGeometry(0.06, 0.02, 8, 12, Math.PI), addMat(0x92400e));
    j.position.set(0.06, -0.05, 0); j.rotation.z = Math.PI; g.add(j);
  } else if (p === 'tea_cup') {
    const cup = new THREE.Mesh(new THREE.CylinderGeometry(0.09, 0.07, 0.16, 12), addMat(0xf8fafc));
    cup.position.y = 0.06; g.add(cup);
    const tea = new THREE.Mesh(new THREE.CylinderGeometry(0.075, 0.075, 0.02, 12), addMat(0x92400e));
    tea.position.y = 0.13; g.add(tea);
  } else if (p === 'phone') {
    const ph = new THREE.Mesh(new THREE.BoxGeometry(0.11, 0.2, 0.022), addMat(0x0f172a, { roughness: 0.25 }));
    ph.position.y = 0.08; g.add(ph);
    const scr = new THREE.Mesh(new THREE.PlaneGeometry(0.09, 0.16), new THREE.MeshBasicMaterial({ color: 0x38bdf8 }));
    scr.position.set(0, 0.08, 0.013); g.add(scr);
  } else if (p === 'flashlight') {
    const body = new THREE.Mesh(new THREE.CylinderGeometry(0.045, 0.04, 0.28, 10), addMat(0x475569, { metalness: 0.5 }));
    body.rotation.x = Math.PI / 2; g.add(body);
    const lens = new THREE.Mesh(new THREE.CircleGeometry(0.045, 10), new THREE.MeshBasicMaterial({ color: 0xfef08a }));
    lens.position.z = 0.145; g.add(lens);
  } else if (p === 'book') {
    const bk = new THREE.Mesh(new THREE.BoxGeometry(0.24, 0.3, 0.06), addMat(0xdc2626));
    bk.position.y = 0.1; g.add(bk);
    const pg = new THREE.Mesh(new THREE.BoxGeometry(0.21, 0.27, 0.045), addMat(0xfefce8));
    pg.position.set(0.015, 0.1, 0); g.add(pg);
  } else if (p === 'mic') {
    const hdl = new THREE.Mesh(new THREE.CylinderGeometry(0.028, 0.022, 0.24, 10), addMat(0x1e293b));
    hdl.position.y = 0.08; g.add(hdl);
    const tip = new THREE.Mesh(new THREE.SphereGeometry(0.055, 12, 12), addMat(0x94a3b8, { metalness: 0.7 }));
    tip.position.y = 0.23; g.add(tip);
  } else if (p === 'bag') {
    const bag = new THREE.Mesh(new THREE.BoxGeometry(0.28, 0.26, 0.14), addMat(0xd97706));
    bag.position.y = -0.14; g.add(bag);
  } else if (p === 'stick') {
    const st = new THREE.Mesh(new THREE.CylinderGeometry(0.025, 0.02, 0.95, 8), addMat(0x78350f));
    st.position.y = -0.32; g.add(st);
  }
  return g;
}

function buildArticulatedRig(ch) {
  const sp = detectSpecies(ch);
  const ageScale = ch.ageGroup === 'adult' ? 1.15 : (ch.ageGroup === 'elder' ? 1.05 : 1.0);
  const root = new THREE.Group();

  const skinColor = ch.skinHex || (sp === 'cat' ? '#f59e0b' : (sp === 'dog' ? '#d97706' : (sp === 'rabbit' ? '#f1f5f9' : '#f6c7a3')));
  const shirtColor = ch.shirtHex || '#3b82f6';
  const pantsColor = ch.pantsHex || '#1e293b';
  const hairColor = ch.hairHex || '#1e293b';
  const isAnimal = (sp === 'cat' || sp === 'dog' || sp === 'rabbit');
  const bodyMat = isAnimal ? new THREE.MeshStandardMaterial({ map: makeFurTexture(skinColor, hairColor), roughness: 0.75 }) : addMat(shirtColor);
  const skinMat = addMat(skinColor, { roughness: 0.65 });
  const creamMat = addMat('#fef3c7', { roughness: 0.75 });
  const padMat = addMat('#fb7185', { roughness: 0.55 });
  const pantsMat = isAnimal ? bodyMat : addMat(pantsColor);
  const shoeMat = isAnimal ? creamMat : addMat('#0f172a');

  const isShort = (sp === 'cat' || sp === 'dog' || sp === 'bird' || sp === 'rabbit');
  const legLen = isShort ? 0.42 : 0.66;
  const torsoH = isShort ? 0.68 : 0.86;
  const torsoR = isShort ? 0.31 : 0.34;
  const headR = isShort ? 0.34 : 0.33;

  // Ground shadow blob
  const shGeo = new THREE.CircleGeometry(torsoR * 1.45, 24);
  const shMat = new THREE.MeshBasicMaterial({ color: 0x020617, transparent: true, opacity: 0.32 });
  const shadow = new THREE.Mesh(shGeo, shMat); shadow.rotation.x = -Math.PI / 2; shadow.position.y = 0.01;
  root.add(shadow);

  // Body pivot (for squash/stretch & bounce)
  const bodyPivot = new THREE.Group();
  root.add(bodyPivot);

  // --- LEGS (Hip/Thigh + Knee + Shin + Grounded Shoe/Paw) ---
  function makeLeg(side) {
    const legPivot = new THREE.Group();
    legPivot.position.set(side * (torsoR * 0.48), legLen, 0);
    const thigh = new THREE.Mesh(new THREE.CylinderGeometry(0.11, 0.095, legLen * 0.56, 12), pantsMat);
    thigh.position.y = -legLen * 0.25; legPivot.add(thigh);
    const knee = new THREE.Mesh(new THREE.SphereGeometry(0.092, 10, 10), pantsMat);
    knee.position.y = -legLen * 0.52; legPivot.add(knee);
    const shin = new THREE.Mesh(new THREE.CylinderGeometry(0.09, 0.08, legLen * 0.48, 12), pantsMat);
    shin.position.y = -legLen * 0.74; legPivot.add(shin);
    const foot = new THREE.Mesh(new THREE.SphereGeometry(isAnimal ? 0.115 : 0.12, 12, 10), shoeMat);
    foot.scale.set(1.0, 0.58, 1.45);
    foot.position.set(0, -legLen + 0.06, 0.05);
    legPivot.add(foot);
    if (isAnimal) {
      const pad = new THREE.Mesh(new THREE.SphereGeometry(0.04, 8, 8), padMat);
      pad.scale.set(1.0, 0.5, 0.8); pad.position.set(0, -legLen + 0.03, 0.16); legPivot.add(pad);
    }
    return legPivot;
  }
  const leftLeg = makeLeg(-1);
  const rightLeg = makeLeg(1);
  bodyPivot.add(leftLeg); bodyPivot.add(rightLeg);

  // --- TORSO + OUTFIT ---
  const torsoY = legLen + torsoH * 0.48;
  const torso = new THREE.Mesh(new THREE.CylinderGeometry(torsoR * 0.88, torsoR * 1.02, torsoH, 16), bodyMat);
  torso.position.y = torsoY; bodyPivot.add(torso);
  if (isAnimal) {
    const belly = new THREE.Mesh(new THREE.SphereGeometry(torsoR * 0.68, 14, 14), creamMat);
    belly.scale.set(0.95, 1.15, 0.55); belly.position.set(0, torsoY - 0.02, torsoR * 0.64);
    bodyPivot.add(belly);
  } else if (ch.outfit === 'panjabi') {
    const kurta = new THREE.Mesh(new THREE.CylinderGeometry(torsoR * 1.0, torsoR * 1.08, 0.42, 16), addMat(shirtColor));
    kurta.position.y = legLen - 0.02; bodyPivot.add(kurta);
  } else if (ch.outfit === 'suit') {
    const tie = new THREE.Mesh(new THREE.BoxGeometry(0.08, 0.42, 0.04), addMat('#dc2626'));
    tie.position.set(0, torsoY + 0.06, torsoR * 0.9); bodyPivot.add(tie);
  } else if (ch.outfit === 'apron') {
    const ap = new THREE.Mesh(new THREE.BoxGeometry(torsoR * 1.25, torsoH * 0.86, 0.06), addMat('#f8fafc'));
    ap.position.set(0, torsoY - 0.08, torsoR * 0.9); bodyPivot.add(ap);
  }

  // --- NECK CONNECTOR (no floating head!) ---
  const neckY = legLen + torsoH;
  const neck = new THREE.Mesh(new THREE.CylinderGeometry(0.11, 0.13, 0.18, 12), isAnimal ? bodyMat : skinMat);
  neck.position.y = neckY; bodyPivot.add(neck);

  // --- ARMS (Rounded Shoulder Cap + Upper Arm + Elbow + Forearm + Hand/Paw + handSocket) ---
  function makeArm(side) {
    const shoulder = new THREE.Group();
    shoulder.position.set(side * (torsoR * 0.96), legLen + torsoH * 0.82, 0);
    const cap = new THREE.Mesh(new THREE.SphereGeometry(0.115, 12, 12), isAnimal ? bodyMat : addMat(shirtColor));
    shoulder.add(cap);
    const armLen = isShort ? 0.34 : 0.46;
    const upper = new THREE.Mesh(new THREE.CylinderGeometry(0.09, 0.08, armLen * 0.54, 12), isAnimal ? bodyMat : addMat(shirtColor));
    upper.position.y = -armLen * 0.25; shoulder.add(upper);
    const elbow = new THREE.Mesh(new THREE.SphereGeometry(0.078, 10, 10), isAnimal ? bodyMat : addMat(shirtColor));
    elbow.position.y = -armLen * 0.52; shoulder.add(elbow);
    const fore = new THREE.Mesh(new THREE.CylinderGeometry(0.076, 0.068, armLen * 0.48, 12), isAnimal ? bodyMat : skinMat);
    fore.position.y = -armLen * 0.76; shoulder.add(fore);
    const hand = new THREE.Mesh(new THREE.SphereGeometry(0.09, 12, 12), isAnimal ? creamMat : skinMat);
    hand.position.y = -armLen; shoulder.add(hand);
    if (isAnimal) {
      for (let tIdx = -1; tIdx <= 1; tIdx++) {
        const toe = new THREE.Mesh(new THREE.SphereGeometry(0.025, 8, 8), padMat);
        toe.position.set(tIdx * 0.036, -armLen - 0.02, 0.078); shoulder.add(toe);
      }
    }
    const socket = new THREE.Group();
    socket.position.set(0, -armLen, 0.06);
    shoulder.add(socket);
    return { shoulder, socket };
  }
  const leftArmObj = makeArm(-1);
  const rightArmObj = makeArm(1);
  bodyPivot.add(leftArmObj.shoulder);
  bodyPivot.add(rightArmObj.shoulder);

  // Attach handheld prop directly to right hand socket!
  if (ch.handProp && ch.handProp !== 'none') {
    rightArmObj.socket.add(buildHandProp(ch.handProp));
  }

  // Tail for cat/dog/rabbit
  let tailGroup = null;
  if (sp === 'cat' || sp === 'dog') {
    tailGroup = new THREE.Group();
    tailGroup.position.set(0, legLen + 0.16, -torsoR * 0.85);
    const segs = 5;
    let prev = tailGroup;
    for (let s = 0; s < segs; s++) {
      const sg = new THREE.Mesh(new THREE.CylinderGeometry(0.055, 0.062, 0.18, 10), bodyMat);
      sg.position.set(0, 0.08, -0.04);
      sg.rotation.x = -0.22;
      const gNode = new THREE.Group();
      gNode.add(sg);
      if (s > 0) gNode.position.set(0, 0.15, -0.05);
      prev.add(gNode);
      prev = gNode;
    }
    bodyPivot.add(tailGroup);
  }

  // --- HEAD ---
  const headGroup = new THREE.Group();
  headGroup.position.set(0, neckY + headR * 0.92, 0);
  bodyPivot.add(headGroup);

  const head = new THREE.Mesh(new THREE.SphereGeometry(headR, 20, 20), isAnimal ? bodyMat : skinMat);
  headGroup.add(head);

  // Species ears / beak / antenna
  if (sp === 'cat') {
    [-1, 1].forEach(side => {
      const ear = new THREE.Mesh(new THREE.ConeGeometry(0.11, 0.28, 4), bodyMat);
      ear.position.set(side * 0.21, headR * 0.88, 0); ear.rotation.z = -side * 0.22;
      headGroup.add(ear);
      const inner = new THREE.Mesh(new THREE.ConeGeometry(0.065, 0.18, 4), padMat);
      inner.position.set(side * 0.21, headR * 0.86, 0.05); inner.rotation.z = -side * 0.22;
      headGroup.add(inner);
    });
    const nose = new THREE.Mesh(new THREE.SphereGeometry(0.045, 10, 10), padMat);
    nose.position.set(0, -0.04, headR * 0.96); headGroup.add(nose);
    // Collar + Golden Bell
    const collar = new THREE.Mesh(new THREE.TorusGeometry(0.24, 0.04, 8, 20), addMat('#dc2626'));
    collar.rotation.x = Math.PI / 2; collar.position.y = neckY - 0.02; bodyPivot.add(collar);
    const bell = new THREE.Mesh(new THREE.SphereGeometry(0.055, 10, 10), addMat('#facc15', { metalness: 0.8, roughness: 0.2 }));
    bell.position.set(0, neckY - 0.06, 0.25); bodyPivot.add(bell);
  } else if (sp === 'dog') {
    [-1, 1].forEach(side => {
      const ear = new THREE.Mesh(new THREE.SphereGeometry(0.12, 10, 10), addMat(hairColor));
      ear.scale.set(0.65, 1.8, 0.5); ear.position.set(side * 0.34, 0.02, 0.02); ear.rotation.z = side * 0.2;
      headGroup.add(ear);
    });
    const snout = new THREE.Mesh(new THREE.SphereGeometry(0.12, 12, 12), creamMat);
    snout.scale.set(1.2, 0.75, 1.1); snout.position.set(0, -0.08, headR * 0.82); headGroup.add(snout);
    const nose = new THREE.Mesh(new THREE.SphereGeometry(0.05, 10, 10), addMat('#0f172a'));
    nose.position.set(0, -0.04, headR * 1.12); headGroup.add(nose);
  } else if (sp === 'rabbit') {
    [-1, 1].forEach(side => {
      const ear = new THREE.Mesh(new THREE.SphereGeometry(0.09, 10, 10), bodyMat);
      ear.scale.set(0.75, 2.8, 0.45); ear.position.set(side * 0.14, headR + 0.22, 0); ear.rotation.z = -side * 0.1;
      headGroup.add(ear);
    });
  } else if (sp === 'bird') {
    const beak = new THREE.Mesh(new THREE.ConeGeometry(0.08, 0.22, 4), addMat('#f97316'));
    beak.rotation.x = Math.PI / 2; beak.position.set(0, -0.03, headR * 1.05); headGroup.add(beak);
  } else if (sp === 'robot') {
    const ant = new THREE.Mesh(new THREE.CylinderGeometry(0.02, 0.02, 0.26, 8), addMat('#64748b'));
    ant.position.y = headR + 0.12; headGroup.add(ant);
    const bulb = new THREE.Mesh(new THREE.SphereGeometry(0.06, 10, 10), new THREE.MeshBasicMaterial({ color: 0x38bdf8 }));
    bulb.position.y = headR + 0.26; headGroup.add(bulb);
  } else {
    // Human hairstyles
    const hs = ch.hairStyle || 'short_tuft';
    const hMat = addMat(hairColor);
    if (hs !== 'bald') {
      const cap = new THREE.Mesh(new THREE.SphereGeometry(headR * 1.03, 18, 12, 0, Math.PI * 2, 0, Math.PI * 0.56), hMat);
      cap.position.y = 0.04; headGroup.add(cap);
      if (hs === 'spiky') {
        for (let k = -1; k <= 1; k++) {
          const spk = new THREE.Mesh(new THREE.ConeGeometry(0.08, 0.22, 6), hMat);
          spk.position.set(k * 0.14, headR + 0.05, 0.02); headGroup.add(spk);
        }
      } else if (hs === 'ponytail') {
        const pt = new THREE.Mesh(new THREE.SphereGeometry(0.11, 10, 10), hMat);
        pt.scale.set(0.8, 1.5, 0.8); pt.position.set(0, -0.02, -headR - 0.06); headGroup.add(pt);
      } else if (hs === 'curly') {
        for (let k = 0; k < 5; k++) {
          const puff = new THREE.Mesh(new THREE.SphereGeometry(0.11, 10, 10), hMat);
          const ang = (k / 5) * Math.PI - Math.PI * 0.1;
          puff.position.set(Math.cos(ang) * 0.26, headR * 0.72, Math.sin(ang) * 0.15); headGroup.add(puff);
        }
      }
    }
  }

  // Hat / Glasses / Crown
  if (ch.hatType === 'cap') {
    const dome = new THREE.Mesh(new THREE.SphereGeometry(headR * 1.05, 16, 10, 0, Math.PI * 2, 0, Math.PI * 0.5), addMat('#ef4444'));
    dome.position.y = 0.08; headGroup.add(dome);
    const brim = new THREE.Mesh(new THREE.BoxGeometry(0.42, 0.04, 0.28), addMat('#dc2626'));
    brim.position.set(0, 0.09, headR * 0.9); headGroup.add(brim);
  } else if (ch.hatType === 'straw_hat') {
    const brim = new THREE.Mesh(new THREE.CylinderGeometry(0.56, 0.56, 0.04, 20), addMat('#facc15'));
    brim.position.y = 0.2; headGroup.add(brim);
    const top = new THREE.Mesh(new THREE.CylinderGeometry(0.28, 0.32, 0.24, 16), addMat('#eab308'));
    top.position.y = 0.32; headGroup.add(top);
  } else if (ch.hatType === 'crown') {
    const cr = new THREE.Mesh(new THREE.CylinderGeometry(0.24, 0.28, 0.18, 6), addMat('#facc15', { metalness: 0.75, roughness: 0.2 }));
    cr.position.y = headR + 0.06; headGroup.add(cr);
  } else if (ch.hatType === 'glasses') {
    [-1, 1].forEach(side => {
      const fr = new THREE.Mesh(new THREE.TorusGeometry(0.085, 0.015, 8, 16), addMat('#0f172a'));
      fr.position.set(side * 0.12, 0.04, headR * 0.96); headGroup.add(fr);
    });
  }

  // Eyes (with blink scale) + lip-sync mouth
  const eyeGeo = new THREE.SphereGeometry(0.052, 12, 12);
  const eyeMat = addMat('#0f172a', { roughness: 0.15 });
  const lEye = new THREE.Mesh(eyeGeo, eyeMat); lEye.position.set(-0.11, 0.04, headR * 0.92);
  const rEye = new THREE.Mesh(eyeGeo, eyeMat); rEye.position.set(0.11, 0.04, headR * 0.92);
  headGroup.add(lEye); headGroup.add(rEye);
  const mouth = new THREE.Mesh(new THREE.SphereGeometry(0.065, 10, 10), addMat('#7f1d1d'));
  mouth.scale.set(1.2, 0.32, 0.5);
  mouth.position.set(0, -0.14, headR * 0.9);
  headGroup.add(mouth);

  root.scale.setScalar(ageScale);
  return { root, bodyPivot, headGroup, leftArm: leftArmObj.shoulder, rightArm: rightArmObj.shoulder, leftLeg, rightLeg, tailGroup, lEye, rEye, mouth, pose: ch.pose || 'idle_breathe' };
}

function buildEnvironment(placeKey) {
  while (envGroup.children.length > 0) envGroup.remove(envGroup.children[0]);
  rainPoints = null;

  if (placeKey === 'bus_stop' || placeKey === 'city_road') {
    scene.background = new THREE.Color(placeKey === 'bus_stop' ? 0x0b1224 : 0x60a5fa);
    scene.fog = new THREE.FogExp2(placeKey === 'bus_stop' ? 0x0b1224 : 0x93c5fd, placeKey === 'bus_stop' ? 0.045 : 0.018);
    // Road
    const road = new THREE.Mesh(new THREE.PlaneGeometry(24, 12), new THREE.MeshStandardMaterial({ map: makeRoadTexture(), roughness: 0.35, metalness: 0.2 }));
    road.rotation.x = -Math.PI / 2; road.position.set(0, 0, 2.2); envGroup.add(road);
    // Sidewalk
    const walk = new THREE.Mesh(new THREE.BoxGeometry(24, 0.14, 5.5), addMat(placeKey === 'bus_stop' ? '#334155' : '#cbd5e1', { roughness: 0.5 }));
    walk.position.set(0, 0.07, -1.8); envGroup.add(walk);
    // Shelter
    const roof = new THREE.Mesh(new THREE.BoxGeometry(4.6, 0.14, 1.8), addMat('#1e293b', { metalness: 0.4 }));
    roof.position.set(0, 2.65, -2.2); envGroup.add(roof);
    [-2.0, 2.0].forEach(px => {
      const post = new THREE.Mesh(new THREE.CylinderGeometry(0.06, 0.06, 2.6, 10), addMat('#64748b', { metalness: 0.6 }));
      post.position.set(px, 1.35, -2.6); envGroup.add(post);
    });
    const sign = new THREE.Mesh(new THREE.PlaneGeometry(1.9, 0.48), new THREE.MeshBasicMaterial({ map: makeSignTexture('BUS STOP · 42') }));
    sign.position.set(0, 2.95, -1.32); envGroup.add(sign);
    const bench = new THREE.Mesh(new THREE.BoxGeometry(2.4, 0.12, 0.65), addMat('#92400e'));
    bench.position.set(0, 0.58, -2.25); envGroup.add(bench);
    // Street lamp
    const pole = new THREE.Mesh(new THREE.CylinderGeometry(0.05, 0.07, 3.8, 10), addMat('#475569'));
    pole.position.set(3.2, 1.9, -1.8); envGroup.add(pole);
    const bulb = new THREE.Mesh(new THREE.SphereGeometry(0.18, 12, 12), new THREE.MeshBasicMaterial({ color: 0xfef08a }));
    bulb.position.set(2.9, 3.7, -1.6); envGroup.add(bulb);
    const lampLight = new THREE.PointLight(0xffe4a1, placeKey === 'bus_stop' ? 2.2 : 0.6, 12);
    lampLight.position.set(2.9, 3.6, -1.4); envGroup.add(lampLight);
    if (placeKey === 'bus_stop') {
      const rCount = 420;
      const pos = new Float32Array(rCount * 3);
      for (let i = 0; i < rCount; i++) {
        pos[i * 3] = (Math.random() - 0.5) * 12;
        pos[i * 3 + 1] = Math.random() * 6;
        pos[i * 3 + 2] = (Math.random() - 0.5) * 8;
      }
      const rGeo = new THREE.BufferGeometry();
      rGeo.setAttribute('position', new THREE.BufferAttribute(pos, 3));
      rainPoints = new THREE.Points(rGeo, new THREE.PointsMaterial({ color: 0xbae6fd, size: 0.05, transparent: true, opacity: 0.65 }));
      envGroup.add(rainPoints);
    }
  } else if (placeKey === 'space_night') {
    scene.background = new THREE.Color(0x090b1f);
    scene.fog = new THREE.FogExp2(0x090b1f, 0.03);
    const floor = new THREE.Mesh(new THREE.PlaneGeometry(24, 24), addMat('#334155', { roughness: 0.9 }));
    floor.rotation.x = -Math.PI / 2; envGroup.add(floor);
    const planet = new THREE.Mesh(new THREE.SphereGeometry(1.4, 20, 20), addMat('#fb923c'));
    planet.position.set(2.8, 3.2, -5.5); envGroup.add(planet);
  } else if (placeKey === 'forest') {
    scene.background = new THREE.Color(0x7dd3fc);
    scene.fog = new THREE.FogExp2(0xbae6fd, 0.02);
    const floor = new THREE.Mesh(new THREE.PlaneGeometry(24, 24), addMat('#22c55e', { roughness: 0.85 }));
    floor.rotation.x = -Math.PI / 2; envGroup.add(floor);
    [-3.2, 3.2, -1.6, 2.1].forEach((tx, idx) => {
      const tr = new THREE.Mesh(new THREE.CylinderGeometry(0.14, 0.18, 1.5, 8), addMat('#78350f'));
      tr.position.set(tx, 0.75, -2.8 - (idx % 2) * 1.4); envGroup.add(tr);
      const lf = new THREE.Mesh(new THREE.ConeGeometry(0.95, 2.2, 8), addMat('#15803d'));
      lf.position.set(tx, 2.1, -2.8 - (idx % 2) * 1.4); envGroup.add(lf);
    });
  } else if (placeKey === 'ocean') {
    scene.background = new THREE.Color(0x38bdf8);
    scene.fog = new THREE.FogExp2(0xbae6fd, 0.015);
    const sand = new THREE.Mesh(new THREE.PlaneGeometry(24, 10), addMat('#fde68a', { roughness: 0.9 }));
    sand.rotation.x = -Math.PI / 2; sand.position.z = 2.0; envGroup.add(sand);
    const sea = new THREE.Mesh(new THREE.PlaneGeometry(24, 12), addMat('#0284c7', { roughness: 0.25 }));
    sea.rotation.x = -Math.PI / 2; sea.position.set(0, -0.05, -5.5); envGroup.add(sea);
  } else if (placeKey === 'desert') {
    scene.background = new THREE.Color(0xfcd34d);
    scene.fog = new THREE.FogExp2(0xfde68a, 0.02);
    const sand = new THREE.Mesh(new THREE.PlaneGeometry(24, 24), addMat('#f59e0b', { roughness: 0.9 }));
    sand.rotation.x = -Math.PI / 2; envGroup.add(sand);
  } else if (placeKey === 'office' || placeKey === 'classroom') {
    scene.background = new THREE.Color(placeKey === 'office' ? 0xeef2ff : 0xfffbeb);
    scene.fog = null;
    const floor = new THREE.Mesh(new THREE.PlaneGeometry(24, 24), addMat('#d97706', { roughness: 0.6 }));
    floor.rotation.x = -Math.PI / 2; envGroup.add(floor);
    const wall = new THREE.Mesh(new THREE.PlaneGeometry(20, 8), addMat(placeKey === 'office' ? '#f8fafc' : '#fef3c7'));
    wall.position.set(0, 3.8, -3.5); envGroup.add(wall);
    if (placeKey === 'classroom') {
      const board = new THREE.Mesh(new THREE.BoxGeometry(4.4, 2.0, 0.1), addMat('#14532d'));
      board.position.set(0, 2.2, -3.4); envGroup.add(board);
    }
  } else {
    // farm_barn
    scene.background = new THREE.Color(0x7dd3fc);
    scene.fog = new THREE.FogExp2(0xbae6fd, 0.015);
    const floor = new THREE.Mesh(new THREE.PlaneGeometry(24, 24), addMat('#4ade80', { roughness: 0.85 }));
    floor.rotation.x = -Math.PI / 2; envGroup.add(floor);
    const barn = new THREE.Mesh(new THREE.BoxGeometry(2.8, 2.2, 2.2), addMat('#dc2626'));
    barn.position.set(2.4, 1.1, -3.8); envGroup.add(barn);
    const roof = new THREE.Mesh(new THREE.ConeGeometry(2.2, 1.1, 4), addMat('#7f1d1d'));
    roof.rotation.y = Math.PI / 4; roof.position.set(2.4, 2.75, -3.8); envGroup.add(roof);
  }
}

if (hasThree) {
  renderer = new THREE.WebGLRenderer({ antialias: true, preserveDrawingBuffer: true, alpha: false });
  renderer.setSize(W, H);
  renderer.setPixelRatio(1);
  scene = new THREE.Scene();
  camera = new THREE.PerspectiveCamera(42, W / H, 0.1, 60);
  camera.position.set(0, 1.75, W > H ? 5.4 : 7.4);
  camera.lookAt(0, 1.1, -0.4);

  const hemi = new THREE.HemisphereLight(0xe0f2fe, 0x334155, 0.95); scene.add(hemi);
  const key = new THREE.DirectionalLight(0xffffff, 1.15); key.position.set(4, 7, 6); scene.add(key);
  const rim = new THREE.DirectionalLight(0x38bdf8, 0.55); rim.position.set(-4, 4, -3); scene.add(rim);

  envGroup = new THREE.Group(); scene.add(envGroup);
  castGroup = new THREE.Group(); scene.add(castGroup);

  CHARS.forEach(ch => {
    const rig = buildArticulatedRig(ch);
    charRigs[ch.id] = rig;
    castGroup.add(rig.root);
  });
}

window.renderFrame = function(sceneIdx, t, p, mouth, emotion, speakerId, subtitle) {
  const idx = Math.max(0, Math.min(sceneIdx, Math.max(0, SCENES.length - 1)));
  const sc = SCENES[idx] || {};

  if (hasThree && renderer) {
    const envKey = normalizePlace(sc.place);
    if (envKey !== currentEnvKey) {
      buildEnvironment(envKey);
      currentEnvKey = envKey;
    }

    // Smooth camera drift
    const zBase = (W > H ? 5.3 : 7.3) - Math.sin(p * Math.PI) * 0.35;
    camera.position.set(Math.sin(t * 0.45) * 0.55, 1.72 + Math.sin(t * 0.6) * 0.08, zBase);
    camera.lookAt(0, 1.1, -0.4);

    // Rain animation
    if (rainPoints) {
      const arr = rainPoints.geometry.attributes.position.array;
      for (let i = 0; i < arr.length; i += 3) {
        arr[i + 1] -= 0.22;
        if (arr[i + 1] < 0) arr[i + 1] = 6;
      }
      rainPoints.geometry.attributes.position.needsUpdate = true;
    }

    const activeIds = (sc.activeCharacterIds && sc.activeCharacterIds.length)
      ? sc.activeCharacterIds
      : CHARS.slice(0, 2).map(c => c.id);

    CHARS.forEach(ch => {
      const rig = charRigs[ch.id];
      if (!rig) return;
      const slot = activeIds.indexOf(ch.id);
      if (slot < 0) {
        rig.root.visible = false;
        return;
      }
      rig.root.visible = true;
      const count = activeIds.length;
      const spacing = count === 1 ? 0 : (W > H ? 1.85 : 1.55);
      const xPos = count === 1 ? 0 : ((slot - (count - 1) / 2) * spacing);
      rig.root.position.set(xPos, envKey === 'bus_stop' || envKey === 'city_road' ? 0.14 : 0, 0);
      rig.root.rotation.y = count > 1 ? (xPos < 0 ? 0.24 : -0.24) : 0;

      const isSpeaking = (ch.id === speakerId);
      const bounce = isSpeaking ? Math.abs(Math.sin(t * 10)) * 0.08 : Math.sin(t * 2.4 + slot) * 0.02;
      rig.bodyPivot.position.y = bounce;

      // Pose animation
      const pose = rig.pose;
      if (pose === 'wave') {
        rig.rightArm.rotation.z = -2.2 + Math.sin(t * 9) * 0.35;
      } else if (pose === 'point') {
        rig.rightArm.rotation.x = -1.25; rig.rightArm.rotation.z = -0.15;
      } else if (pose === 'walk') {
        const sw = Math.sin(t * 7) * 0.45;
        rig.leftLeg.rotation.x = sw; rig.rightLeg.rotation.x = -sw;
        rig.leftArm.rotation.x = -sw * 0.65; rig.rightArm.rotation.x = sw * 0.65;
      } else if (pose === 'shocked_jump') {
        rig.bodyPivot.position.y += Math.abs(Math.sin(t * 9)) * 0.22;
        rig.leftArm.rotation.z = 2.0; rig.rightArm.rotation.z = -2.0;
      } else {
        rig.leftArm.rotation.z = 0.18 + (isSpeaking ? Math.sin(t * 7) * 0.22 : 0.04 * Math.sin(t * 2.5));
        rig.rightArm.rotation.z = -0.18 - (isSpeaking ? Math.sin(t * 7) * 0.22 : 0.04 * Math.sin(t * 2.5));
      }

      if (rig.tailGroup) {
        rig.tailGroup.rotation.z = Math.sin(t * (isSpeaking ? 7 : 3.5)) * 0.35;
      }

      const blink = ((t + slot * 1.1) % 3.8) > 3.66;
      rig.lEye.scale.y = blink ? 0.12 : 1.0;
      rig.rEye.scale.y = blink ? 0.12 : 1.0;
      rig.mouth.scale.y = isSpeaking ? (0.3 + mouth * 1.25) : 0.28;
    });

    renderer.render(scene, camera);
    ctx.clearRect(0, 0, W, H);
    ctx.drawImage(renderer.domElement, 0, 0, W, H);
  } else {
    // Graceful fallback backdrop if WebGL/CDN unavailable offline
    const g = ctx.createLinearGradient(0, 0, 0, H);
    g.addColorStop(0, '#0F172A'); g.addColorStop(1, '#1E293B');
    ctx.fillStyle = g; ctx.fillRect(0, 0, W, H);
    ctx.fillStyle = '#E2E8F0'; ctx.font = 'bold 28px sans-serif'; ctx.textAlign = 'center';
    ctx.fillText('Loading 3D WebGL Engine...', W / 2, H / 2);
  }

  if (idx === 0) drawWrappedTitle(ctx, PROJECT_TITLE, W, H);
  drawKaraokeSubtitles(ctx, W, H, subtitle, p);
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
    const mouth = Math.abs(Math.sin(t * 9.5)) * 0.85;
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
}
