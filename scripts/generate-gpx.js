#!/usr/bin/env node
/**
 * PilgerRadar GPX Generator
 *
 * Wandelt die kuratierten Wegpunkt-Listen aus pilgerradar.html in GPX-1.1-Dateien.
 * Zwischen aufeinanderfolgenden Wegpunkten werden zusaetzliche Punkte linear
 * interpoliert (Zielabstand ~5 km), damit MapLibre fluessig zeichnet und
 * Open-Elevation-Sampling alle 500 m sinnvoll funktioniert.
 *
 * Lauf: node scripts/generate-gpx.js
 */

const fs = require('fs');
const path = require('path');

const OUT_DIR = path.join(__dirname, '..', 'app', 'src', 'main', 'assets', 'gpx');
const TARGET_SEGMENT_KM = 5.0;

const ROUTES = {
  frances: {
    name: 'Camino Frances',
    description: 'Saint-Jean-Pied-de-Port -> Santiago de Compostela',
    waypoints: [
      [43.163,-1.237],[43.009,-1.319],[42.929,-1.502],[42.812,-1.643],
      [42.672,-1.812],[42.671,-2.033],[42.569,-2.190],[42.466,-2.448],
      [42.416,-2.731],[42.441,-2.954],[42.418,-3.190],[42.341,-3.704],
      [42.339,-3.938],[42.288,-4.139],[42.266,-4.406],[42.337,-4.602],
      [42.371,-4.999],[42.500,-5.418],[42.598,-5.567],[42.460,-5.881],
      [42.456,-6.054],[42.486,-6.339],[42.547,-6.595],[42.605,-6.812],
      [42.708,-7.043],[42.755,-7.232],[42.778,-7.413],[42.808,-7.617],
      [42.873,-7.866],[42.913,-8.013],[42.929,-8.161],[42.907,-8.350],
      [42.880,-8.545]
    ]
  },
  portugues: {
    name: 'Camino Portugues',
    description: 'Porto -> Santiago de Compostela',
    waypoints: [
      [41.149,-8.611],[41.319,-8.621],[41.539,-8.617],[41.768,-8.583],
      [41.926,-8.605],[42.025,-8.642],[42.046,-8.643],[42.165,-8.621],
      [42.283,-8.612],[42.434,-8.645],[42.602,-8.642],[42.738,-8.660],
      [42.880,-8.545]
    ]
  },
  norte: {
    name: 'Camino del Norte',
    description: 'Irun -> Santiago de Compostela',
    waypoints: [
      [43.339,-1.789],[43.318,-1.985],[43.288,-2.169],[43.299,-2.355],
      [43.270,-2.503],[43.317,-2.682],[43.263,-2.935],[43.321,-3.020],
      [43.383,-3.219],[43.412,-3.408],[43.462,-3.806],[43.394,-4.107],
      [43.388,-4.290],[43.391,-4.397],[43.421,-4.751],[43.463,-5.058],
      [43.488,-5.435],[43.545,-5.661],[43.555,-5.924],[43.553,-6.243],
      [43.554,-6.420],[43.547,-6.535],[43.541,-6.722],[43.535,-7.040],
      [43.428,-7.363],[43.300,-7.682],[43.244,-7.860],[43.040,-8.026],
      [42.929,-8.161],[42.880,-8.545]
    ]
  },
  primitivo: {
    name: 'Camino Primitivo',
    description: 'Oviedo -> Santiago de Compostela',
    waypoints: [
      [43.362,-5.844],[43.388,-6.071],[43.412,-6.286],[43.337,-6.413],
      [43.272,-6.583],[43.231,-6.731],[43.203,-6.881],[43.119,-7.067],
      [43.077,-7.249],[43.012,-7.555],[42.945,-7.728],[42.913,-8.013],
      [42.929,-8.161],[42.907,-8.350],[42.880,-8.545]
    ]
  },
  plata: {
    name: 'Via de la Plata',
    description: 'Sevilla -> Santiago de Compostela',
    waypoints: [
      [37.389,-5.984],[37.690,-5.994],[37.870,-6.075],[38.421,-6.418],
      [38.916,-6.343],[39.476,-6.371],[40.029,-6.088],[40.385,-5.764],
      [40.965,-5.664],[41.504,-5.745],[42.003,-5.674],[42.456,-6.054],
      [42.547,-6.595],[42.708,-7.043],[42.778,-7.413],[42.880,-8.545]
    ]
  },
  ingles: {
    name: 'Camino Ingles',
    description: 'Ferrol -> Santiago de Compostela',
    waypoints: [
      [43.484,-8.236],[43.490,-8.156],[43.408,-8.171],[43.279,-8.213],
      [43.139,-8.291],[42.994,-8.443],[42.880,-8.545]
    ]
  },
  fisterra: {
    name: 'Weg nach Fisterra',
    description: 'Santiago de Compostela -> Cabo Fisterra',
    waypoints: [
      [42.880,-8.545],[42.907,-8.738],[42.940,-9.025],[42.950,-9.187],
      [42.944,-9.193],[42.905,-9.265]
    ]
  }
};

function haversineKm(a, b) {
  const R = 6371;
  const dLat = (b[0] - a[0]) * Math.PI / 180;
  const dLng = (b[1] - a[1]) * Math.PI / 180;
  const lat1 = a[0] * Math.PI / 180;
  const lat2 = b[0] * Math.PI / 180;
  const x = Math.sin(dLat / 2) ** 2 +
            Math.sin(dLng / 2) ** 2 * Math.cos(lat1) * Math.cos(lat2);
  return 2 * R * Math.asin(Math.sqrt(x));
}

function densify(waypoints, targetKm) {
  const out = [];
  for (let i = 0; i < waypoints.length - 1; i++) {
    const a = waypoints[i];
    const b = waypoints[i + 1];
    const segmentKm = haversineKm(a, b);
    const steps = Math.max(1, Math.ceil(segmentKm / targetKm));
    for (let s = 0; s < steps; s++) {
      const t = s / steps;
      out.push([
        a[0] + (b[0] - a[0]) * t,
        a[1] + (b[1] - a[1]) * t
      ]);
    }
  }
  out.push(waypoints[waypoints.length - 1]);
  return out;
}

function totalKm(points) {
  let sum = 0;
  for (let i = 0; i < points.length - 1; i++) sum += haversineKm(points[i], points[i + 1]);
  return sum;
}

function buildGpx(routeId, route, points) {
  const trkpts = points
    .map(([lat, lng]) => `      <trkpt lat="${lat.toFixed(6)}" lon="${lng.toFixed(6)}"/>`)
    .join('\n');
  return `<?xml version="1.0" encoding="UTF-8"?>
<gpx version="1.1"
     creator="PilgerRadar"
     xmlns="http://www.topografix.com/GPX/1/1"
     xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance"
     xsi:schemaLocation="http://www.topografix.com/GPX/1/1 http://www.topografix.com/GPX/1/1/gpx.xsd">
  <metadata>
    <name>${route.name}</name>
    <desc>${route.description}</desc>
  </metadata>
  <trk>
    <name>${route.name}</name>
    <trkseg>
${trkpts}
    </trkseg>
  </trk>
</gpx>
`;
}

if (!fs.existsSync(OUT_DIR)) fs.mkdirSync(OUT_DIR, { recursive: true });

let total = 0;
for (const [id, route] of Object.entries(ROUTES)) {
  const dense = densify(route.waypoints, TARGET_SEGMENT_KM);
  const gpx = buildGpx(id, route, dense);
  const file = path.join(OUT_DIR, `${id}.gpx`);
  fs.writeFileSync(file, gpx, 'utf8');
  const km = totalKm(dense).toFixed(1);
  console.log(`${id.padEnd(10)} ${dense.length.toString().padStart(4)} pts  ${km.padStart(6)} km  -> ${file}`);
  total += dense.length;
}
console.log(`\nWrote ${total} waypoints across ${Object.keys(ROUTES).length} GPX files.`);
