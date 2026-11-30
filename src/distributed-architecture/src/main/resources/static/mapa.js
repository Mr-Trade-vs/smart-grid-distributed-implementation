// MVC – View de la Estación del Operador. Carga inicial por REST y luego Observer remoto por STOMP.
const COLORES = { NORMAL: '#12b76a', SIN_SERVICIO: '#d92d20', FRAUDE: '#7a5af8', SOBRECARGA: '#f79009', BAJA_TENSION: '#eaaa08' };
const marcadores = {};
let token = null;
let mapa = null;

document.getElementById('entrar').addEventListener('click', login);

async function login() {
  const r = await fetch('/api/auth/login', {
    method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ usuario: val('usuario'), clave: val('clave') })
  });
  const body = await r.json();
  if (!r.ok) { document.getElementById('errorLogin').textContent = body.error || 'Error'; return; }
  token = body.token;
  document.getElementById('quien').textContent = body.usuario + ' (' + body.circuitos.join(', ') + ')';
  document.getElementById('login').hidden = true;
  document.getElementById('app').hidden = false;
  iniciarMapa();
  await cargarEstado();
  conectar();
}

function val(id) { return document.getElementById(id).value; }

function iniciarMapa() {
  mapa = L.map('mapa').setView([3.43, -76.52], 12);
  L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
    maxZoom: 18, attribution: '&copy; OpenStreetMap'
  }).addTo(mapa);
}

async function cargarEstado() {
  const r = await fetch('/api/mapa/estado', { headers: { Authorization: 'Bearer ' + token } });
  const lista = await r.json();
  lista.forEach(pintar);
  const puntos = lista.filter(e => e.lat).map(e => [e.lat, e.lon]);
  if (puntos.length) mapa.fitBounds(puntos, { padding: [20, 20] });
}

function pintar(e) {
  if (!e.lat) return;
  const color = COLORES[e.estado] || '#667085';
  let m = marcadores[e.transformerId];
  if (!m) {
    m = L.circleMarker([e.lat, e.lon], { radius: 7, weight: 1, color: '#fff', fillOpacity: 0.9 }).addTo(mapa);
    marcadores[e.transformerId] = m;
  }
  m.setStyle({ fillColor: color });
  m.bindTooltip(`${e.transformerId} · ${e.circuitId}<br>${e.estado}${e.meterId ? ' · ' + e.meterId : ''}`);
}

function conectar() {
  const proto = location.protocol === 'https:' ? 'wss' : 'ws';
  const cliente = new StompJs.Client({
    brokerURL: `${proto}://${location.host}/ws`,
    connectHeaders: { Authorization: 'Bearer ' + token },
    reconnectDelay: 3000,
    onConnect: () => {
      estado('conectado');
      cliente.subscribe('/user/queue/mapa', msg => {
        const cambios = JSON.parse(msg.body);
        cambios.forEach(c => { pintar(c); registrar(c); });
      });
      cliente.subscribe('/user/queue/flujo', msg => mostrarFlujo(JSON.parse(msg.body)));
    },
    onWebSocketClose: () => estado('reconectando…'),
    onStompError: f => estado('error: ' + (f.headers.message || ''))
  });
  cliente.activate();
}

function estado(t) { document.getElementById('estadoConexion').textContent = t; }

const flujos = {};
function mostrarFlujo(lista) {
  lista.forEach(f => flujos[f.circuitId] = f);
  document.getElementById('flujos').innerHTML = Object.values(flujos).sort((a, b) => a.circuitId.localeCompare(b.circuitId))
    .map(f => `<div class="flujo"><b>${f.circuitId}</b><span>${f.lecturasPorSegundo.toFixed(0)} lect/s · ${f.potenciaKw.toFixed(2)} kW prom.</span></div>`)
    .join('');
}

function registrar(c) {
  const lat = c.emitidoEnMs ? (Date.now() - c.emitidoEnMs) : null;
  const div = document.createElement('div');
  div.className = 'alerta';
  div.innerHTML = `<span class="chip" style="background:${COLORES[c.estado] || '#667085'}">${c.estado}</span>
    ${c.transformerId} · ${c.circuitId} ${c.meterId ? '· ' + c.meterId : ''}
    ${lat !== null ? `<br><small>notificado en ${lat} ms</small>` : ''}`;
  const cont = document.getElementById('cambios');
  cont.prepend(div);
  while (cont.children.length > 60) cont.lastChild.remove();
}
