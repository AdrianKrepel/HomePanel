package pl.homepanel.app.remote

object RemoteWebHtml {
    const val PAGE: String = """<!DOCTYPE html>
<html lang="pl">
<head>
<meta charset="UTF-8">
<meta name="viewport" content="width=device-width, initial-scale=1.0">
<title>HomePanel — Panel Zdalny WWW</title>
<style>
  *{box-sizing:border-box;margin:0;padding:0;font-family:-apple-system,BlinkMacSystemFont,"Segoe UI",Roboto,sans-serif}
  body{background:#06070a;color:#f5f6f8;min-height:100vh;background-image:radial-gradient(circle at 20% 10%,rgba(233,130,37,.22),transparent 42%),radial-gradient(circle at 80% 80%,rgba(88,81,219,.24),transparent 44%)}
  header{display:flex;flex-wrap:wrap;align-items:center;justify-content:space-between;gap:12px;padding:14px 20px;background:rgba(12,13,18,.9);border-bottom:1px solid rgba(255,255,255,.1);position:sticky;top:0;z-index:10;backdrop-filter:blur(12px)}
  .brand{display:flex;align-items:center;gap:10px;font-weight:600;font-size:17px}
  .dot{width:9px;height:9px;border-radius:50%;background:#39c682}
  .tabs{display:flex;gap:6px;flex-wrap:wrap}
  .btn{border:1px solid rgba(255,255,255,.14);background:rgba(36,39,48,.85);color:#fff;padding:8px 14px;border-radius:12px;cursor:pointer;font-size:13px;transition:.15s}
  .btn:hover{border-color:#f5a623}
  .btn.active{background:#f5a623;color:#111;border-color:#f5a623;font-weight:600}
  .btn.sos{background:linear-gradient(90deg,#d95829,#ed6634);border:none;font-weight:700}
  .btn.violet{background:linear-gradient(135deg,#565ce0,#8362f7);border:none}
  .btn.green{background:#39c682;color:#0b140f;border:none;font-weight:600}
  main{max-width:1280px;margin:0 auto;padding:18px;display:grid;gap:16px}
  .card{background:rgba(30,33,40,.78);border:1px solid rgba(255,255,255,.12);border-radius:18px;padding:16px;backdrop-filter:blur(14px)}
  .grid3{display:grid;grid-template-columns:repeat(auto-fit,minmax(260px,1fr));gap:14px}
  .grid2{display:grid;grid-template-columns:repeat(auto-fit,minmax(220px,1fr));gap:10px}
  .title{font-size:14px;color:#a7abb5;margin-bottom:10px;display:flex;justify-content:space-between;align-items:center}
  .big{font-size:34px;font-weight:700}
  .row{display:flex;align-items:center;justify-content:space-between;gap:10px}
  .amber-card{background:linear-gradient(135deg,#f7c95a,#dc8519);color:#fff;border:1px solid rgba(255,255,255,.28)}
  .amber-card .title{color:rgba(255,255,255,.9)}
  input[type=range]{width:100%;accent-color:#f5a623}
  input[type=password],input[type=text]{width:100%;padding:11px 14px;border-radius:12px;border:1px solid rgba(255,255,255,.18);background:#171920;color:#fff;font-size:16px;outline:none}
  .screen-wrap{position:relative;display:inline-block;max-width:100%;border-radius:16px;overflow:hidden;border:2px solid rgba(255,255,255,.18);background:#000}
  .screen-wrap img{display:block;max-width:100%;height:auto;cursor:crosshair}
  .tap-ripple{position:absolute;width:28px;height:28px;border-radius:50%;border:2px solid #f5a623;background:rgba(245,166,35,.35);transform:translate(-50%,-50%);pointer-events:none;animation:pop .45s ease-out forwards}
  @keyframes pop{from{opacity:1;transform:translate(-50%,-50%) scale(.4)}to{opacity:0;transform:translate(-50%,-50%) scale(1.7)}}
  #login{position:fixed;inset:0;background:rgba(5,6,9,.92);display:flex;align-items:center;justify-content:center;z-index:50;padding:18px}
  .login-box{width:100%;max-width:340px;text-align:center;display:grid;gap:12px}
  .hidden{display:none!important}
  #toast{position:fixed;bottom:18px;left:50%;transform:translateX(-50%);background:#1f232c;border:1px solid #f5a623;padding:10px 18px;border-radius:14px;font-size:13px;z-index:60}
  .badge{padding:3px 9px;border-radius:8px;font-size:11px;font-weight:600;background:#d95829;color:#fff}
  .badge.ok{background:#39c682;color:#08160f}
  .nav-remote{display:flex;gap:8px;flex-wrap:wrap;margin-top:10px}
</style>
</head>
<body>
<div id="login" class="hidden">
  <div class="card login-box">
    <div style="font-size:22px;font-weight:700">HomePanel WWW</div>
    <div style="font-size:13px;color:#a7abb5">Wpisz kod PIN administratora, aby uzyskać zdalny dostęp</div>
    <input id="pin-input" type="password" inputmode="numeric" placeholder="Kod PIN (domyślnie 1234)">
    <div id="pin-err" style="color:#ef4e4e;font-size:12px" class="hidden">Nieprawidłowy kod PIN</div>
    <button class="btn active" onclick="doLogin()">Odblokuj panel</button>
  </div>
</div>

<header>
  <div class="brand">
    <span class="dot"></span>
    <span>HomePanel — Zdalny dostęp</span>
    <span id="alarm-pill" class="badge ok">Rozbrojony</span>
  </div>
  <div class="tabs">
    <button class="btn active" id="tab-control" onclick="switchView('control')">Panel sterowania</button>
    <button class="btn" id="tab-screen" onclick="switchView('screen')">Ekran tabletu na żywo</button>
    <button class="btn" onclick="sendAction({type:'wake'})">Wybudź ekran</button>
    <button class="btn" onclick="sendAction({type:'dim'})">Wygaszacz</button>
    <button class="btn sos" onclick="triggerSos()">SOS</button>
  </div>
</header>

<main id="view-control"></main>

<main id="view-screen" class="hidden">
  <div class="card" style="text-align:center">
    <div class="title">
      <span>Podgląd tabletu na żywo — kliknij w dowolne miejsce obrazu, aby wysłać dotyk do aplikacji!</span>
      <span id="screen-status" style="color:#39c682;font-size:12px">Aktywny (odświeżanie ~1s)</span>
    </div>
    <div class="screen-wrap" id="screen-wrap">
      <img id="live-img" alt="Ekran tabletu" onclick="handleScreenClick(event)">
    </div>
    <div class="nav-remote" style="justify-content:center">
      <button class="btn" onclick="sendAction({type:'select_tab',tab:'HOME'})">Pulpit</button>
      <button class="btn" onclick="sendAction({type:'select_tab',tab:'SECURITY'})">Alarm</button>
      <button class="btn" onclick="sendAction({type:'select_tab',tab:'DEVICES'})">Urządzenia</button>
      <button class="btn" onclick="sendAction({type:'select_tab',tab:'SCENES'})">Sceny</button>
      <button class="btn" onclick="sendAction({type:'select_tab',tab:'MORE'})">Więcej</button>
    </div>
  </div>
</main>

<div id="toast" class="hidden"></div>

<script>
let pin = sessionStorage.getItem('hp_pin') || '';
let currentView = 'control';
let requirePin = true;
let screenTimer = null;
let stateTimer = null;

function toast(msg){
  const t = document.getElementById('toast');
  t.textContent = msg; t.classList.remove('hidden');
  clearTimeout(window._tt);
  window._tt = setTimeout(()=>t.classList.add('hidden'), 2600);
}

function hdr(){ return {'Content-Type':'application/json','X-Panel-Pin':pin}; }

async function init(){
  const info = await fetch('/api/info').then(r=>r.json()).catch(()=>({requirePin:true}));
  requirePin = info.requirePin;
  if(requirePin && !pin){
    document.getElementById('login').classList.remove('hidden');
    return;
  }
  const ok = await refreshState();
  if(ok){
    startLoops();
  } else if(requirePin){
    document.getElementById('login').classList.remove('hidden');
  }
}

async function doLogin(){
  const val = document.getElementById('pin-input').value.trim();
  const r = await fetch('/api/auth',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({pin:val})});
  if(r.ok){
    pin = val;
    sessionStorage.setItem('hp_pin', pin);
    document.getElementById('login').classList.add('hidden');
    document.getElementById('pin-err').classList.add('hidden');
    await refreshState();
    startLoops();
  } else {
    document.getElementById('pin-err').classList.remove('hidden');
  }
}

function startLoops(){
  clearInterval(stateTimer);
  stateTimer = setInterval(()=>{ if(currentView==='control') refreshState(); }, 2000);
}

function switchView(v){
  currentView = v;
  document.getElementById('view-control').classList.toggle('hidden', v!=='control');
  document.getElementById('view-screen').classList.toggle('hidden', v!=='screen');
  document.getElementById('tab-control').classList.toggle('active', v==='control');
  document.getElementById('tab-screen').classList.toggle('active', v==='screen');
  clearInterval(screenTimer);
  if(v==='screen'){
    refreshScreen();
    screenTimer = setInterval(refreshScreen, 1000);
  } else {
    refreshState();
  }
}

function refreshScreen(){
  const img = document.getElementById('live-img');
  const qs = encodeURIComponent(pin);
  img.src = '/api/screen.jpg?pin='+qs+'&t='+Date.now();
  img.onerror = ()=>{ document.getElementById('screen-status').textContent='Brak podglądu (sprawdź PIN lub czy ekran jest włączony)'; };
  img.onload = ()=>{ document.getElementById('screen-status').textContent='Połączono • kliknij w obraz'; };
}

async function handleScreenClick(ev){
  const img = ev.currentTarget;
  const rect = img.getBoundingClientRect();
  const x = Math.max(0, Math.min(1, (ev.clientX - rect.left) / rect.width));
  const y = Math.max(0, Math.min(1, (ev.clientY - rect.top) / rect.height));
  const rip = document.createElement('div');
  rip.className = 'tap-ripple';
  rip.style.left = (ev.clientX - rect.left)+'px';
  rip.style.top = (ev.clientY - rect.top)+'px';
  document.getElementById('screen-wrap').appendChild(rip);
  setTimeout(()=>rip.remove(), 460);
  const r = await fetch('/api/tap',{method:'POST',headers:hdr(),body:JSON.stringify({x,y})});
  if(r.ok){
    setTimeout(refreshScreen, 260);
  }
}

async function sendAction(payload){
  const r = await fetch('/api/action',{method:'POST',headers:hdr(),body:JSON.stringify(payload)});
  if(r.status===401){ document.getElementById('login').classList.remove('hidden'); return; }
  const data = await r.json().catch(()=>({}));
  if(data.message) toast(data.message);
  await refreshState();
  if(currentView==='screen') setTimeout(refreshScreen, 250);
}

function triggerSos(){
  if(confirm('Na pewno uruchomić ALARM SOS na tablecie?')){
    sendAction({type:'sos'});
  }
}

function disarmPrompt(){
  const p = prompt('Podaj kod PIN, aby rozbroić alarm:', pin);
  if(p !== null) sendAction({type:'disarm', pin:p});
}

async function refreshState(){
  const r = await fetch('/api/state',{headers:hdr()});
  if(r.status===401) return false;
  if(!r.ok) return false;
  const s = await r.json();
  const pill = document.getElementById('alarm-pill');
  pill.textContent = s.alarmStateLabel;
  pill.className = 'badge ' + (s.alarmState==='DISARMED' ? 'ok' : '');
  renderControl(s);
  return true;
}

function esc(v){ return String(v||'').replace(/[<>&"]/g, c=>({'<':'&lt;','>':'&gt;','&':'&amp;','"':'&quot;'}[c])); }

function renderControl(s){
  const root = document.getElementById('view-control');
  const lights = s.entities.filter(e=>e.domain==='LIGHT');
  const switches = s.entities.filter(e=>e.domain==='SWITCH');
  const covers = s.entities.filter(e=>e.domain==='COVER');
  const climates = s.entities.filter(e=>e.domain==='CLIMATE');
  const scenes = s.entities.filter(e=>e.domain==='SCENE');

  root.innerHTML = `
  <div class="grid3">
    <div class="card">
      <div class="title"><span>Zegar i pogoda</span><span>${esc(s.connectionStatus)}</span></div>
      <div class="big">${esc(s.time)}</div>
      <div style="color:#a7abb5;font-size:13px;margin-top:4px">${esc(s.weatherDescription)} • ${Number(s.weatherTemp).toFixed(1)}°C</div>
      <div class="nav-remote">
        <button class="btn" onclick="sendAction({type:'all_lights_off'})">Zgaś światła</button>
        <button class="btn" onclick="sendAction({type:'close_covers'})">Zamknij rolety</button>
        <button class="btn" onclick="sendAction({type:'open_covers'})">Otwórz rolety</button>
      </div>
    </div>

    <div class="card amber-card">
      <div class="title"><span>Tryb Domu i Alarm</span><span>${esc(s.alarmStateLabel)}</span></div>
      <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:8px">
        <button class="btn ${s.homeMode==='HOME'?'active':''}" onclick="sendAction({type:'set_mode',mode:'HOME'})">W domu</button>
        <button class="btn ${s.homeMode==='NIGHT'?'active':''}" onclick="sendAction({type:'set_mode',mode:'NIGHT'})">Noc</button>
        <button class="btn ${s.homeMode==='AWAY'?'active':''}" onclick="sendAction({type:'set_mode',mode:'AWAY'})">Poza domem (Alarm)</button>
        ${s.alarmState!=='DISARMED' ? `<button class="btn green" onclick="disarmPrompt()">Rozbrój (PIN)</button>` : ''}
      </div>
    </div>

    <div class="card">
      <div class="title"><span>Tryby własne (2×2)</span></div>
      <div class="grid2">
        ${s.customModes.map(m=>`<button class="btn ${m.isActive?'violet':''}" onclick="sendAction({type:'toggle_custom_mode',id:'${esc(m.id)}'})">${esc(m.title)}</button>`).join('')}
      </div>
    </div>
  </div>

  <div class="grid3">
    <div class="card">
      <div class="title"><span>Oświetlenie (${lights.length})</span></div>
      <div style="display:grid;gap:10px">
        ${lights.map(l=>`
          <div>
            <div class="row" style="margin-bottom:4px">
              <span style="font-size:13px">${esc(l.name)} (${l.brightnessPercent}%)</span>
              <button class="btn ${l.isOn?'active':''}" onclick="sendAction({type:'toggle_entity',id:'${esc(l.id)}'})">${l.isOn?'WŁ':'WYŁ'}</button>
            </div>
            <input type="range" min="0" max="100" value="${l.brightnessPercent}" onchange="sendAction({type:'set_brightness',id:'${esc(l.id)}',value:Number(this.value)})">
          </div>`).join('') || '<div style="color:#888;font-size:12px">Brak widocznych świateł</div>'}
      </div>
    </div>

    <div class="card">
      <div class="title"><span>Ogrzewanie i Rolety</span></div>
      <div style="display:grid;gap:10px">
        ${climates.map(c=>`
          <div class="row">
            <div style="font-size:13px">${esc(c.name)}<br><span style="color:#8d93a1;font-size:11px">Pokój: ${Number(c.currentTemp||c.targetTemp||21).toFixed(1)}°C</span></div>
            <div class="row" style="gap:6px">
              <button class="btn" onclick="sendAction({type:'set_temp',id:'${esc(c.id)}',value:${(Number(c.targetTemp||21)-0.5).toFixed(1)}})">−</button>
              <strong style="min-width:50px;text-align:center">${Number(c.targetTemp||21).toFixed(1)}°C</strong>
              <button class="btn active" onclick="sendAction({type:'set_temp',id:'${esc(c.id)}',value:${(Number(c.targetTemp||21)+0.5).toFixed(1)}})">+</button>
            </div>
          </div>`).join('')}
        ${covers.map(c=>`
          <div class="row">
            <span style="font-size:13px">${esc(c.name)} (${c.currentPosition??0}%)</span>
            <button class="btn ${c.isOn?'active':''}" onclick="sendAction({type:'toggle_entity',id:'${esc(c.id)}'})">${c.isOn?'Zamknij':'Otwórz'}</button>
          </div>`).join('')}
      </div>
    </div>

    <div class="card">
      <div class="title"><span>Przełączniki i Sceny</span></div>
      <div style="display:grid;gap:8px">
        ${switches.map(sw=>`
          <div class="row">
            <span style="font-size:13px">${esc(sw.name)}</span>
            <button class="btn ${sw.isOn?'green':''}" onclick="sendAction({type:'toggle_entity',id:'${esc(sw.id)}'})">${sw.isOn?'WŁ':'WYŁ'}</button>
          </div>`).join('')}
        <div style="height:1px;background:rgba(255,255,255,.1);margin:4px 0"></div>
        <div style="display:flex;flex-wrap:wrap;gap:6px">
          ${scenes.map(sc=>`<button class="btn" onclick="sendAction({type:'activate_scene',id:'${esc(sc.id)}'})">${esc(sc.name)}</button>`).join('')}
        </div>
      </div>
    </div>
  </div>

  <div class="card">
    <div class="title"><span>Automatyzacje panelu</span></div>
    <div class="grid2">
      ${s.automations.map(a=>`
        <div class="row" style="background:rgba(255,255,255,.04);padding:10px;border-radius:12px">
          <div style="min-width:0"><div style="font-size:13px;font-weight:500">${esc(a.name)}</div><div style="font-size:11px;color:#8d93a1">${esc(a.trigger)}</div></div>
          <div style="display:flex;gap:6px">
            <button class="btn" onclick="sendAction({type:'run_automation',id:'${esc(a.id)}'})">▶</button>
            <button class="btn ${a.enabled?'active':''}" onclick="sendAction({type:'toggle_automation',id:'${esc(a.id)}'})">${a.enabled?'WŁ':'WYŁ'}</button>
          </div>
        </div>`).join('')}
    </div>
  </div>`;
}

init();
</script>
</body>
</html>"""
}
