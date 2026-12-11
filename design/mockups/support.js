// Local preview stub of the Design canvas runtime: supports {{holes}}, sc-for, sc-if, onX handlers, setState.
// shortcut: covers only the template subset Balise mockups use; the real runtime ships with the canvas.
(function () {
  class DCLogic { constructor(props) { this.props = props || {}; this.state = {}; }
    setState(p) { this.state = { ...this.state, ...(typeof p === 'function' ? p(this.state) : p) }; window.__dcRender(); } }
  window.DCLogic = DCLogic;
  const look = (scope, path) => {
    path = path.trim();
    if (path === 'true') return true; if (path === 'false') return false;
    if (/^-?\d+(\.\d+)?$/.test(path)) return Number(path);
    return path.split('.').reduce((o, k) => (o == null ? undefined : o[k]), scope);
  };
  const HOLE = /\{\{([^}]+)\}\}/g;
  const interp = (s, scope) => s.replace(HOLE, (_, p) => { const v = look(scope, p); return v == null ? '' : String(v); });
  function proc(node, scope) {
    if (node.nodeType === 3) { if (HOLE.test(node.data)) { HOLE.lastIndex = 0; node.data = interp(node.data, scope); } HOLE.lastIndex = 0; return [node]; }
    if (node.nodeType !== 1) return [node];
    const tag = node.tagName.toLowerCase();
    if (tag === 'sc-for') {
      const list = look(scope, node.getAttribute('list').replace(/[{}]/g, '')) || [];
      const as = node.getAttribute('as'); const out = [];
      list.forEach((item, i) => { for (const c of node.childNodes) out.push(...proc(c.cloneNode(true), { ...scope, [as]: item, $index: i })); });
      return out;
    }
    if (tag === 'sc-if') {
      if (!look(scope, node.getAttribute('value').replace(/[{}]/g, ''))) return [];
      const out = []; for (const c of [...node.childNodes]) out.push(...proc(c.cloneNode(true), scope)); return out;
    }
    for (const a of [...node.attributes]) {
      const m = a.value.match(/^\{\{([^}]+)\}\}$/);
      if (/^on[A-Z]/.test(a.name) || /^on[a-z]+$/.test(a.name) && m) {
        const fn = m && look(scope, m[1]); node.removeAttribute(a.name);
        if (typeof fn === 'function') (node.__h ||= {})[a.name.slice(2).toLowerCase()] = fn;
      } else if (a.value.includes('{{')) node.setAttribute(a.name, interp(a.value, scope));
    }
    const kids = [...node.childNodes]; node.replaceChildren();
    for (const c of kids) node.append(...proc(c, scope));
    return [node];
  }
  // Patch the live DOM in place so CSS animations do not restart on every setState.
  const bind = (n) => { if (n.nodeType !== 1) return; n.__b = n.__h || {}; for (const e in n.__b) n.addEventListener(e, n.__b[e]); n.childNodes.forEach(bind); };
  function morph(o, n) {
    if (o.nodeType !== n.nodeType || o.nodeName !== n.nodeName) { bind(n); o.replaceWith(n); return; }
    if (o.nodeType !== 1) { if (o.data !== n.data) o.data = n.data; return; }
    for (const a of [...o.attributes]) if (!n.hasAttribute(a.name)) o.removeAttribute(a.name);
    for (const a of n.attributes) if (o.getAttribute(a.name) !== a.value) o.setAttribute(a.name, a.value);
    for (const e in o.__b || {}) o.removeEventListener(e, o.__b[e]);
    o.__b = n.__h || {}; for (const e in o.__b) o.addEventListener(e, o.__b[e]);
    patch(o, [...n.childNodes]);
  }
  function patch(parent, kids) {
    const old = [...parent.childNodes];
    kids.forEach((k, i) => { if (old[i]) morph(old[i], k); else { bind(k); parent.append(k); } });
    old.slice(kids.length).forEach((o) => o.remove());
  }
  document.addEventListener('DOMContentLoaded', () => {
    const x = document.querySelector('x-dc');
    const helmet = x.querySelector('helmet');
    if (helmet) { for (const c of [...helmet.childNodes]) document.head.append(c); helmet.remove(); }
    const tpl = [...x.childNodes].map((n) => n.cloneNode(true));
    const src = document.querySelector('script[data-dc-script]');
    const props = {}; const decl = JSON.parse(src.getAttribute('data-props') || '{}');
    for (const k in decl) if (decl[k] && 'default' in decl[k]) props[k] = decl[k].default;
    const q = new URLSearchParams(location.search); for (const [k, v] of q) props[k] = v;
    const Component = new Function('DCLogic', src.textContent + '\nreturn Component;')(DCLogic);
    const comp = new Component(props);
    window.__dc = comp;
    window.__dcRender = () => {
      const vals = comp.renderVals();
      const out = []; for (const n of tpl) out.push(...proc(n.cloneNode(true), vals));
      patch(x, out);
    };
    window.__dcRender();
    if (comp.componentDidMount) comp.componentDidMount();
  });
})();
