"""Generate the 6 Balise mockup artboards with a shared head, nav and tokens."""
from pathlib import Path

OUT = Path(__file__).parent / "mockups"
INK, MUTED, GROUND = "#0F1B2A", "#51606F", "#EAF1F7"
CARD = "background: #fff; border-radius: 20px; box-shadow: 0 6px 18px rgba(16,42,74,0.08), 0 1px 3px rgba(16,42,74,0.08)"
NUM = "font-family: 'Barlow Condensed', sans-serif; font-weight: 800"
CAP = f"font-size: 12px; font-weight: 700; letter-spacing: 1.2px; color: {MUTED}"


def icon(name, size=22, color=None, fill=1):
    c = f" color: {color};" if color else ""
    return f'<span class="i" aria-hidden="true" style="font-size: {size}px;{c} font-variation-settings: \'FILL\' {fill}, \'wght\' 500, \'opsz\' 24">{name}</span>'


def bubble(name, bg=GROUND, color=INK, size=36, isize=20):
    return (f'<span style="width: {size}px; height: {size}px; border-radius: 50%; background: {bg}; display: flex; '
            f'align-items: center; justify-content: center; flex-shrink: 0">{icon(name, isize, color)}</span>')


def tile(ic, value, label):
    return (f'<div style="{CARD}; padding: 12px; display: flex; flex-direction: column; gap: 6px">{bubble(ic, size=32, isize=18)}'
            f'<span style="{NUM}; font-size: 26px; line-height: 1">{value}</span><span style="font-size: 12px; color: {MUTED}">{label}</span></div>')


NAV_ITEMS = [("Main", "LIVE", "radio_button_checked"), ("Day", "DAY", "calendar_month"), ("Air", "AIR", "flight_takeoff"),
             ("Snow", "SNOW", "ac_unit"), ("Crew", "CREW", "group")]


def nav(active):
    out = []
    for f, label, ic in NAV_ITEMS:
        on = f == active
        pill = "#DCE8F5" if on else "transparent"
        col = INK if on else MUTED
        cur = ' aria-current="page"' if on else ""
        out.append(f'<a href="{f}.dc.html"{cur} style="display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 2px; text-decoration: none; color: {col}">'
                   f'<span style="width: 56px; height: 30px; border-radius: 15px; background: {pill}; display: flex; align-items: center; justify-content: center">{icon(ic, 22, col, 1 if on else 0)}</span>'
                   f'<span style="font-size: 11px; font-weight: {800 if on else 600}; letter-spacing: 0.5px">{label}</span></a>')
    return (f'<nav aria-label="Main" style="position: absolute; left: 12px; right: 12px; bottom: 12px; height: 68px; {CARD}; border-radius: 24px; '
            f'display: grid; grid-template-columns: repeat(5, minmax(0, 1fr))">' + "".join(out) + "</nav>")


def page(fname, title, body, script, active, props='{"$preview":{"width":390,"height":844}}', height=844, show_nav=True):
    html = f"""<!doctype html>
<html lang="en">
<head>
<meta charset="utf-8">
<title>{title}</title>
<script src="./support.js"></script>
</head>
<body>
<x-dc>
<helmet>
<link rel="preconnect" href="https://fonts.googleapis.com">
<link href="https://fonts.googleapis.com/css2?family=Barlow+Condensed:wght@600;700;800&amp;family=Manrope:wght@400;500;600;700;800&amp;display=swap" rel="stylesheet">
<link href="https://fonts.googleapis.com/css2?family=Material+Symbols+Rounded:opsz,wght,FILL,GRAD@20..48,400..600,0..1,0&amp;display=block" rel="stylesheet">
<style>
body{{margin:0}}
a{{color:{INK}}}a:hover{{color:#000}}
.i{{font-family:'Material Symbols Rounded';font-style:normal;line-height:1;letter-spacing:normal;text-transform:none;display:inline-block;white-space:nowrap;font-feature-settings:'liga'}}
@keyframes pulse{{from{{transform:scale(1);opacity:.7}}to{{transform:scale(2.8);opacity:0}}}}
@keyframes rise{{from{{opacity:0;transform:translateY(10px)}}to{{opacity:1;transform:none}}}}
@keyframes grow{{from{{transform:scaleX(0)}}to{{transform:scaleX(1)}}}}
@keyframes draw{{from{{stroke-dashoffset:1200}}to{{stroke-dashoffset:0}}}}
@keyframes growy{{from{{transform:scaleY(0)}}to{{transform:scaleY(1)}}}}
@media (prefers-reduced-motion: reduce){{*{{animation:none!important}}}}
@keyframes fall{{from{{transform:translateY(-30px)}}to{{transform:translateY(260px)}}}}
button,a{{transition:transform .12s ease,box-shadow .12s ease,background .2s ease;-webkit-tap-highlight-color:transparent;cursor:pointer}}
button:active,a:active{{transform:scale(.97)}}
.col>*{{animation:rise .45s ease both}}.col>*:nth-child(2){{animation-delay:.05s}}.col>*:nth-child(3){{animation-delay:.1s}}.col>*:nth-child(4){{animation-delay:.15s}}.col>*:nth-child(5){{animation-delay:.2s}}.col>*:nth-child(n+6){{animation-delay:.25s}}
</style>
</helmet>
<div style="width: 390px; height: {height}px; position: relative; overflow: hidden; background: {GROUND}; color: {INK}; font-family: Manrope, sans-serif; box-sizing: border-box">
<div class="col" style="padding: 20px 16px 0 16px; display: flex; flex-direction: column; gap: 14px">
{body}
</div>
{nav(active) if show_nav else ''}
</div>
</x-dc>
<script type="text/x-dc" data-dc-script data-props='{props}'>
{script}
</script>
</body>
</html>
"""
    while '{{{' in html or '}}}' in html:  # collapse over-escaped holes from plain strings nested in f-strings
        html = html.replace('{{{', '{{').replace('}}}', '}}')
    (OUT / fname).write_text(html)


def seg(list_name, label):
    return (f'<div role="group" aria-label="{label}" style="display: flex; gap: 4px; padding: 4px; background: #fff; border-radius: 16px; box-shadow: 0 1px 3px rgba(16,42,74,0.08)">'
            f'<sc-for list="{{{{{list_name}}}}}" as="s" hint-placeholder-count="3"><button onClick="{{{{s.pick}}}}" aria-pressed="{{{{s.on}}}}" '
            f'style="flex: 1; height: 44px; border: 0; border-radius: 12px; font: 700 14px Manrope, sans-serif; background: {{{{s.bg}}}}; color: {{{{s.fg}}}}; display: flex; align-items: center; justify-content: center; gap: 6px">'
            f'<sc-if value="{{{{s.ic}}}}" hint-placeholder-val="{{{{ false }}}}"><span class="i" aria-hidden="true" style="font-size: 18px">{{{{s.ic}}}}</span></sc-if>{{{{s.label}}}}</button></sc-for></div>')


SEG_JS = """const seg = (labels, key, icons) => labels.map((label, i) => {
      const on = this.state[key] === label;
      return { label, on, ic: icons ? icons[i] : '', bg: on ? '#0F1B2A' : 'transparent', fg: on ? '#fff' : '#0F1B2A', pick: () => this.setState({ [key]: label }) };
    });"""

PISTE_JS = "const P = { green: '#1E8C45', blue: '#1F5FBF', red: '#D7262E', black: '#111', free: '#8A9096' };"

# ---------- LIVE ----------
live = f"""
<div style="display: flex; justify-content: space-between; align-items: center">
  <div style="display: flex; flex-direction: column; gap: 2px">
    <span style="{NUM}; font-size: 22px; letter-spacing: 3px">BALISE</span>
    <span style="display: flex; align-items: center; gap: 4px; font-size: 13px; color: {MUTED}">{icon('location_on', 16, MUTED)}[RESORT]</span>
  </div>
  <div style="display: flex; align-items: center; gap: 8px">
  <div role="group" aria-label="Sport" style="display: flex; gap: 2px; padding: 3px; border-radius: 16px; background: #fff; box-shadow: 0 1px 3px rgba(16,42,74,0.1)">
    <button onClick="{{{{pickSki}}}}" aria-pressed="{{{{isSki}}}}" style="height: 44px; padding: 0 12px; border: 0; border-radius: 13px; background: {{{{skiBg}}}}; color: {{{{skiFg}}}}; display: flex; align-items: center; gap: 6px; font: 700 13px Manrope, sans-serif">{icon('downhill_skiing', 22)}Ski</button>
    <button onClick="{{{{pickBoard}}}}" aria-pressed="{{{{isBoard}}}}" style="height: 44px; padding: 0 12px; border: 0; border-radius: 13px; background: {{{{boardBg}}}}; color: {{{{boardFg}}}}; display: flex; align-items: center; gap: 6px; font: 700 13px Manrope, sans-serif">{icon('snowboarding', 22)}Board</button>
  </div>
  <a href="Settings.dc.html" aria-label="Settings" style="width: 44px; height: 44px; border-radius: 50%; background: #fff; box-shadow: 0 1px 3px rgba(16,42,74,0.12); display: flex; align-items: center; justify-content: center; text-decoration: none">{icon('settings', 22)}</a>
  </div>
</div>

<div style="position: relative; overflow: hidden; border-radius: 28px; padding: 18px; color: #fff; background: {{{{heroBg}}}}; box-shadow: {{{{heroShadow}}}}; display: flex; flex-direction: column; gap: 10px; transition: background .4s ease">
  <span style="position: absolute; right: 16px; top: 16px; display: flex; align-items: center; gap: 6px; height: 28px; padding: 0 10px; border-radius: 14px; background: rgba(255,255,255,0.16); font-size: 12px; font-weight: 800; letter-spacing: 0.5px">
    <span style="position: relative; width: 8px; height: 8px"><span style="position: absolute; inset: 0; border-radius: 50%; background: #fff"></span><span style="position: absolute; inset: 0; border-radius: 50%; background: #fff; animation: pulse 1.4s ease-out infinite"></span></span>
    {{{{recWord}}}} {{{{clock}}}}
  </span>
  <sc-if value="{{{{onRun}}}}" hint-placeholder-val="{{{{ true }}}}">
    <div style="display: flex; align-items: center; gap: 14px">
      <span style="width: 72px; height: 72px; border-radius: 50%; background: #fff; color: #D7262E; display: flex; align-items: center; justify-content: center; {NUM}; font-size: 46px; flex-shrink: 0">12</span>
      <div style="display: flex; flex-direction: column; gap: 2px">
        <span style="font-size: 12px; font-weight: 700; letter-spacing: 1.2px; opacity: 1">NOW ON RUN 7</span>
        <span style="{NUM}; font-size: 30px; line-height: 1">Piste 12</span>
        <span style="display: flex; align-items: center; gap: 4px; font-size: 13px; opacity: 0.9">{icon('verified', 16, '#fff')}Red piste on the resort map</span>
      </div>
    </div>
  </sc-if>
  <sc-if value="{{{{onLift}}}}" hint-placeholder-val="{{{{ false }}}}">
    <div style="display: flex; align-items: center; gap: 14px">
      <span style="width: 72px; height: 72px; border-radius: 50%; background: rgba(255,255,255,0.14); display: flex; align-items: center; justify-content: center; flex-shrink: 0">{icon('gondola_lift', 40, '#F2C200')}</span>
      <div style="display: flex; flex-direction: column; gap: 2px">
        <span style="font-size: 12px; font-weight: 700; letter-spacing: 1.2px; opacity: 0.85">UP FOR RUN 8</span>
        <span style="{NUM}; font-size: 30px; line-height: 1">Lift 4</span>
        <span style="font-size: 13px; opacity: 0.9">+412 m to go, top in about 5 min</span>
      </div>
    </div>
  </sc-if>
  <div style="display: flex; align-items: flex-end; justify-content: space-between; gap: 10px">
    <div style="display: flex; flex-direction: column">
      <span style="font-size: 12px; font-weight: 700; letter-spacing: 1.2px; opacity: 0.85">SPEED NOW</span>
      <span style="display: flex; align-items: baseline; gap: 6px"><span style="{NUM}; font-size: 104px; line-height: 0.85; font-variant-numeric: tabular-nums">{{{{speed}}}}</span><span style="{NUM}; font-size: 24px; opacity: 0.9">km/h</span></span>
    </div>
    <svg width="110" height="54" viewBox="0 0 110 54" role="img" aria-label="Speed over the last 30 seconds">
      <polyline points="{{{{spark}}}}" fill="none" stroke="rgba(255,255,255,0.85)" stroke-width="3" stroke-linejoin="round" stroke-linecap="round"/>
      <text x="110" y="52" text-anchor="end" font-family="Manrope, sans-serif" font-size="11" font-weight="700" fill="#fff">LAST 30 S</text>
    </svg>
  </div>
</div>

<div style="display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 10px">
  {tile('landscape', '3 840', 'm vertical')}
  {tile('speed', '71', 'km/h top')}
  {tile('flight_takeoff', '4.1 s', 'air today')}
</div>

<div style="{CARD}; padding: 14px; display: flex; flex-direction: column; gap: 4px">
  <div style="display: flex; justify-content: space-between; align-items: center">
    <span style="display: flex; align-items: center; gap: 6px; {CAP}">{icon('terrain', 18, MUTED)}ALTITUDE TODAY</span>
    <span style="font-size: 13px; font-weight: 800">2 340 m now</span>
  </div>
  <div style="position: relative">
    <svg width="326" height="64" viewBox="0 0 326 64" role="img" aria-label="Altitude: up on 7 lifts, down on 6 runs; you are partway down run 7">
      <line x1="0" y1="4" x2="326" y2="4" stroke="#E1E8EF" stroke-dasharray="3 3"/>
      <line x1="0" y1="60" x2="326" y2="60" stroke="#E1E8EF" stroke-dasharray="3 3"/>
      <polygon points="0,64 0,56 22,6 42,56 64,6 84,56 106,6 126,56 148,6 168,56 190,6 210,56 232,6 252,56 276,6 300,28 300,64" fill="#1F5FBF" opacity="0.1"/>
      <polyline points="0,56 22,6 42,56 64,6 84,56 106,6 126,56 148,6 168,56 190,6 210,56 232,6 252,56 276,6 300,28" fill="none" stroke="#1F5FBF" stroke-width="2.5" stroke-linejoin="round" stroke-dasharray="1200" style="animation: draw 1.6s ease-out both"/>
      <circle cx="300" cy="28" r="6" fill="#D7262E" style="transform-origin: 300px 28px; animation: pulse 1.6s ease-out infinite"/>
      <circle cx="300" cy="28" r="6" fill="#D7262E" stroke="#fff" stroke-width="2"/>
    </svg>
    <span style="position: absolute; right: 0; top: 18px; font-size: 11px; font-weight: 800; color: #D7262E">You</span>
  </div>
  <div style="display: flex; justify-content: space-between; font-size: 11px; color: {MUTED}"><span>09:00</span><span>Up = lift, down = run</span><span>12:40</span></div>
</div>

<a href="Air.dc.html" style="{CARD}; display: flex; align-items: center; gap: 12px; min-height: 64px; padding: 0 14px; text-decoration: none">
  {bubble('flight_takeoff', '#FBE3E4', '#D7262E', 40, 22)}
  <span style="flex: 1; display: flex; flex-direction: column"><span style="font-weight: 700; font-size: 15px">Last jump 0.22 s</span><span style="font-size: 13px; color: {MUTED}">About 0.1 m high, Piste 8 at 12:14</span></span>
  {icon('chevron_right', 24, MUTED)}
</a>

<button onPointerDown="{{{{holdStart}}}}" onPointerUp="{{{{holdEnd}}}}" onPointerLeave="{{{{holdEnd}}}}" aria-label="Hold for 1.5 seconds to stop the day" style="position: relative; overflow: hidden; height: 64px; border: 0; border-radius: 20px; background: {INK}; color: #fff; display: flex; align-items: center; justify-content: center; gap: 10px; font: 800 16px Manrope, sans-serif; box-shadow: 0 8px 20px rgba(15,27,42,0.25); touch-action: none">
  <span style="position: absolute; left: 0; top: 0; bottom: 0; width: {{{{holdPct}}}}; background: #D7262E"></span>
  <span style="position: relative; display: flex; align-items: center; gap: 10px">{icon('stop_circle', 26, '#fff')}{{{{holdLabel}}}}</span>
</button>
"""
live_js = """class Component extends DCLogic {
  constructor(props) { super(props); this.state = { sport: 'ski', sec: 13261, speed: 54, hist: [50, 52, 55, 53, 57, 54], hold: 0, stopped: false }; }
  componentDidMount() {
    // demo only: fake live sensor feed so the mockup moves like the app will
    this.tick = setInterval(() => {
      if (this.state.stopped) return;
      const lift = (this.props.phase ?? 'run') === 'lift';
      const base = lift ? 14 : 54;
      const speed = Math.max(0, Math.round(base + (Math.random() - 0.5) * (lift ? 2 : 12)));
      this.setState((s) => ({ sec: s.stopped ? s.sec : s.sec + 1, speed, hist: [...s.hist.slice(-29), speed] }));
    }, 1000);
  }
  componentWillUnmount() { clearInterval(this.tick); clearInterval(this.holdT); }
  renderVals() {
    const lift = (this.props.phase ?? 'run') === 'lift';
    const st = this.state;
    const ski = st.sport === 'ski';
    const h = st.hist, mx = 75;
    const spark = h.map((v, i) => (i * 110 / Math.max(1, h.length - 1)).toFixed(1) + ',' + (40 - v / mx * 36).toFixed(1)).join(' ');
    const p = (n) => String(n).padStart(2, '0');
    return {
      onRun: !lift, onLift: lift, speed: String(lift ? st.speed : st.speed), spark,
      clock: Math.floor(st.sec / 3600) + ':' + p(Math.floor(st.sec / 60) % 60) + ':' + p(st.sec % 60),
      recWord: st.stopped ? 'SAVED' : 'REC', heroBg: st.stopped ? '#17703A' : lift ? '#1B2633' : '#D7262E',
      heroShadow: lift ? '0 12px 28px rgba(15,27,42,0.3)' : '0 12px 28px rgba(215,38,46,0.35)',
      isSki: ski, isBoard: !ski,
      skiBg: ski ? '#0F1B2A' : 'transparent', skiFg: ski ? '#fff' : '#0F1B2A',
      boardBg: ski ? 'transparent' : '#0F1B2A', boardFg: ski ? '#0F1B2A' : '#fff',
      pickSki: () => this.setState({ sport: 'ski' }),
      pickBoard: () => this.setState({ sport: 'board' }),
      holdPct: st.hold + '%',
      holdLabel: st.stopped ? 'Day saved' : st.hold > 0 ? 'Keep holding' : 'Hold to stop the day',
      holdStart: () => {
        if (st.stopped) return;
        clearInterval(this.holdT);
        this.holdT = setInterval(() => {
          const n = Math.min(100, this.state.hold + 7);
          this.setState({ hold: n, stopped: n >= 100 });
          if (n >= 100) clearInterval(this.holdT);
        }, 100);
      },
      holdEnd: () => { clearInterval(this.holdT); if (!this.state.stopped) this.setState({ hold: 0 }); }
    };
  }
}"""

page("Main.dc.html", "Balise — live recording", live, live_js, "Main",
     '{"phase":{"editor":"enum","options":["run","lift"],"default":"run"},"$preview":{"width":390,"height":844}}')

# ---------- DAY ----------
day = f"""
<div style="display: flex; justify-content: space-between; align-items: flex-start; gap: 10px">
  <div style="display: flex; flex-direction: column; gap: 2px">
    <span style="display: flex; align-items: center; gap: 4px; {CAP}">{icon('downhill_skiing', 16, MUTED)}FRI 11 DEC, [RESORT]</span>
    <h1 style="margin: 0; {NUM}; font-size: 34px; line-height: 1; white-space: nowrap">6 runs, 3 840 m</h1>
  </div>
  <button onClick="{{{{togglePowder}}}}" aria-pressed="{{{{powder}}}}" style="height: 44px; padding: 0 14px; border: 0; border-radius: 22px; display: flex; align-items: center; gap: 6px; white-space: nowrap; flex-shrink: 0; font: 700 13px Manrope, sans-serif; background: {{{{powderBg}}}}; color: {{{{powderFg}}}}; box-shadow: 0 1px 3px rgba(16,42,74,0.12)"><span class="i" aria-hidden="true" style="font-size: 18px">weather_snowy</span>{{{{powderLabel}}}}</button>
</div>

<div style="{CARD}; padding: 12px 6px; display: grid; grid-template-columns: repeat(4, minmax(0, 1fr))">
  <sc-for list="{{{{stats}}}}" as="s" hint-placeholder-count="4">
    <div style="display: flex; flex-direction: column; align-items: center; gap: 2px">
      <span class="i" aria-hidden="true" style="font-size: 20px; color: #1F5FBF; font-variation-settings: 'FILL' 1">{{{{s.ic}}}}</span>
      <span style="{NUM}; font-size: 24px; line-height: 1.1">{{{{s.v}}}}</span>
      <span style="font-size: 11px; color: {MUTED}">{{{{s.l}}}}</span>
    </div>
  </sc-for>
</div>

<div style="{CARD}; padding: 8px 12px; display: flex; flex-direction: column">
  <sc-for list="{{{{items}}}}" as="it" hint-placeholder-count="11">
    <sc-if value="{{{{it.isRun}}}}" hint-placeholder-val="{{{{ true }}}}">
      <a href="Run.dc.html" style="display: flex; align-items: center; gap: 12px; min-height: 54px; text-decoration: none; animation: rise .4s ease both; animation-delay: {{{{it.delay}}}}">
        <span style="width: 38px; height: 38px; flex-shrink: 0; box-sizing: border-box; border-radius: {{{{it.radius}}}}; background: {{{{it.color}}}}; border: {{{{it.bd}}}}; color: {{{{it.fg}}}}; display: flex; align-items: center; justify-content: center; {NUM}; font-size: 20px; box-shadow: {{{{it.sh}}}}"><sc-if value="{{{{it.free}}}}" hint-placeholder-val="{{{{ false }}}}"><span class="i" aria-label="Off-piste" style="font-size: 22px; color: #51606F">landscape</span></sc-if><sc-if value="{{{{it.marked}}}}" hint-placeholder-val="{{{{ true }}}}">{{{{it.num}}}}</sc-if></span>
        <span style="flex: 1; min-width: 0; display: flex; flex-direction: column">
          <span style="font-weight: 700; font-size: 14px">{{{{it.name}}}}</span>
          <span style="font-size: 12px; color: {MUTED}">{{{{it.meta}}}}</span>
        </span>
        <span style="{NUM}; font-size: 19px">{{{{it.vert}}}}</span>
        {icon('chevron_right', 20, MUTED)}
      </a>
    </sc-if>
    <sc-if value="{{{{it.isLift}}}}" hint-placeholder-val="{{{{ false }}}}">
      <div style="display: flex; align-items: center; gap: 12px; height: 26px; padding-left: 9px; animation: rise .4s ease both; animation-delay: {{{{it.delay}}}}">
        {icon('gondola_lift', 20, '#B08A00')}
        <span style="font-size: 12px; color: {MUTED}">{{{{it.name}}}}</span>
      </div>
    </sc-if>
  </sc-for>
</div>

<button style="height: 52px; border: 0; border-radius: 18px; background: {INK}; color: #fff; display: flex; align-items: center; justify-content: center; gap: 8px; font: 800 15px Manrope, sans-serif; box-shadow: 0 8px 20px rgba(15,27,42,0.22)">{icon('ios_share', 22, '#fff')}Share day image</button>
"""
day_js = """class Component extends DCLogic {
  constructor(props) { super(props); this.state = { powder: false }; }
  renderVals() {
    const C = { green: ['#1E8C45', '#fff', '50%', '0', '0 3px 8px rgba(30,140,69,0.35)'], blue: ['#1F5FBF', '#fff', '50%', '0', '0 3px 8px rgba(31,95,191,0.35)'],
      red: ['#D7262E', '#fff', '50%', '0', '0 3px 8px rgba(215,38,46,0.35)'], black: ['#111', '#fff', '50%', '0', '0 3px 8px rgba(0,0,0,0.3)'],
      free: ['#fff', '#0F1B2A', '10px', '2px dashed #51606F', 'none'] };
    const run = (num, name, d, meta, vert) => ({ isRun: true, isLift: false, free: d === 'free', marked: d !== 'free', num, name, meta: (d === 'free' ? '' : d[0].toUpperCase() + d.slice(1) + ', ') + meta, vert: vert + ' m', color: C[d][0], fg: C[d][1], radius: C[d][2], bd: C[d][3], sh: C[d][4] });
    const lift = (name) => ({ isRun: false, isLift: true, name });
    const p = this.state.powder;
    return {
      stats: [{ ic: 'speed', v: '71', l: 'km/h top' }, { ic: 'route', v: '18.2', l: 'km downhill' }, { ic: 'flight_takeoff', v: '9', l: 'jumps' }, { ic: 'schedule', v: '3:04', l: 'h on the hill' }],
      items: ([
        run('3', 'Piste 3', 'green', '09:12, 4 min, 48 km/h', '−520'),
        lift('Lift 2, 7 min'),
        run('12', 'Piste 12', 'red', '09:31, 5 min, 2 jumps', '−710'),
        lift('Lift 4, 9 min'),
        run('12', 'Piste 12', 'red', '10:02, 4 min, 71 km/h', '−710'),
        lift('Lift 4, 9 min'),
        run('', 'Off-piste, east bowl', 'free', '10:40, 6 min, 4 jumps', '−640'),
        lift('Lift 6, 11 min'),
        run('21', 'Piste 21', 'black', '11:25, 5 min, 62 km/h', '−690'),
        lift('Lift 6, 11 min'),
        run('8', 'Piste 8', 'blue', '12:10, 6 min, 3 jumps', '−570')
      ]).map((it, i) => ({ ...it, delay: (0.15 + i * 0.04).toFixed(2) + 's' })),
      powder: p,
      powderLabel: p ? 'Powder day' : 'Tag powder',
      powderBg: p ? '#1F5FBF' : '#fff', powderFg: p ? '#fff' : '#0F1B2A',
      togglePowder: () => this.setState({ powder: !p })
    };
  }
}"""
page("Day.dc.html", "Balise — day summary", day, day_js, "Day")

# ---------- RUN ----------
run = f"""
<div style="display: flex; align-items: center; gap: 12px">
  <a href="Day.dc.html" aria-label="Back to day" style="width: 44px; height: 44px; border-radius: 50%; background: #fff; box-shadow: 0 1px 3px rgba(16,42,74,0.12); display: flex; align-items: center; justify-content: center; text-decoration: none">{icon('arrow_back', 22)}</a>
  <span style="width: 52px; height: 52px; border-radius: 50%; background: #D7262E; color: #fff; display: flex; align-items: center; justify-content: center; {NUM}; font-size: 30px; box-shadow: 0 6px 14px rgba(215,38,46,0.35); flex-shrink: 0">12</span>
  <div style="display: flex; flex-direction: column">
    <h1 style="margin: 0; {NUM}; font-size: 30px; line-height: 1">Piste 12</h1>
    <span style="font-size: 13px; color: {MUTED}">Red, run 2 of 6, 09:31–09:36</span>
  </div>
</div>

<div style="position: relative; height: 226px; border-radius: 22px; overflow: hidden; background: #DDE7EE; box-shadow: 0 6px 18px rgba(16,42,74,0.1)">
  <svg width="358" height="226" viewBox="0 0 358 300" preserveAspectRatio="none" role="img" aria-label="Map of the run on Piste 12, with two jump spots" style="display: block">
    <g fill="none" stroke="#C3D0DA" stroke-width="1.5">
      <path d="M-10 60 C60 40 140 80 210 50 S320 30 370 45"/><path d="M-10 120 C70 100 150 140 220 110 S320 95 370 110"/>
      <path d="M-10 180 C80 165 160 200 230 170 S320 160 370 175"/><path d="M-10 240 C90 228 170 262 240 232 S320 225 370 240"/>
    </g>
    <path d="M40 10 C60 90 30 170 70 300" fill="none" stroke="#1E8C45" stroke-width="5" stroke-linecap="round" opacity="0.5"/>
    <path d="M310 10 C290 100 320 200 280 300" fill="none" stroke="#111" stroke-width="5" stroke-linecap="round" opacity="0.35"/>
    <path d="M215 0 L125 300" fill="none" stroke="#B08A00" stroke-width="2" stroke-dasharray="5 5"/>
    <path d="M160 14 C200 60 140 90 185 130 S230 190 180 230 S160 262 200 284" fill="none" stroke="#fff" stroke-width="12" stroke-linecap="round"/>
    <path d="M160 14 C200 60 140 90 185 130 S230 190 180 230 S160 262 200 284" fill="none" stroke="#D7262E" stroke-width="6" stroke-linecap="round" stroke-dasharray="1200" style="animation: draw 1.8s ease-out both"/>
    <ellipse cx="160" cy="14" rx="7" ry="9.3" fill="#fff" stroke="#0F1B2A" stroke-width="3"/>
    <ellipse cx="200" cy="284" rx="7" ry="9.3" fill="#0F1B2A"/>
  </svg>
  <span style="position: absolute; left: 196px; top: 86px; display: flex; align-items: center; gap: 4px; background: #fff; border-radius: 12px; padding: 4px 8px; font-size: 12px; font-weight: 700; box-shadow: 0 3px 8px rgba(16,42,74,0.2)">{icon('flight_takeoff', 16, '#D7262E')}0.48 s</span>
  <span style="position: absolute; left: 192px; top: 160px; display: flex; align-items: center; gap: 4px; background: #fff; border-radius: 12px; padding: 4px 8px; font-size: 12px; font-weight: 700; box-shadow: 0 3px 8px rgba(16,42,74,0.2)">{icon('flight_takeoff', 16, '#D7262E')}0.62 s</span>
  <button aria-label="Center map" style="position: absolute; right: 10px; top: 10px; width: 44px; height: 44px; border: 0; border-radius: 50%; background: #fff; box-shadow: 0 3px 8px rgba(16,42,74,0.2); display: flex; align-items: center; justify-content: center">{icon('my_location', 22)}</button>
  <span style="position: absolute; left: 8px; top: 6px; font-size: 10px; color: #2E3338; background: rgba(255,255,255,0.8); padding: 1px 4px; border-radius: 4px">© OSM, OpenSnowMap</span>
  <span style="position: absolute; display: flex; align-items: center; gap: 4px; background: #fff; border-radius: 10px; padding: 2px 7px; font-size: 11px; font-weight: 800; box-shadow: 0 2px 6px rgba(16,42,74,0.18); left: 174px; top: 2px">Start</span>
  <span style="position: absolute; display: flex; align-items: center; gap: 4px; background: #fff; border-radius: 10px; padding: 2px 7px; font-size: 11px; font-weight: 800; box-shadow: 0 2px 6px rgba(16,42,74,0.18); left: 214px; top: 192px; background: #0F1B2A; color: #fff">End</span>
  <div style="position: absolute; left: 10px; bottom: 10px; display: flex; flex-direction: column; gap: 3px; padding: 7px 9px; border-radius: 12px; background: rgba(255,255,255,0.92); box-shadow: 0 2px 6px rgba(16,42,74,0.15); font-size: 11px; font-weight: 700">
    <span style="display: flex; align-items: center; gap: 6px"><span style="width: 18px; height: 4px; border-radius: 2px; background: #D7262E"></span>Your run</span>
    <span style="display: flex; align-items: center; gap: 6px"><span style="width: 18px; border-top: 2px dashed #B08A00"></span>Lift</span>
    <span style="display: flex; align-items: center; gap: 6px"><span style="width: 18px; height: 4px; border-radius: 2px; background: linear-gradient(90deg, rgba(30,140,69,0.5) 50%, rgba(17,17,17,0.35) 50%)"></span>Other pistes, by color</span>
  </div>
</div>

<div style="{CARD}; padding: 14px; display: flex; flex-direction: column; gap: 8px">
  <div style="display: flex; justify-content: space-between; align-items: center"><span style="display: flex; align-items: center; gap: 6px; {CAP}">{icon('show_chart', 18, MUTED)}SPEED ALONG THE RUN</span><span style="font-size: 13px; font-weight: 800; color: #D7262E">Top 64 km/h</span></div>
  <svg width="326" height="70" viewBox="0 0 326 70" role="img" aria-label="Speed graph: peak 64 km/h about two thirds down the run">
    <polygon points="0,70 0,60 30,44 60,36 90,40 120,22 150,30 180,18 205,8 235,14 265,30 295,38 326,58 326,70" fill="#D7262E" opacity="0.12"/>
    <polyline points="0,60 30,44 60,36 90,40 120,22 150,30 180,18 205,8 235,14 265,30 295,38 326,58" fill="none" stroke="#D7262E" stroke-width="3" stroke-linejoin="round" stroke-linecap="round" stroke-dasharray="1200" style="animation: draw 1.4s ease-out .3s both"/>
    <circle cx="205" cy="8" r="5" fill="#D7262E" stroke="#fff" stroke-width="2"/>
  </svg>
  <div style="display: flex; justify-content: space-between; font-size: 11px; color: {MUTED}"><span>0 km</span><span>Distance down the run</span><span>2.9 km</span></div>
</div>

<div style="display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 10px">
  {tile('trending_down', '−710 m', 'vertical')}
  {tile('route', '2.9 km', 'distance')}
  {tile('speed', '33', 'km/h avg')}
</div>
<div style="display: grid; grid-template-columns: repeat(3, minmax(0, 1fr)); gap: 10px">
  {tile('bolt', '64', 'km/h top')}
  {tile('flight_takeoff', '2', 'jumps')}
  {tile('timer', '5:12', 'min')}
</div>
"""
page("Run.dc.html", "Balise — run detail", run, "class Component extends DCLogic {\n  renderVals() { return {}; }\n}", "Day")

# ---------- AIR ----------
air = f"""
<div style="border-radius: 28px; padding: 18px; background: {INK}; color: #fff; box-shadow: 0 12px 28px rgba(15,27,42,0.3); display: flex; align-items: center; gap: 16px">
  <div style="flex: 1; display: flex; flex-direction: column; gap: 4px">
    <span style="font-size: 12px; font-weight: 700; letter-spacing: 1.2px; opacity: 0.75">{{{{heroCap}}}}</span>
    <span style="display: flex; align-items: baseline; gap: 6px"><span style="{NUM}; font-size: 96px; line-height: 0.85">{{{{heroVal}}}}</span><span style="{NUM}; font-size: 26px; opacity: 0.85">s</span></span>
    <span style="font-size: 13px; opacity: 0.85">{{{{heroSub}}}}</span>
  </div>
  <span style="position: relative; width: 76px; height: 76px; border-radius: 50%; background: rgba(255,255,255,0.1); display: flex; align-items: center; justify-content: center; flex-shrink: 0">
    <span style="position: absolute; inset: 0; border-radius: 50%; border: 2px solid rgba(255,255,255,0.35); animation: pulse 2.4s ease-out infinite"></span>
    {icon('flight_takeoff', 40, '#fff')}
  </span>
</div>

{seg('periods', 'Period')}

<div style="{CARD}; padding: 10px 14px; display: flex; flex-direction: column">
  <span style="display: flex; align-items: center; gap: 6px; {CAP}; padding: 4px 0 4px">{icon('format_list_numbered', 18, MUTED)}{{{{listCap}}}}</span>
  <div style="display: grid; grid-template-columns: 14px 40px minmax(0, 1fr) 58px; gap: 10px; font-size: 11px; color: {MUTED}; padding-bottom: 2px">
    <span></span><span>Air, s</span>
    <span style="display: flex; align-items: center; gap: 4px">Piste color, or<span style="width: 8px; height: 8px; border-radius: 50%; background: #8A9096; margin-left: 2px"></span>off-piste</span>
    <span style="text-align: right">Height</span>
  </div>
  <sc-for list="{{{{jumps}}}}" as="j" hint-placeholder-count="9">
    <div style="display: grid; grid-template-columns: 14px 40px minmax(0, 1fr) 58px; align-items: center; gap: 10px; height: 31px">
      <span style="width: 12px; height: 12px; border-radius: 50%; background: {{{{j.c}}}}"></span>
      <span style="{NUM}; font-size: 19px">{{{{j.t}}}}</span>
      <span style="height: 10px; border-radius: 5px; background: #EAF1F7; overflow: hidden"><span style="display: block; height: 10px; border-radius: 5px; width: {{{{j.w}}}}; background: {{{{j.c}}}}; transform-origin: left; animation: grow .7s cubic-bezier(.2,.8,.2,1) both; animation-delay: {{{{j.delay}}}}"></span></span>
      <span style="font-size: 12px; text-align: right; color: {MUTED}">{{{{j.h}}}}</span>
    </div>
  </sc-for>
</div>

<sc-if value="{{{{showBest}}}}" hint-placeholder-val="{{{{ true }}}}">
<div style="{CARD}; padding: 12px 14px; display: flex; align-items: center; gap: 12px">
  {bubble('workspace_premium', '#FBF1D6', '#B08A00', 44, 26)}
  <span style="flex: 1; display: flex; flex-direction: column"><span style="font-weight: 800; font-size: 14px">Season best 1.32 s</span><span style="font-size: 12px; color: {MUTED}">2.1 m high, 23 Jan</span></span>
  <span style="font-size: 12px; font-weight: 800; color: #1E8C45; background: #E3F3E8; border-radius: 10px; padding: 4px 8px">0.38 s to beat it</span>
</div>
</sc-if>

<div style="display: flex; gap: 10px; align-items: center; padding: 0 4px">
  {icon('info', 20, MUTED, 0)}
  <span style="font-size: 12px; line-height: 1.4; color: {MUTED}">Height is estimated from airtime and checked by the barometer. Phones without one show airtime only.</span>
</div>
"""
air_js = """class Component extends DCLogic {
  constructor(props) { super(props); this.state = { period: 'Today' }; }
  renderVals() {
    """ + SEG_JS + """
    """ + PISTE_JS + """
    const sets = {
      Today: { cap: 'BIGGEST JUMP TODAY', sub: 'About 1.1 m high, east bowl', list: '9 JUMPS, 4.1 S IN THE AIR',
        raw: [[0.94, 'free'], [0.62, 'red'], [0.55, 'free'], [0.48, 'red'], [0.41, 'free'], [0.33, 'blue'], [0.29, 'free'], [0.26, 'blue'], [0.22, 'blue']] },
      Season: { cap: 'BIGGEST JUMP THIS SEASON', sub: 'About 2.1 m high, 23 Jan', list: 'TOP 9 OF 41 JUMPS',
        raw: [[1.32, 'free'], [1.18, 'free'], [1.05, 'red'], [0.98, 'free'], [0.94, 'free'], [0.91, 'black'], [0.88, 'red'], [0.80, 'blue'], [0.77, 'green']] },
      'Best ever': { cap: 'BIGGEST JUMP EVER', sub: 'About 2.1 m high, 23 Jan this season', list: 'TOP 9 OF 118 JUMPS',
        raw: [[1.32, 'free'], [1.27, 'free'], [1.18, 'free'], [1.12, 'black'], [1.05, 'red'], [1.01, 'free'], [0.98, 'free'], [0.95, 'red'], [0.94, 'free']] }
    };
    const set = sets[this.state.period];
    const top = set.raw[0][0];
    // height = g*t^2/8 for a symmetric flight
    const jumps = set.raw.map(([t, d], i) => ({ t: t.toFixed(2), w: Math.round(t / top * 100) + '%', c: P[d], h: '~' + (9.81 * t * t / 8).toFixed(1) + ' m', delay: (0.1 + i * 0.05).toFixed(2) + 's' }));
    return { jumps, periods: seg(['Today', 'Season', 'Best ever'], 'period'), heroCap: set.cap, heroSub: set.sub, heroVal: top.toFixed(2), listCap: set.list, showBest: this.state.period === 'Today' };
  }
}"""
page("Air.dc.html", "Balise — airtime", air, air_js, "Air")

# ---------- SNOW ----------
snow = f"""
<span style="display: flex; align-items: center; gap: 4px; {CAP}">{icon('location_on', 16, MUTED)}[RESORT], forecast at 2 100 m</span>

<div style="position: relative; overflow: hidden; border-radius: 28px; padding: 18px; background: #1F5FBF; color: #fff; box-shadow: 0 12px 28px rgba(31,95,191,0.35); display: flex; align-items: center; gap: 12px">
  <span aria-hidden="true" style="position: absolute; left: 74%; top: -10px; width: 5px; height: 5px; border-radius: 50%; background: rgba(255,255,255,0.7); animation: fall 4.2s linear -4.5s infinite"></span><span aria-hidden="true" style="position: absolute; left: 79%; top: -10px; width: 4px; height: 4px; border-radius: 50%; background: rgba(255,255,255,0.9); animation: fall 6.5s linear -7.6s infinite"></span><span aria-hidden="true" style="position: absolute; left: 77%; top: -10px; width: 6px; height: 6px; border-radius: 50%; background: rgba(255,255,255,0.9); animation: fall 5.6s linear -7.8s infinite"></span><span aria-hidden="true" style="position: absolute; left: 62%; top: -10px; width: 3px; height: 3px; border-radius: 50%; background: rgba(255,255,255,0.9); animation: fall 7.4s linear -2.3s infinite"></span><span aria-hidden="true" style="position: absolute; left: 72%; top: -10px; width: 3px; height: 3px; border-radius: 50%; background: rgba(255,255,255,0.9); animation: fall 4.5s linear -2.5s infinite"></span><span aria-hidden="true" style="position: absolute; left: 91%; top: -10px; width: 3px; height: 3px; border-radius: 50%; background: rgba(255,255,255,0.5); animation: fall 4.4s linear -4.6s infinite"></span><span aria-hidden="true" style="position: absolute; left: 76%; top: -10px; width: 5px; height: 5px; border-radius: 50%; background: rgba(255,255,255,0.7); animation: fall 4.4s linear -5.7s infinite"></span><span aria-hidden="true" style="position: absolute; left: 76%; top: -10px; width: 3px; height: 3px; border-radius: 50%; background: rgba(255,255,255,0.5); animation: fall 6.5s linear -4.0s infinite"></span><span aria-hidden="true" style="position: absolute; left: 72%; top: -10px; width: 4px; height: 4px; border-radius: 50%; background: rgba(255,255,255,0.7); animation: fall 7.1s linear -3.7s infinite"></span><span aria-hidden="true" style="position: absolute; left: 62%; top: -10px; width: 3px; height: 3px; border-radius: 50%; background: rgba(255,255,255,0.7); animation: fall 5.2s linear -6.4s infinite"></span><span aria-hidden="true" style="position: absolute; left: 93%; top: -10px; width: 3px; height: 3px; border-radius: 50%; background: rgba(255,255,255,0.5); animation: fall 4.3s linear -2.4s infinite"></span><span aria-hidden="true" style="position: absolute; left: 67%; top: -10px; width: 6px; height: 6px; border-radius: 50%; background: rgba(255,255,255,0.7); animation: fall 6.9s linear -2.3s infinite"></span><span aria-hidden="true" style="position: absolute; left: 65%; top: -10px; width: 6px; height: 6px; border-radius: 50%; background: rgba(255,255,255,0.5); animation: fall 6.0s linear -1.3s infinite"></span><span aria-hidden="true" style="position: absolute; left: 90%; top: -10px; width: 3px; height: 3px; border-radius: 50%; background: rgba(255,255,255,0.5); animation: fall 7.7s linear -3.4s infinite"></span><span aria-hidden="true" style="position: absolute; left: 89%; top: -10px; width: 4px; height: 4px; border-radius: 50%; background: rgba(255,255,255,0.5); animation: fall 7.1s linear -4.6s infinite"></span><span aria-hidden="true" style="position: absolute; left: 88%; top: -10px; width: 3px; height: 3px; border-radius: 50%; background: rgba(255,255,255,0.7); animation: fall 6.8s linear -4.8s infinite"></span>
  <div style="position: relative; flex: 1; display: flex; flex-direction: column; gap: 6px">
    <span style="display: flex; align-items: center; gap: 6px; font-size: 12px; font-weight: 700; letter-spacing: 1.2px; opacity: 0.85">{icon('weather_snowy', 18, '#fff')}NEW SNOW IN 24 H</span>
    <span style="{NUM}; font-size: 92px; line-height: 0.85">22 cm</span>
    <span style="align-self: flex-start; display: flex; align-items: center; gap: 6px; background: #fff; color: #1F5FBF; border-radius: 14px; padding: 5px 10px; font-size: 13px; font-weight: 800">{icon('ac_unit', 16, '#1F5FBF')}Powder day</span>
    <span style="display: flex; gap: 12px; font-size: 11px; font-weight: 700; opacity: 0.95">
      <span style="display: flex; align-items: center; gap: 5px"><span style="width: 10px; height: 10px; border-radius: 3px; background: #fff"></span>last 24 h</span>
      <span style="display: flex; align-items: center; gap: 5px"><span style="width: 10px; height: 10px; border-radius: 3px; background: rgba(255,255,255,0.45)"></span>day before</span>
    </span>
  </div>
  <svg style="position: relative" width="76" height="150" viewBox="0 0 76 150" role="img" aria-label="Snow gauge in cm: 22 cm in the last 24 hours on top of 12 cm from the day before">
    <rect x="14" y="2" width="20" height="146" rx="6" fill="rgba(255,255,255,0.15)" stroke="#fff" stroke-width="2"/>
    <rect x="16" y="107" width="16" height="39" rx="3" fill="rgba(255,255,255,0.45)"/>
    <rect x="16" y="35" width="16" height="72" rx="3" fill="#fff" style="transform-origin: 24px 107px; animation: growy 1s ease-out both; transform-box: view-box"/>
    <g stroke="#fff" stroke-width="2"><line x1="36" y1="146" x2="44" y2="146"/><line x1="36" y1="114" x2="44" y2="114"/><line x1="36" y1="82" x2="44" y2="82"/><line x1="36" y1="50" x2="44" y2="50"/><line x1="36" y1="18" x2="44" y2="18"/></g>
    <g font-family="Manrope, sans-serif" font-size="10" fill="#fff"><text x="47" y="149">0</text><text x="47" y="85">20</text><text x="47" y="21">40 cm</text></g>
  </svg>
</div>

<div style="display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 8px">
  {tile('layers', '140', 'cm base')}
  {tile('ac_unit', '34', 'cm in 48 h')}
  {tile('thermostat', '−6 °C', 'air temp')}
  {tile('air', '15', 'km/h wind')}
</div>

<div style="{CARD}; padding: 12px 14px; display: flex; flex-direction: column; gap: 6px">
  <span style="display: flex; align-items: center; gap: 6px; {CAP}">{icon('calendar_month', 18, MUTED)}NEW SNOW, NEXT 7 DAYS</span>
  <div style="display: grid; grid-template-columns: repeat(7, minmax(0, 1fr)); gap: 2px">
    <sc-for list="{{{{days}}}}" as="d" hint-placeholder-count="7">
      <button onClick="{{{{d.pick}}}}" aria-pressed="{{{{d.on}}}}" aria-label="{{{{d.aria}}}}" style="border: 0; border-radius: 12px; padding: 6px 0; background: {{{{d.bg}}}}; display: flex; flex-direction: column; align-items: center; gap: 3px; font-family: Manrope, sans-serif">
        <span style="font-size: 11px; font-weight: 700; color: {MUTED}">{{{{d.day}}}}</span>
        <span class="i" aria-hidden="true" style="font-size: 24px; color: {{{{d.c}}}}; font-variation-settings: 'FILL' 1">{{{{d.ic}}}}</span>
        <span style="{NUM}; font-size: 18px; color: {{{{d.c}}}}">{{{{d.cm}}}}</span>
      </button>
    </sc-for>
  </div>
  <span style="font-size: 12px; font-weight: 700">{{{{detail}}}}</span>
  <span style="font-size: 10px; color: {MUTED}">cm of new snow per day. Blue means 10 cm or more. Data from Open-Meteo.</span>
</div>

<div style="{CARD}; padding: 14px; display: flex; flex-direction: column; gap: 10px">
  <div style="display: flex; align-items: center; gap: 10px">
    {bubble('vibration', '#EDE7FB', '#5B3FC4', 36, 20)}
    <span style="flex: 1; font-weight: 800; font-size: 14px">Powder sensor</span>
    <span style="font-size: 11px; font-weight: 800; color: #5B3FC4; background: #EDE7FB; border-radius: 10px; padding: 3px 8px">EXPERIMENTAL</span>
  </div>
  <sc-if value="{{{{ask}}}}" hint-placeholder-val="{{{{ true }}}}">
    <span style="font-size: 13px; line-height: 1.4; color: {MUTED}">Your off-piste run at 10:40 felt smooth and soft, like deep snow. Was it powder?</span>
    <div style="display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 8px">
      <button onClick="{{{{yes}}}}" style="height: 44px; border: 0; border-radius: 14px; background: {INK}; color: #fff; font: 700 14px Manrope, sans-serif; display: flex; align-items: center; justify-content: center; gap: 6px">{icon('check', 18, '#fff')}Yes, powder</button>
      <button onClick="{{{{no}}}}" style="height: 44px; border: 0; border-radius: 14px; background: {GROUND}; color: {INK}; font: 700 14px Manrope, sans-serif; display: flex; align-items: center; justify-content: center; gap: 6px">{icon('close', 18)}No</button>
    </div>
  </sc-if>
  <sc-if value="{{{{answered}}}}" hint-placeholder-val="{{{{ false }}}}">
    <div style="display: flex; align-items: center; gap: 10px; padding: 10px 12px; border-radius: 14px; background: {{{{ansBg}}}}; animation: rise .3s ease both">
      <span class="i" aria-hidden="true" style="font-size: 22px; color: {{{{ansFg}}}}; font-variation-settings: 'FILL' 1">{{{{ansIc}}}}</span>
      <span style="flex: 1; font-size: 13px; font-weight: 700; color: {{{{ansFg}}}}">{{{{ansText}}}}</span>
      <button onClick="{{{{undo}}}}" style="height: 44px; padding: 0 12px; border: 0; border-radius: 12px; background: #fff; font: 700 12px Manrope, sans-serif; color: {INK}">Undo</button>
    </div>
  </sc-if>
</div>
"""
snow_js = """class Component extends DCLogic {
  constructor(props) { super(props); this.state = { sel: 4, answer: null }; }
  renderVals() {
    const st = this.state;
    const f = [['FRI', 'Friday', 4], ['SAT', 'Saturday', 0], ['SUN', 'Sunday', 0], ['MON', 'Monday', 12], ['TUE', 'Tuesday', 18], ['WED', 'Wednesday', 2], ['THU', 'Thursday', 0]];
    const days = f.map(([day, long, cm], i) => {
      const on = st.sel === i;
      return { day, cm: String(cm), on, aria: long + ', ' + cm + ' cm', ic: cm > 0 ? 'weather_snowy' : 'sunny', c: cm >= 10 ? '#1F5FBF' : cm > 0 ? '#0F1B2A' : '#51606F',
        bg: on ? '#DCE8F5' : 'transparent', pick: () => this.setState({ sel: i }) };
    });
    const [, long, cm] = f[st.sel];
    const yes = st.answer === 'yes';
    return {
      days,
      detail: long + ': ' + (cm ? cm + ' cm of new snow expected' + (cm >= 10 ? ', a powder day' : '') : 'no new snow expected'),
      ask: !st.answer, answered: !!st.answer,
      ansBg: yes ? '#E3F3E8' : '#EAF1F7', ansFg: yes ? '#1E8C45' : '#51606F', ansIc: yes ? 'check_circle' : 'do_not_disturb_on',
      ansText: yes ? 'Tagged as powder. The sensor learns from this.' : 'Not powder. The sensor learns from this.',
      yes: () => this.setState({ answer: 'yes' }), no: () => this.setState({ answer: 'no' }), undo: () => this.setState({ answer: null })
    };
  }
}"""
page("Snow.dc.html", "Balise — snow and powder", snow, snow_js, "Snow")

# ---------- CREW ----------
crew = f"""
<div style="{CARD}; padding: 12px 14px; display: flex; align-items: center; gap: 12px">
  {bubble('share_location', '#E3F3E8', '#1E8C45', 40, 22)}
  <span style="flex: 1; display: flex; flex-direction: column"><span style="font-weight: 800; font-size: 14px">Live location</span><span style="font-size: 12px; color: {MUTED}">{{{{shareText}}}}</span></span>
  <button onClick="{{{{toggleShare}}}}" role="switch" aria-checked="{{{{sharing}}}}" aria-label="Share live location today" style="width: 66px; height: 44px; border: 5px solid transparent; background-clip: padding-box; border-radius: 22px; padding: 3px; background: {{{{trackBg}}}}; display: flex; justify-content: {{{{knobSide}}}}"><span style="width: 28px; height: 28px; border-radius: 50%; background: #fff; box-shadow: 0 2px 4px rgba(0,0,0,0.25)"></span></button>
</div>

<div style="position: relative; height: 205px; border-radius: 22px; overflow: hidden; background: #DDE7EE; box-shadow: 0 6px 18px rgba(16,42,74,0.1)">
  <svg width="358" height="205" viewBox="0 0 358 170" preserveAspectRatio="none" aria-hidden="true" style="display: block">
    <path d="M30 0 C50 60 20 120 60 170" fill="none" stroke="#1E8C45" stroke-width="5" stroke-linecap="round" opacity="0.5"/>
    <path d="M160 0 C190 40 140 90 180 130 S170 160 190 170" fill="none" stroke="#D7262E" stroke-width="5" stroke-linecap="round" opacity="0.5"/>
    <path d="M310 0 C290 60 320 120 290 170" fill="none" stroke="#111" stroke-width="5" stroke-linecap="round" opacity="0.35"/>
    <path d="M245 0 L120 170" fill="none" stroke="#B08A00" stroke-width="2" stroke-dasharray="5 5"/>
  </svg>
  <sc-for list="{{{{pins}}}}" as="p" hint-placeholder-count="4">
    <button onClick="{{{{p.pick}}}}" aria-label="{{{{p.aria}}}}" style="position: absolute; left: {{{{p.x}}}}; top: {{{{p.y}}}}; min-width: 44px; height: 44px; padding: 0 7px; box-sizing: border-box; border-radius: 22px; background: {{{{p.bg}}}}; color: #fff; border: 3px solid {{{{p.ring}}}}; box-shadow: 0 4px 10px rgba(16,42,74,0.3); display: flex; align-items: center; justify-content: center; font: 800 13px Manrope, sans-serif; transition: left 1.2s linear, top 1.2s linear, border-color .2s">
      <span aria-hidden="true" style="position: absolute; inset: -3px; border-radius: 20px; border: 2px solid {{{{p.bg}}}}; animation: pulse 2s ease-out infinite; animation-delay: {{{{p.delay}}}}"></span>{{{{p.i}}}}</button>
  </sc-for>
  <div style="position: absolute; left: 10px; right: 10px; bottom: 10px; display: flex; align-items: center; gap: 10px; padding: 8px 10px; border-radius: 14px; background: rgba(255,255,255,0.95); box-shadow: 0 3px 10px rgba(16,42,74,0.18)">
    <span class="i" aria-hidden="true" style="font-size: 20px; color: {{{{infoCol}}}}; font-variation-settings: 'FILL' 1">{{{{infoIc}}}}</span>
    <span style="flex: 1; font-size: 12px; font-weight: 700">{{{{infoText}}}}</span>
  </div>
</div>

<div style="{CARD}; padding: 12px; display: flex; flex-direction: column; gap: 10px">
  <span style="display: flex; align-items: center; gap: 6px; {CAP}; padding-left: 2px">{icon('leaderboard', 18, MUTED)}LEADERBOARD</span>
  <div style="display: flex; gap: 4px; padding: 4px; background: {GROUND}; border-radius: 14px" role="group" aria-label="Leaderboard scope">
    <sc-for list="{{{{scopes}}}}" as="s" hint-placeholder-count="2">
      <button onClick="{{{{s.pick}}}}" aria-pressed="{{{{s.on}}}}" style="flex: 1; height: 44px; border: 0; border-radius: 10px; font: 700 13px Manrope, sans-serif; background: {{{{s.bg}}}}; color: {{{{s.fg}}}}; display: flex; align-items: center; justify-content: center; gap: 6px"><span class="i" aria-hidden="true" style="font-size: 18px">{{{{s.ic}}}}</span>{{{{s.label}}}}</button>
    </sc-for>
  </div>
  <div style="display: flex; gap: 6px" role="group" aria-label="Metric">
    <sc-for list="{{{{metrics}}}}" as="m" hint-placeholder-count="3">
      <button onClick="{{{{m.pick}}}}" aria-pressed="{{{{m.on}}}}" style="height: 44px; padding: 0 12px; border: 1.5px solid {{{{m.bd}}}}; border-radius: 18px; font: 700 12px Manrope, sans-serif; background: {{{{m.bg}}}}; color: {{{{m.fg}}}}; display: flex; align-items: center; gap: 4px"><span class="i" aria-hidden="true" style="font-size: 16px">{{{{m.ic}}}}</span>{{{{m.label}}}}</button>
    </sc-for>
  </div>
  <div style="display: flex; flex-direction: column">
    <sc-for list="{{{{rows}}}}" as="r" hint-placeholder-count="5">
      <div style="display: grid; grid-template-columns: 28px 34px minmax(0, 1fr) auto; align-items: center; gap: 8px; height: 42px; padding: 0 6px; border-radius: 12px; background: {{{{r.bg}}}}">
        <span aria-label="Rank {{{{r.rank}}}}" style="width: 26px; height: 26px; border-radius: 50%; background: {{{{r.medal}}}}; color: #0F1B2A; display: flex; align-items: center; justify-content: center; font: 800 13px Manrope, sans-serif">{{{{r.rank}}}}</span>
        <span style="width: 30px; height: 30px; border-radius: 50%; background: {{{{r.av}}}}; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 12px; font-weight: 800">{{{{r.ini}}}}</span>
        <span style="font-size: 14px; font-weight: {{{{r.weight}}}}; overflow: hidden; text-overflow: ellipsis; white-space: nowrap">{{{{r.name}}}}</span>
        <span style="{NUM}; font-size: 20px">{{{{r.val}}}}</span>
      </div>
    </sc-for>
  </div>
</div>
<span style="display: flex; gap: 6px; font-size: 11px; line-height: 1.4; color: {MUTED}; padding: 0 4px">{icon('shield', 16, MUTED, 0)}{{{{footnote}}}}</span>
"""
crew_js = """class Component extends DCLogic {
  constructor(props) { super(props); this.state = { sharing: true, scope: 'Friends', metric: 'Vertical', sel: null, drift: {} }; }
  componentDidMount() {
    // demo only: friends move a little, like live positions arriving
    this.tick = setInterval(() => {
      const r = () => Math.round((Math.random() - 0.5) * 14);
      this.setState({ drift: { M: [r(), r() + 4], J: [r(), r() + 6], L: [r(), r() + 3] } });
    }, 1200);
  }
  componentWillUnmount() { clearInterval(this.tick); }
  renderVals() {
    const st = this.state;
    const pick = (label, key, ic) => {
      const on = st[key] === label;
      return { label, on, ic, bg: on ? '#0F1B2A' : 'transparent', fg: on ? '#fff' : '#0F1B2A', bd: on ? '#0F1B2A' : '#C3D0DA', pick: () => this.setState({ [key]: label }) };
    };
    const data = {
      Friends: { Vertical: [['Marta', '5 210 m'], ['You', '3 840 m'], ['Jonas', '3 300 m'], ['Léa', '2 950 m'], ['Tomás', '1 120 m']],
        Speed: [['Jonas', '82 km/h'], ['You', '71 km/h'], ['Marta', '69 km/h'], ['Tomás', '61 km/h'], ['Léa', '58 km/h']],
        Air: [['Léa', '1.21 s'], ['You', '0.94 s'], ['Jonas', '0.70 s'], ['Marta', '0.52 s'], ['Tomás', '0.30 s']] },
      '[RESORT]': { Vertical: [['rider_8841', '9 870 m'], ['Marta', '5 210 m'], ['k.aster', '4 990 m'], ['You', '3 840 m'], ['nordwand', '3 610 m']],
        Speed: [['vmax_dave', '104 km/h'], ['Jonas', '82 km/h'], ['k.aster', '79 km/h'], ['You', '71 km/h'], ['snowmo', '70 km/h']],
        Air: [['parkrat', '1.84 s'], ['Léa', '1.21 s'], ['hopsi', '1.10 s'], ['You', '0.94 s'], ['k.aster', '0.88 s']] }
    };
    const medals = ['#F2C94C', '#D5DCE3', '#E6B48A'];
    const avs = ['#1F5FBF', '#1E8C45', '#D7262E', '#5B3FC4', '#0F1B2A'];
    const rows = data[st.scope][st.metric].map(([name, val], i) => ({
      name, val, ini: name.slice(0, 1).toUpperCase(), av: ({ You: '#0F1B2A', Marta: '#1E8C45', Jonas: '#1F5FBF', 'Léa': '#5B3FC4', 'Tomás': '#D7262E' })[name] || '#51606F',
      rank: String(i + 1), medal: i < 3 ? medals[i] : '#fff',
      weight: name === 'You' ? 800 : 500, bg: name === 'You' ? '#EAF1F7' : 'transparent'
    }));
    const F = [
      { id: 'M', name: 'Marta', where: 'on Piste 12', ago: 'now', x: 130, y: 34, c: '#1E8C45' },
      { id: 'J', name: 'Jonas', where: 'on Lift 4', ago: '1 min ago', x: 34, y: 82, c: '#1F5FBF' },
      { id: 'L', name: 'Léa', where: 'off-piste in the east bowl', ago: '3 min ago', x: 262, y: 24, c: '#5B3FC4' }
    ];
    const me = { id: 'You', name: 'You', where: 'on Piste 12', ago: 'now', x: 160, y: 96, c: '#0F1B2A' };
    const list = st.sharing ? [...F, me] : [me];
    const pins = list.map((f, i) => {
      const d = st.drift[f.id] || [0, 0];
      return { i: f.id, x: (f.x + d[0]) + 'px', y: (f.y + d[1]) + 'px', bg: f.c, ring: st.sel === f.id ? '#F2C200' : '#fff', delay: (i * 0.5) + 's',
        aria: f.name + ', ' + f.where, pick: () => this.setState({ sel: f.id }) };
    });
    const selF = list.find((f) => f.id === st.sel);
    return {
      sharing: st.sharing,
      shareText: st.sharing ? 'Shared with 3 friends until you stop the day' : 'Hidden from friends today',
      trackBg: st.sharing ? '#1E8C45' : '#7A8B9C', knobSide: st.sharing ? 'flex-end' : 'flex-start',
      toggleShare: () => this.setState({ sharing: !st.sharing }),
      pins,
      infoIc: selF ? 'person_pin_circle' : 'touch_app', infoCol: selF ? selF.c : '#51606F',
      infoText: selF ? selF.name + ' ' + selF.where + ', ' + selF.ago : (st.sharing ? 'Tap a friend to see where they are' : 'Turn on sharing to see your friends'),
      scopes: [pick('Friends', 'scope', 'group'), pick('[RESORT]', 'scope', 'location_on')],
      metrics: [pick('Vertical', 'metric', 'landscape'), pick('Speed', 'metric', 'speed'), pick('Air', 'metric', 'flight_takeoff')],
      rows,
      footnote: st.scope === 'Friends'
        ? 'Today. Positions are deleted after 24 h.'
        : 'Today. Only runs on this resort\\u2019s pistes count. Mock GPS and speeds over 130 km/h are left out.'
    };
  }
}"""
page("Crew.dc.html", "Balise — crew", crew, crew_js, "Crew")

# ---------- SETTINGS ----------
def srow(ic, tint, col, title, sub, right, last=False):
    bd = "" if last else "border-bottom: 1px solid #EEF2F6;"
    return (f'<div style="display: flex; align-items: center; gap: 12px; min-height: 60px; padding: 8px 0; {bd}">{bubble(ic, tint, col, 36, 20)}'
            f'<span style="flex: 1; min-width: 0; display: flex; flex-direction: column; gap: 2px"><span style="font-weight: 700; font-size: 14px">{title}</span>'
            + (f'<span style="font-size: 12px; line-height: 1.35; color: {MUTED}">{sub}</span>' if sub else '') + f'</span>{right}</div>')


def sw(key, label):
    return (f'<button onClick="{{{{{key}.flip}}}}" role="switch" aria-checked="{{{{{key}.on}}}}" aria-label="{label}" style="width: 64px; height: 44px; flex-shrink: 0; border: 6px solid transparent; background-clip: padding-box; border-radius: 22px; padding: 3px; '
            f'background: {{{{{key}.bg}}}}; display: flex; justify-content: {{{{{key}.side}}}}"><span style="width: 26px; height: 26px; border-radius: 50%; background: #fff; box-shadow: 0 2px 4px rgba(0,0,0,0.25)"></span></button>')


def group(cap, rows):
    return (f'<div style="display: flex; flex-direction: column; gap: 6px"><span style="{CAP}; padding-left: 4px">{cap}</span>'
            f'<div style="{CARD}; padding: 2px 14px">{"".join(rows)}</div></div>')


CHEV = icon('chevron_right', 22, MUTED)
settings_body = f"""
<div style="display: flex; align-items: center; gap: 12px">
  <a href="Main.dc.html" aria-label="Back" style="width: 44px; height: 44px; border-radius: 50%; background: #fff; box-shadow: 0 1px 3px rgba(16,42,74,0.12); display: flex; align-items: center; justify-content: center; text-decoration: none">{icon('arrow_back', 22)}</a>
  <h1 style="margin: 0; {NUM}; font-size: 34px; line-height: 1">Settings</h1>
</div>

<a href="#" style="{CARD}; padding: 14px; display: flex; align-items: center; gap: 14px; text-decoration: none">
  <span style="width: 52px; height: 52px; border-radius: 50%; background: {INK}; color: #fff; display: flex; align-items: center; justify-content: center; font-size: 20px; font-weight: 800; flex-shrink: 0">Y</span>
  <span style="flex: 1; display: flex; flex-direction: column; gap: 2px"><span style="font-weight: 800; font-size: 16px">[YOUR NAME]</span><span style="font-size: 12px; color: {MUTED}">Signed in with Google</span></span>
  {CHEV}
</a>

{group('RIDING', [
    srow('downhill_skiing', '#DCE8F5', '#1F5FBF', 'Default sport', 'Used when you press Start', seg('sports', 'Default sport').replace('display: flex; gap: 4px; padding: 4px; background: #fff;', 'display: flex; gap: 2px; padding: 3px; background: #EAF1F7;').replace('flex: 1; height: 44px', 'flex: 1; height: 40px; padding: 0 12px')),
    '<sc-if value="{{{{isBoard}}}}" hint-placeholder-val="{{{{ false }}}}">' + srow('snowboarding', '#DCE8F5', '#1F5FBF', 'Stance', 'For switch riding stats', seg('stances', 'Stance').replace('display: flex; gap: 4px; padding: 4px; background: #fff;', 'display: flex; gap: 2px; padding: 3px; background: #EAF1F7;').replace('flex: 1; height: 44px', 'flex: 1; height: 40px; padding: 0 12px')) + '</sc-if>',
    srow('straighten', '#DCE8F5', '#1F5FBF', 'Units', None, seg('units', 'Units').replace('display: flex; gap: 4px; padding: 4px; background: #fff;', 'display: flex; gap: 2px; padding: 3px; background: #EAF1F7;').replace('flex: 1; height: 44px', 'flex: 1; height: 40px; padding: 0 12px'), last=True)])}

{group('RECORDING', [
    srow('route', '#E3F3E8', '#1E8C45', 'Split runs and lifts on its own', 'Off: tap Start and Stop for each run', sw('auto', 'Split runs and lifts on its own')),
    srow('flight_takeoff', '#E3F3E8', '#1E8C45', 'Smallest jump', 'Shorter air is ignored', '<span style="display: flex; align-items: center; gap: 6px"><button onClick="{{{{airDown}}}}" aria-label="Less airtime" style="width: 44px; height: 44px; border: 0; border-radius: 50%; background: #EAF1F7; display: flex; align-items: center; justify-content: center">' + icon('remove', 18) + f'</button><span style="{NUM}; font-size: 18px; min-width: 40px; text-align: center">{{{{{{{{minAir}}}}}}}}</span><button onClick="{{{{airUp}}}}" aria-label="More airtime" style="width: 44px; height: 44px; border: 0; border-radius: 50%; background: #EAF1F7; display: flex; align-items: center; justify-content: center">' + icon('add', 18) + '</button></span>'),
    '<sc-if value="{{{{hasBaro}}}}" hint-placeholder-val="{{{{ true }}}}">' + srow('compress', '#E3F3E8', '#1E8C45', 'Barometer', 'Used for altitude and jump height', '<span style="font-size: 12px; font-weight: 800; color: #17703A; background: #E3F3E8; border-radius: 10px; padding: 4px 8px">Found</span>') + '</sc-if>'
    + '<sc-if value="{{{{noBaro}}}}" hint-placeholder-val="{{{{ false }}}}">' + srow('compress', '#EAF1F7', MUTED, 'Barometer', 'Not on this phone. Altitude comes from map elevation data, jump height from airtime only.', '<span style="font-size: 12px; font-weight: 800; color: #51606F; background: #EAF1F7; border-radius: 10px; padding: 4px 8px; white-space: nowrap">Not found</span>') + '</sc-if>',
    srow('verified_user', '#E3F3E8', '#1E8C45', 'Permissions', 'Location all the time, notifications, battery', '<span style="font-size: 12px; font-weight: 800; color: #17703A; background: #E3F3E8; border-radius: 10px; padding: 4px 8px">All set</span>'),
    srow('vibration', '#EDE7FB', '#5B3FC4', 'Powder sensor', 'Experimental. Asks after soft, smooth runs', sw('powder', 'Powder sensor'), last=True)])}

{group('PRIVACY', [
    srow('share_location', '#FBF1D6', '#B08A00', 'Live location', 'Chosen friends, ends at Stop', '<span style="font-size: 13px; font-weight: 700; color: ' + MUTED + '">Ask each day</span>' + CHEV),
    srow('leaderboard', '#FBF1D6', '#B08A00', 'Resort leaderboards', 'Your day totals show on public boards', sw('boards', 'Resort leaderboards')),
    '<a href="Crew.dc.html" style="display: block; text-decoration: none; color: inherit">' + srow('group', '#FBF1D6', '#B08A00', 'Friends', '4 friends, 1 request', CHEV, last=True) + '</a>'])}

{group('DATA', [
    srow('download_for_offline', '#DCE8F5', '#1F5FBF', 'Offline pistes', 'Saved for [RESORT]', '<button style="height: 34px; padding: 0 12px; border: 0; border-radius: 10px; background: #EAF1F7; font: 700 12px Manrope, sans-serif; color: ' + INK + '">Manage</button>'),
    srow('ios_share', '#DCE8F5', '#1F5FBF', 'Export all days', 'GPX files, for Strava and other apps', CHEV),
    srow('delete', '#FBE3E4', '#B3261E', '<span style="color: #B3261E">Delete all my data</span>', 'Tracks on this phone and your account', CHEV, last=True)])}

{group('ABOUT', [
    srow('info', '#EAF1F7', INK, 'Balise 0.1.0', 'Map data © OpenStreetMap contributors, OpenSnowMap. Weather from Open-Meteo.', ''),
    srow('policy', '#EAF1F7', INK, 'Privacy policy', None, CHEV, last=True)])}

<button style="height: 52px; margin-bottom: 24px; border: 0; border-radius: 18px; background: #fff; color: #B3261E; font: 800 15px Manrope, sans-serif; display: flex; align-items: center; justify-content: center; gap: 8px; box-shadow: 0 2px 8px rgba(16,42,74,0.1)">{icon('logout', 22, '#B3261E')}Sign out</button>
"""
settings_js = """class Component extends DCLogic {
  constructor(props) { super(props); this.state = { sport: 'Ski', stance: 'Regular', unit: 'Metric', auto: true, powder: true, boards: false, air: 0.2 }; }
  renderVals() {
    const st = this.state;
    """ + SEG_JS + """
    const sw = (key) => ({ on: st[key], bg: st[key] ? '#1E8C45' : '#7A8B9C', side: st[key] ? 'flex-end' : 'flex-start', flip: () => this.setState({ [key]: !st[key] }) });
    return {
      sports: seg(['Ski', 'Board'], 'sport'), stances: seg(['Regular', 'Goofy'], 'stance'), units: seg(['Metric', 'Imperial'], 'unit'),
      isBoard: st.sport === 'Board',
      hasBaro: (this.props.barometer ?? 'found') === 'found', noBaro: this.props.barometer === 'missing',
      auto: sw('auto'), powder: sw('powder'), boards: sw('boards'),
      minAir: st.air.toFixed(1) + ' s',
      airDown: () => this.setState({ air: Math.max(0.1, Math.round((st.air - 0.1) * 10) / 10) }),
      airUp: () => this.setState({ air: Math.min(0.5, Math.round((st.air + 0.1) * 10) / 10) })
    };
  }
}"""
page("Settings.dc.html", "Balise — settings", settings_body, settings_js, "", '{"barometer":{"editor":"enum","options":["found","missing"],"default":"found"},"$preview":{"width":390,"height":1680}}', height=1680, show_nav=False)


# ---------- ONBOARDING ----------
def ob_page():
    btn_primary = f"height: 56px; border: 0; border-radius: 18px; background: {INK}; color: #fff; font: 800 16px Manrope, sans-serif; display: flex; align-items: center; justify-content: center; gap: 8px; box-shadow: 0 8px 20px rgba(15,27,42,0.25); text-decoration: none"
    btn_soft = f"height: 56px; border: 0; border-radius: 18px; background: #fff; color: {INK}; font: 700 15px Manrope, sans-serif; display: flex; align-items: center; justify-content: center; gap: 10px; box-shadow: 0 2px 8px rgba(16,42,74,0.12)"
    hill = """
<svg width="100%" height="100%" viewBox="0 0 358 400" preserveAspectRatio="xMidYMax slice" role="img" aria-label="Mountain with four pistes in green, blue, red and black" style="display: block">
  <rect width="358" height="400" fill="#1F5FBF"/>
  <circle cx="282" cy="78" r="34" fill="#F2C200"/>
  <path d="M0 210 L70 120 L120 170 L190 70 L250 150 L300 110 L358 170 L358 400 L0 400 Z" fill="#5E8DD6"/>
  <path d="M0 250 L60 200 L150 110 L220 190 L290 150 L358 210 L358 400 L0 400 Z" fill="#9DB9E8"/>
  <path d="M0 300 L90 220 L170 150 L250 230 L358 260 L358 400 L0 400 Z" fill="#F7FAFC"/>
  <path d="M170 150 L180 158 L168 166 L180 172" fill="none" stroke="#DDE7EE" stroke-width="3"/>
  <path d="M166 160 C140 220 110 260 60 330" fill="none" stroke="#1E8C45" stroke-width="5" stroke-linecap="round"/>
  <path d="M170 162 C160 230 150 290 130 380" fill="none" stroke="#1F5FBF" stroke-width="5" stroke-linecap="round"/>
  <path d="M174 160 C200 220 220 270 230 370" fill="none" stroke="#D7262E" stroke-width="5" stroke-linecap="round"/>
  <path d="M178 156 C230 200 280 250 320 330" fill="none" stroke="#111" stroke-width="5" stroke-linecap="round"/>
  <path d="M40 400 L150 180" fill="none" stroke="#B08A00" stroke-width="2" stroke-dasharray="5 5"/>
  <g font-family="Barlow Condensed, sans-serif" font-weight="800" font-size="16" fill="#fff" text-anchor="middle">
    <circle cx="74" cy="312" r="15" fill="#1E8C45"/><text x="74" y="318">3</text>
    <circle cx="136" cy="350" r="15" fill="#1F5FBF"/><text x="136" y="356">8</text>
    <circle cx="226" cy="330" r="15" fill="#D7262E"/><text x="226" y="336">12</text>
    <circle cx="306" cy="306" r="15" fill="#111"/><text x="306" y="312">21</text>
  </g>
</svg>"""
    body = f"""
<div style="width: 390px; height: 844px; position: relative; overflow: hidden; background: {GROUND}; color: {INK}; font-family: Manrope, sans-serif; box-sizing: border-box; padding: 20px 16px 24px; display: flex; flex-direction: column; gap: 16px">
  <div style="display: flex; justify-content: space-between; align-items: center; height: 44px">
    <div style="display: flex; gap: 6px" aria-label="Step {{{{stepNo}}}} of 4">
      <sc-for list="{{{{dots}}}}" as="d" hint-placeholder-count="4"><span style="height: 8px; border-radius: 4px; width: {{{{d.w}}}}; background: {{{{d.c}}}}"></span></sc-for>
    </div>
    <sc-if value="{{{{canBack}}}}" hint-placeholder-val="{{{{ false }}}}">
      <button onClick="{{{{back}}}}" style="height: 44px; padding: 0 12px; border: 0; background: transparent; font: 700 14px Manrope, sans-serif; color: {MUTED}; display: flex; align-items: center; gap: 4px">{icon('arrow_back', 18, MUTED)}Back</button>
    </sc-if>
  </div>

  <sc-if value="{{{{s0}}}}" hint-placeholder-val="{{{{ true }}}}">
    <div style="flex: 1; min-height: 0; display: flex; flex-direction: column; gap: 18px; animation: rise .4s ease both">
      <div style="flex: 1; min-height: 0; border-radius: 28px; overflow: hidden; box-shadow: 0 14px 30px rgba(31,95,191,0.3)">{hill}</div>
      <div style="display: flex; flex-direction: column; gap: 8px; padding: 0 4px">
        <span style="{NUM}; font-size: 22px; letter-spacing: 3px; color: #1F5FBF">BALISE</span>
        <h1 style="margin: 0; {NUM}; font-size: 40px; line-height: 1; text-wrap: balance">Press Start at the first lift. Balise logs the rest.</h1>
        <p style="margin: 0; font-size: 15px; line-height: 1.45; color: {MUTED}">Runs and lifts split on their own, each run gets its piste name, and jumps are timed from the phone in your pocket.</p>
      </div>
    </div>
  </sc-if>

  <sc-if value="{{{{s1}}}}" hint-placeholder-val="{{{{ false }}}}">
    <div style="flex: 1; min-height: 0; display: flex; flex-direction: column; gap: 14px; animation: rise .4s ease both">
      <div style="position: relative; flex: 1; min-height: 200px; border-radius: 28px; overflow: hidden; background: #DDE7EE; box-shadow: 0 10px 24px rgba(16,42,74,0.14)">
        <svg width="100%" height="100%" viewBox="0 0 358 230" preserveAspectRatio="xMidYMid slice" aria-hidden="true" style="display: block">
          <path d="M40 0 C60 80 30 150 70 230" fill="none" stroke="#1E8C45" stroke-width="5" stroke-linecap="round" opacity="0.5"/>
          <path d="M170 0 C200 60 150 120 190 170 S180 210 200 230" fill="none" stroke="#D7262E" stroke-width="5" stroke-linecap="round" opacity="0.5"/>
          <path d="M310 0 C290 80 320 150 290 230" fill="none" stroke="#111" stroke-width="5" stroke-linecap="round" opacity="0.35"/>
          <path d="M250 0 L120 230" fill="none" stroke="#B08A00" stroke-width="2" stroke-dasharray="5 5"/>
        </svg>
        <span style="position: absolute; left: 140px; top: 50px; width: 40px; height: 40px; border-radius: 50%; background: #1E8C45; color: #fff; border: 3px solid #fff; box-sizing: border-box; box-shadow: 0 4px 10px rgba(16,42,74,0.3); display: flex; align-items: center; justify-content: center; font-size: 14px; font-weight: 800">M</span>
        <span style="position: absolute; left: 44px; top: 120px; width: 40px; height: 40px; border-radius: 50%; background: #1F5FBF; color: #fff; border: 3px solid #fff; box-sizing: border-box; box-shadow: 0 4px 10px rgba(16,42,74,0.3); display: flex; align-items: center; justify-content: center; font-size: 14px; font-weight: 800">J</span>
        <span style="position: absolute; left: 262px; top: 36px; width: 40px; height: 40px; border-radius: 50%; background: #5B3FC4; color: #fff; border: 3px solid #fff; box-sizing: border-box; box-shadow: 0 4px 10px rgba(16,42,74,0.3); display: flex; align-items: center; justify-content: center; font-size: 14px; font-weight: 800">L</span>
        <span style="position: absolute; left: 176px; top: 136px; height: 40px; padding: 0 12px; border-radius: 20px; background: {INK}; color: #fff; border: 3px solid #fff; box-sizing: border-box; box-shadow: 0 4px 10px rgba(16,42,74,0.3); display: flex; align-items: center; font-size: 14px; font-weight: 800">You</span>
      </div>
      <h1 style="margin: 0; {NUM}; font-size: 36px; line-height: 1; text-wrap: balance">Sign in to ride with your crew</h1>
      <p style="margin: 0; font-size: 14px; line-height: 1.45; color: {MUTED}">Friends see you on the map, and your days count on the leaderboards.</p>
      <div style="display: flex; flex-direction: column; gap: 10px">
        <button onClick="{{{{next}}}}" style="{btn_soft}">{icon('account_circle', 24, '#1F5FBF')}Continue with Google</button>
        <button onClick="{{{{next}}}}" style="{btn_soft}">{icon('mail', 24, '#1F5FBF')}Continue with email</button>
      </div>
      <div style="{CARD}; padding: 14px; display: flex; gap: 12px; align-items: flex-start">
        {bubble('lock', '#E3F3E8', '#1E8C45', 40, 22)}
        <span style="font-size: 13px; line-height: 1.45; color: {MUTED}"><b style="color: {INK}">Your tracks stay on this phone.</b> Only day totals, and your live spot when you switch it on, go to the server.</span>
      </div>
    </div>
  </sc-if>

  <sc-if value="{{{{s2}}}}" hint-placeholder-val="{{{{ false }}}}">
    <div style="flex: 1; min-height: 0; display: flex; flex-direction: column; gap: 14px; animation: rise .4s ease both">
      <h1 style="margin: 0; {NUM}; font-size: 40px; line-height: 1">What do you ride?</h1>
      <p style="margin: 0; font-size: 15px; color: {MUTED}">You can switch every morning on the Live screen.</p>
      <div style="flex: 1; min-height: 0; display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); grid-template-rows: minmax(0, 1fr); gap: 12px">
        <sc-for list="{{{{sports}}}}" as="o" hint-placeholder-count="2">
          <button onClick="{{{{o.pick}}}}" aria-pressed="{{{{o.on}}}}" style="height: 100%; min-height: 200px; border: 3px solid {{{{o.bd}}}}; border-radius: 22px; background: {{{{o.bg}}}}; color: {{{{o.fg}}}}; box-shadow: 0 6px 18px rgba(16,42,74,0.1); display: flex; flex-direction: column; align-items: center; justify-content: center; gap: 10px; font: 800 17px Manrope, sans-serif">
            <span class="i" aria-hidden="true" style="font-size: 120px; font-variation-settings: 'FILL' 1">{{{{o.ic}}}}</span>{{{{o.label}}}}
          </button>
        </sc-for>
      </div>
      <sc-if value="{{{{isBoard}}}}" hint-placeholder-val="{{{{ false }}}}">
        <div style="display: flex; flex-direction: column; gap: 8px">
          <span style="{CAP}">STANCE</span>
          {seg('stances', 'Stance')}
        </div>
      </sc-if>
      <div style="display: flex; flex-direction: column; gap: 8px">
        <span style="{CAP}">UNITS</span>
        {seg('units', 'Units')}
      </div>
    </div>
  </sc-if>

  <sc-if value="{{{{s3}}}}" hint-placeholder-val="{{{{ false }}}}">
    <div style="flex: 1; min-height: 0; display: flex; flex-direction: column; gap: 14px; animation: rise .4s ease both">
      <div style="flex: 1; min-height: 150px; position: relative; border-radius: 28px; background: #1F5FBF; box-shadow: 0 14px 30px rgba(31,95,191,0.3); display: flex; align-items: center; justify-content: center; overflow: hidden">
        <span style="position: absolute; width: 220px; height: 220px; border-radius: 50%; background: rgba(255,255,255,0.08)"></span>
        <span style="position: absolute; width: 150px; height: 150px; border-radius: 50%; background: rgba(255,255,255,0.1)"></span>
        {icon('screen_lock_portrait', 84, '#fff')}
        <span style="position: absolute; left: 44px; top: 30px">{bubble('location_on', '#fff', '#1F5FBF', 48, 26)}</span>
        <span style="position: absolute; right: 44px; top: 46px">{bubble('notifications', '#fff', '#B08A00', 48, 26)}</span>
        <span style="position: absolute; left: 84px; bottom: 22px">{bubble('battery_charging_full', '#fff', '#1E8C45', 48, 26)}</span>
      </div>
      <h1 style="margin: 0; {NUM}; font-size: 40px; line-height: 1">Before your first run</h1>
      <p style="margin: 0; font-size: 15px; line-height: 1.45; color: {MUTED}">Tracking keeps running with the screen off and the phone in your jacket.</p>
      <sc-for list="{{{{perms}}}}" as="q" hint-placeholder-count="3">
        <div style="{CARD}; padding: 14px; display: flex; align-items: center; gap: 12px">
          <span style="width: 44px; height: 44px; border-radius: 50%; background: {{{{q.tint}}}}; display: flex; align-items: center; justify-content: center; flex-shrink: 0"><span class="i" aria-hidden="true" style="font-size: 24px; color: {{{{q.col}}}}; font-variation-settings: 'FILL' 1">{{{{q.ic}}}}</span></span>
          <span style="flex: 1; display: flex; flex-direction: column; gap: 2px"><span style="font-weight: 800; font-size: 14px">{{{{q.title}}}}</span><span style="font-size: 12px; line-height: 1.4; color: {MUTED}">{{{{q.why}}}}</span></span>
          <button onClick="{{{{q.allow}}}}" aria-label="{{{{q.aria}}}}" style="height: 44px; min-width: 72px; border: 0; border-radius: 12px; font: 800 13px Manrope, sans-serif; background: {{{{q.bbg}}}}; color: {{{{q.bfg}}}}; display: flex; align-items: center; justify-content: center; gap: 4px"><span class="i" aria-hidden="true" style="font-size: 18px">{{{{q.bic}}}}</span>{{{{q.blabel}}}}</button>
        </div>
      </sc-for>
      <div style="border-radius: 20px; padding: 14px; background: #DCE8F5; display: flex; gap: 12px; align-items: flex-start">
        {icon('download_for_offline', 26, '#1F5FBF')}
        <span style="font-size: 13px; line-height: 1.45; color: {INK}"><b>Works without signal.</b> When you press Start, the resort's pistes download, so runs get their names even with no coverage at the top.</span>
      </div>
    </div>
  </sc-if>

  <sc-if value="{{{{notLast}}}}" hint-placeholder-val="{{{{ true }}}}">
    <button onClick="{{{{next}}}}" style="{btn_primary}; {{{{nextStyle}}}}">{{{{nextLabel}}}}{icon('arrow_forward', 22)}</button>
  </sc-if>
  <sc-if value="{{{{isLast}}}}" hint-placeholder-val="{{{{ false }}}}">
    <a href="Main.dc.html" style="{btn_primary}">{icon('play_arrow', 24, '#fff')}Start riding</a>
  </sc-if>
</div>"""
    js = """class Component extends DCLogic {
  constructor(props) { super(props); this.state = { step: 0, sport: 'Ski', stance: 'Regular', unit: 'Metric', granted: {} }; }
  renderVals() {
    const st = this.state;
    """ + SEG_JS + """
    const perms = [
      ['loc', 'location_on', '#DCE8F5', '#1F5FBF', 'Location, all the time', 'Needed to split runs and lifts while the phone is locked.'],
      ['ntf', 'notifications', '#FBF1D6', '#8A6C00', 'Notifications', 'Shows that a day is recording, with a stop button.'],
      ['bat', 'battery_charging_full', '#E3F3E8', '#1E8C45', 'No battery limits', 'Stops Android from pausing the recording at lunch.']
    ].map(([id, ic, tint, col, title, why]) => {
      const ok = !!st.granted[id];
      return { ic, tint, col, title, why, aria: ok ? title + ' is on' : 'Allow ' + title, blabel: ok ? 'On' : 'Allow', bic: ok ? 'check' : 'add',
        bbg: ok ? '#E3F3E8' : '#0F1B2A', bfg: ok ? '#17703A' : '#fff', allow: () => this.setState({ granted: { ...st.granted, [id]: true } }) };
    });
    const sports = [['Ski', 'downhill_skiing'], ['Snowboard', 'snowboarding']].map(([label, ic]) => {
      const on = st.sport === label;
      return { label, ic, on, bg: on ? '#0F1B2A' : '#fff', fg: on ? '#fff' : '#0F1B2A', bd: on ? '#0F1B2A' : '#fff', pick: () => this.setState({ sport: label }) };
    });
    const n = st.step;
    return {
      s0: n === 0, s1: n === 1, s2: n === 2, s3: n === 3, stepNo: n + 1,
      notLast: n < 3, isLast: n === 3, canBack: n > 0,
      nextLabel: ['Get started', 'Skip for now', 'Continue'][n] || '', nextStyle: n === 1 ? 'background: transparent; color: #0F1B2A; box-shadow: none' : '',
      next: () => this.setState({ step: Math.min(3, n + 1) }), back: () => this.setState({ step: Math.max(0, n - 1) }),
      dots: [0, 1, 2, 3].map((i) => ({ w: i === n ? '28px' : '8px', c: i <= n ? '#0F1B2A' : '#7A8997' })),
      sports, isBoard: st.sport === 'Snowboard',
      stances: seg(['Regular', 'Goofy'], 'stance'),
      units: seg(['Metric', 'Imperial'], 'unit'),
      perms
    };
  }
}"""
    html = (OUT / "Main.dc.html").read_text()
    head = html.split("<x-dc>")[0]
    helmet = html.split("<helmet>")[1].split("</helmet>")[0]
    out = (head.replace("Balise — live recording", "Balise — onboarding") + "<x-dc>\n<helmet>" + helmet + "</helmet>\n" + body +
           "\n</x-dc>\n<script type=\"text/x-dc\" data-dc-script data-props='{\"$preview\":{\"width\":390,\"height\":844}}'>\n" + js + "\n</script>\n</body>\n</html>\n")
    (OUT / "Onboarding.dc.html").write_text(out)


ob_page()
print("ok")
