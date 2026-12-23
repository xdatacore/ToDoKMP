const { chromium } = require('playwright');
const assert = require('node:assert/strict');
const base = 'https://todokmp-4691f.web.app';

(async () => {
  const browser = await chromium.launch({ channel: 'chrome', headless: true });
  const ctx = await browser.newContext({
    serviceWorkers: 'block',
    viewport: { width: 390, height: 844 },
    locale: 'es-CR',
  });
  const errors = [];
  let active = 0,
    peak = 0,
    rotations = 0;
  const today = new Date().toLocaleDateString('sv-SE');
  const task = (id, title, favorite = false, completed = false) => ({
    id,
    title,
    notes: '',
    quantity: '',
    repeatDays: 0,
    assignee: null,
    due: today,
    favorite,
    completed,
  });
  const lists = ['Compras', 'Viaje', 'Casa'].map((title, i) => ({
    title,
    id: 'b' + i,
    kind: ['shopping', 'travel', 'home'][i],
    owner: true,
    shared: i === 1,
    revision: 1,
    expiresAt: '2027-04-20T20:00:00Z',
    items: [
      [task('1', 'Comprar fruta')],
      [task('2', 'Reservar alojamiento', true), task('3', 'Revisar maleta', false, true)],
      [],
    ][i],
  }));
  const tokens = {
    accessToken: 'synthetic',
    accessTokenExpiresAt: new Date(Date.now() + 600000).toISOString(),
  };
  await ctx.route('https://api.xdatacore.com/**', async (route) => {
    const req = route.request(),
      p = new URL(req.url()).pathname;
    const data = req.postDataJSON();
    if (p === '/api/auth/login') assert.equal(data.email, 'prueba@example.test');
    if (p === '/api/me/lists' && data) assert.ok(data.kind && data.title && Array.isArray(data.items));
    const reply = (json, h = {}) =>
      route.fulfill({
        json,
        headers: { ...h, 'access-control-allow-origin': base, 'access-control-allow-credentials': 'true' },
      });
    const makeCookie = (v) => ({
      'set-cookie':
        '__Secure-xdc_todo_refresh=' + v + '; path=/api/auth; secure; httponly; samesite=none; Partitioned',
    });
    if (p === '/api/auth/logout') {
      return reply({}, makeCookie('; Max-Age=0'));
    }
    if (p === '/api/auth/refresh') {
      const cookies = (await req.allHeaders()).cookie || '';
      assert.ok(cookies.includes('__Secure-xdc_todo_refresh=qa'));
      active++;
      peak = Math.max(active, peak);
      rotations++;
      await new Promise((r) => setTimeout(r, 180));
      active--;
      return reply(tokens, makeCookie('qa-rotated'));
    }
    if (p === '/api/auth/login') return reply(tokens, makeCookie('qa-login'));
    if (p === '/api/me')
      return reply({ id: 'demo', displayName: 'Laura M.', email: 'laura@example.test', roles: ['client'] });
    if (p === '/api/me/lists' && req.method() === 'POST') {
      const list = {
        ...data,
        id: 'imported' + lists.length,
        expiresAt: '2027-04-20T20:00:00Z',
        owner: true,
        shared: false,
        revision: 1,
        items: data.items.map((t, i) => ({ ...t, id: 'a' + i })),
      };
      lists.push(list);
      return reply({ list });
    }
    if (p === '/api/me/lists') return reply(lists);
    if (p.startsWith('/api/me/lists/')) {
      const list = lists.find((x) => x.id === p.split('/').pop());
      if (data.action === 'add') list.items.push({ ...task('4', data.item.title), ...data.item });
      if (data.action === 'toggle') {
        const row = list.items.find((x) => x.id === data.itemId);
        row.completed = !row.completed;
      }
      if (data.action === 'edit') list.items = list.items.map((i) => (i.id === data.itemId ? data.item : i));
      list.revision++;
      return reply({ list, code: data.action === 'invite' ? 'TEST-ONLY' : null });
    }
    return route.abort();
  });
  const site = 'webApp/build/site/';
  const fs = require('node:fs');
  const csp = JSON.parse(fs.readFileSync('webApp/firebase.json')).hosting.headers[0].headers[0].value;
  if (!process.env.LIVE_TODO)
    await ctx.route(base + '/**', (route) => {
      const file = new URL(route.request().url()).pathname.slice(1) || 'index.html';
      const ext = file.split('.').pop();
      return route.fulfill({
        path: site + file,
        contentType: {
          html: 'text/html',
          mjs: 'text/javascript',
          js: 'text/javascript',
          wasm: 'application/wasm',
          css: 'text/css',
          webmanifest: 'application/manifest+json',
        }[ext],
        headers: { 'content-security-policy': csp },
      });
    });
  try {
    const page = await ctx.newPage();
    page.setDefaultTimeout(25000);
    page.on('pageerror', (e) => errors.push(e.message));
    page.on('console', (m) => {
      if (m.type() === 'error') errors.push(m.text().slice(0, 150));
    });
    const status = await page.goto(base + '/', { waitUntil: 'domcontentloaded' });
    console.log('status', status.status(), status.headers()['content-security-policy']?.slice(0, 40));
    await page.locator('input[type=email]').fill('prueba@example.test');
    await page.locator('input[name=password]').fill('Local-Fixture#2026');
    await page.getByRole('button', { name: 'Entrar', exact: true }).click();
    await page.getByText('Comprar fruta', { exact: true }).first().waitFor();
    assert.equal((await ctx.cookies()).find((c) => c.name === '__Secure-xdc_todo_refresh').httpOnly, true);
    await page.reload();
    await page.getByText('Comprar fruta', { exact: true }).first().waitFor();
    assert.deepEqual(await page.evaluate(() => Object.keys(localStorage)), ['xdc-signed-in']);
    await page.getByRole('button', { name: /^Men/ }).click();
    assert.equal(rotations, 1);
    const el = (selector) => page.locator(selector);
    const click = (name) => page.getByRole('button', { name, exact: true }).first().click();
    await click('Nueva lista');
    await el('#kind').selectOption('shopping');
    await el('#name').fill('Lista de prueba');
    await click('Guardar');
    await el('.banner h1').filter({ hasText: 'Lista de prueba' }).first().waitFor();
    await el('.task strong').filter({ hasText: 'Leche' }).first().waitFor();
    await el('#draft').fill('<img src=x onerror=alert(1)>');
    await el('#draft').press('Enter');
    await el('.task strong').filter({ hasText: '<img' }).first().waitFor();
    assert.equal(await el('.task img').count(), 0);
    await el('.task').filter({ hasText: 'Leche' }).click();
    await el('#quantity').fill('2 L');
    await click('Guardar');
    await el('.task small').filter({ hasText: '2 L' }).first().waitFor();
    await click('Renovar');
    await el('[data-action=toggle]').first().click();
    await el('summary').waitFor();
    await click('Gestionar y compartir');
    await click('Generar código');
    await el('code').filter({ hasText: 'TEST-ONLY' }).first().waitFor();
    await click('Cerrar');
    await click('Menú');
    await click('Importar y exportar');
    const downloaded = page.waitForEvent('download');
    await click('Descargar plantilla CSV');
    const sample = fs.readFileSync(await (await downloaded).path());
    await el('#upload').setInputFiles({ name: 'ejemplo.csv', mimeType: 'text/csv', buffer: sample });
    await click('Importar como lista privada');
    await el('.banner h1').filter({ hasText: 'ejemplo' }).first().waitFor();
    await click('Menú');
    await click('Importar y exportar');
    const exporting = page.waitForEvent('download');
    await click('Exportar todas en JSON');
    const archive = JSON.parse(fs.readFileSync(await (await exporting).path(), 'utf8'));
    assert.equal(archive.format, 'ToDoKMP-1');
    assert.equal(archive.lists.length, 5);
    assert.ok(archive.lists.every((b) => !b.id && !b.shared && b.items.every((x) => !x.id && !x.assignee)));
    await el('#upload').setInputFiles({ name: 'bad.csv', mimeType: 'text/csv', buffer: Buffer.from('bad') });
    await el('#problem')
      .filter({ hasText: /Revisa/ })
      .first()
      .waitFor();
    await click('Cerrar');
    await click('Menú');
    await el('aside.shown .profile button').click();
    await page.getByRole('button', { name: 'Entrar', exact: true }).waitFor();
    await page.waitForTimeout(250);
    assert.ok(!(await ctx.cookies()).some((c) => c.name === '__Secure-xdc_todo_refresh'));
    assert.deepEqual(errors, []);
    console.log('ToDoKMP Wasm browser checks passed');
  } catch (e) {
    console.log(e.message, errors);
    process.exitCode = 1;
  } finally {
    await browser.close();
  }
})();
