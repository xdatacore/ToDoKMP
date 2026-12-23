// DOM and Web API adapters for Kotlin/Wasm. Only static assets go to the service worker.
const byId = (id) => document.getElementById(id);
const query = new URLSearchParams(location.search);
const key = 'xdc-signed-in';
let dispatch,
  incoming,
  lastRead = 0;
const lang =
  (query.get('lang') || (document.cookie.includes('todo_lang=en') ? 'en' : 'es')) === 'en' ? 'en' : 'es';
document.documentElement.lang = lang;
document.cookie = 'todo_lang=' + lang + '; SameSite=Strict; Max-Age=31536000; Path=/; Secure';
if (location.hostname === 'todokmp-4691f.firebaseapp.com') {
  location.replace(
    'https://todokmp-4691f.web.app/?lang=' + lang + (query.get('files') === '1' ? '&files=1' : ''),
  );
}
const dialog = byId('dialog');
const hint = () => {
  try {
    return localStorage.getItem(key) || '';
  } catch {
    return '';
  }
};
const bridge = {
  mount(fn) {
    dispatch = fn;
    document.addEventListener('submit', (e) => {
      e.preventDefault();
      fn(e.target.dataset.action, '');
    });
    document.addEventListener('click', (e) => {
      const button = e.target.closest('button[data-action]');
      if (button) fn(button.dataset.action, button.value);
    });
    document.addEventListener('input', (e) => {
      const el = e.target;
      if (el.id === 'q') fn('search', el.value);
      if (el.id === 'draft') byId('compose').classList.toggle('typing', !!el.value.trim());
    });
    document.addEventListener('change', async (e) => {
      const el = e.target;
      if (el.id === 'kind' || el.id === 'incoming') fn(el.id, el.value);
      if (el.id === 'repeat') byId('due').required = el.value !== '0';
      if (el.id !== 'upload') return;
      const file = el.files[0];
      if (!file) return;
      incoming = '';
      try {
        if (!/\.(csv|json)$/i.test(file.name) || file.size > (/\.json$/i.test(file.name) ? 16 : 5) * 1048576)
          throw Error();
        incoming = await file.text();
      } catch {}
      if (el.isConnected && dialog.open && el.files[0] === file) fn('file', file.name);
      incoming = '';
    });
    dialog.oncancel = (e) => {
      e.preventDefault();
      fn('close', '');
    };
    addEventListener('keydown', (e) => {
      if (e.key === 'Escape' && !dialog.open) fn('escape', '');
    });
    addEventListener('storage', (e) => {
      if (!e.key || e.key === key) location.reload();
    });
    const sync = (mode) => {
      if (
        navigator.onLine &&
        !document.hidden &&
        !dialog.open &&
        !byId('draft')?.value &&
        !byId('q') &&
        Date.now() - lastRead > 60000
      )
        fn('sync', mode);
    };
    setInterval(() => sync('timer'), 120000);
    document.addEventListener('visibilitychange', () => sync('visible'));
    addEventListener('online', () => sync('online'));
  },
  read(id) {
    if (id === 'visibility') return byId('password').type;
    if (id === 'lang') return lang;
    if (id === 'hint') return hint();
    if (id === 'content') return incoming || '';
    if (id === 'files') return query.get('files') || '';
    const el = byId(id);
    return el?.type === 'checkbox' ? (el.checked ? '1' : '') : (el?.value ?? '');
  },
  put(id, value) {
    switch (id) {
      case 'hint':
        try {
          if (value) localStorage.setItem(key, '1');
          else localStorage.removeItem(key);
        } catch {}
        break;
      case 'title':
        document.title = value;
        break;
      case 'focus':
        byId(value)?.focus();
        break;
      case 'copy':
        navigator.clipboard
          ?.writeText(value)
          .then(() => dispatch('copied', ''))
          .catch(() => dispatch('copyFailed', ''));
        break;
      case 'busy':
        document.body.setAttribute('aria-busy', value);
        break;
      case 'show':
        byId('password').type = value;
        byId('reveal')?.setAttribute('aria-pressed', String(value === 'text'));
        break;
      case 'files':
        query.delete('files');
        history.replaceState(null, '', '/?lang=' + lang);
        break;
      case 'drawer':
        document.querySelector('aside')?.classList.toggle('shown', !!value);
        document.querySelector('.desk')?.toggleAttribute('inert', !!value);
        document.querySelector('.backdrop')?.toggleAttribute('hidden', !value);
        break;
      case 'dialog':
        if (!value) dialog.close();
        dialog.innerHTML = value;
        if (value && !dialog.open) dialog.showModal();
        break;
      case 'root':
      case 'results':
      case 'preview':
      case 'seeds':
        byId(id).innerHTML = value;
        break;
      case 'name':
        byId(id).value = value;
        break;
      default:
        if (byId(id)) byId(id).textContent = value;
    }
  },
  date(offset) {
    const d = new Date();
    d.setDate(d.getDate() + offset);
    return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
  },
  async send(path, body, access, done) {
    const request = async () => {
      const headers = { 'X-Token-Transport': 'cookie' };
      if (access) headers.Authorization = 'Bearer ' + access;
      if (body) headers['Content-Type'] = 'application/json';
      if (path === 'me/lists' && !body) lastRead = Date.now();
      const controller = new AbortController();
      const timer = setTimeout(() => controller.abort(), 20000);
      try {
        const r = await fetch('https://api.xdatacore.com/api/' + path, {
          method: body ? 'POST' : 'GET',
          headers,
          body: body || undefined,
          credentials: 'include',
          redirect: 'error',
          cache: 'no-store',
          signal: controller.signal,
        });
        return [r.status, await r.text()];
      } finally {
        clearTimeout(timer);
      }
    };
    let result;
    try {
      result =
        path.startsWith('auth/') && navigator.locks
          ? await navigator.locks.request('xdc-cookie-refresh', request)
          : await request();
    } catch {
      result = [0, ''];
    }
    done(...result);
  },
  download(name, text) {
    const a = document.createElement('a');
    a.href = URL.createObjectURL(
      new Blob([text], { type: name.endsWith('.csv') ? 'text/csv;charset=utf-8' : 'application/json' }),
    );
    a.download = name;
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 30000);
  },
};
window.todo = bridge;
if ('serviceWorker' in navigator && location.protocol === 'https:')
  navigator.serviceWorker.register('/sw.js').catch(() => {});
import('./ToDoKMP-webApp.mjs').catch(() => {
  byId('root').textContent =
    lang === 'es'
      ? 'No se pudo cargar ToDoKMP. Revisa la conexión y usa un navegador actualizado.'
      : 'Unable to load ToDoKMP. Check your connection and use a current browser.';
});
