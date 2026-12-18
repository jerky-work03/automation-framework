'use strict';

// ---------- small helpers ----------
const $ = (id) => document.getElementById(id);
const STATUS_LABEL = {
  RUNNING: 'Đang chạy', REPORTING: 'Đang tạo báo cáo', PASSED: 'Pass', FAILED: 'Fail',
  ERROR: 'Lỗi', STOPPED: 'Đã dừng',
};
const FINISHED = new Set(['PASSED', 'FAILED', 'ERROR', 'STOPPED']);
const BROWSER_LABEL = { chrome: 'Chrome', firefox: 'Firefox', edge: 'Edge' };
const MAX_LOG_LINES = 5000;
const STORAGE_KEY = 'runner-ui.form';

async function api(path, options = {}) {
  const headers = { 'X-Runner-UI': '1', ...(options.body ? { 'Content-Type': 'application/json' } : {}) };
  const res = await fetch(path, { ...options, headers });
  const isJson = (res.headers.get('content-type') || '').includes('json');
  const body = isJson ? await res.json() : await res.text();
  if (!res.ok) {
    const errors = (body && body.errors) || [`HTTP ${res.status}`];
    throw Object.assign(new Error(errors.join('\n')), { errors, body });
  }
  return body;
}

function el(tag, attrs = {}, ...children) {
  const node = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs)) {
    if (k === 'class') node.className = v;
    else if (k.startsWith('on')) node.addEventListener(k.slice(2), v);
    else if (v !== undefined && v !== null) node.setAttribute(k, v);
  }
  for (const c of children) if (c !== null && c !== undefined) node.append(c);
  return node;
}

const fmtTime = (iso) => iso ? new Date(iso).toLocaleString('vi-VN', {
  day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit', second: '2-digit',
}) : '';

function fmtDuration(ms) {
  if (ms == null || ms < 0) return '';
  const s = Math.round(ms / 1000);
  return s < 60 ? `${s}s` : `${Math.floor(s / 60)}m ${String(s % 60).padStart(2, '0')}s`;
}

const browserText = (req) => req.suite === 'cross-browser' ? 'Cả 3' : (BROWSER_LABEL[req.browser] || req.browser);

// ---------- state ----------
let options = null;
let selectedBrowser = 'chrome';
let currentRun = null;     // RunRecord shown on the right
let stream = null;         // EventSource of the live run
let timer = null;
let live = { pass: 0, fail: 0, skip: 0 };

// ---------- 1. form ----------
async function loadOptions() {
  options = await api('/api/options');
  $('project').textContent = `📁 ${options.projectRoot}   ·   Maven: ${options.mavenHome}`;
  $('suite').replaceChildren(...options.suites.map((s) => el('option', { value: s.name }, s.name)));
  $('site').replaceChildren(...options.sites.map((s) => el('option', { value: s.name }, s.name)));
  $('browsers').replaceChildren(...options.browsers.map((b) => el('button', {
    type: 'button', 'data-browser': b, 'aria-pressed': 'false', onclick: () => selectBrowser(b),
  }, BROWSER_LABEL[b] || b)));
  $('device').replaceChildren(el('option', { value: '' }, 'Máy tính'),
    ...options.devices.map((d) => el('option', { value: d.id }, `${d.name} (giả lập)`)));
  $('gridUrl').placeholder = options.defaultGridUrl;
  restoreForm();
  refreshForm();
}

function selectBrowser(b) {
  selectedBrowser = b;
  for (const btn of $('browsers').children) btn.setAttribute('aria-pressed', String(btn.dataset.browser === b));
  if (options) refreshForm();
}

function refreshForm() {
  const suite = $('suite').value;
  const suiteInfo = options.suites.find((s) => s.name === suite);
  $('suite-hint').textContent = suiteInfo ? suiteInfo.description : '';

  const site = options.sites.find((s) => s.name === $('site').value);
  $('site-hint').textContent = site && site.baseUrl ? site.baseUrl : '';
  const previousEnv = $('env').value;
  const envs = site ? site.envs : [options.defaultEnv];
  $('env').replaceChildren(...envs.map((e) => el('option', { value: e }, e)));
  $('env').value = envs.includes(previousEnv) ? previousEnv : (envs.includes(options.defaultEnv) ? options.defaultEnv : envs[0]);

  $('site-field').hidden = suite === 'framework';
  $('urls-field').hidden = suite !== 'generic';
  const cross = suite === 'cross-browser';
  for (const btn of $('browsers').children) btn.disabled = cross;
  $('browser-hint').hidden = !cross;
  const noDevice = cross || selectedBrowser === 'firefox';
  if (noDevice) $('device').value = '';
  $('device').disabled = noDevice;
  $('device-hint').hidden = !noDevice;
  $('gridUrl').hidden = !$('grid').checked;
}

function formValue() {
  return {
    suite: $('suite').value,
    site: $('site').value,
    browser: selectedBrowser,
    env: $('env').value,
    headless: $('headless').checked,
    grid: $('grid').checked,
    gridUrl: $('gridUrl').value,
    genericUrls: $('suite').value === 'generic' ? $('genericUrls').value : '',
    device: $('device').value,
  };
}

function saveForm() {
  const { genericUrls, ...rest } = formValue();
  localStorage.setItem(STORAGE_KEY, JSON.stringify({ ...rest, genericUrls: $('genericUrls').value }));
}

function restoreForm() {
  let saved = {};
  try { saved = JSON.parse(localStorage.getItem(STORAGE_KEY)) || {}; } catch { /* ignore */ }
  const pick = (select, value) => {
    if ([...select.options].some((o) => o.value === value)) select.value = value;
  };
  pick($('suite'), saved.suite || 'smoke');
  pick($('site'), saved.site);
  refreshForm();
  pick($('env'), saved.env);
  selectBrowser(options.browsers.includes(saved.browser) ? saved.browser : 'chrome');
  pick($('device'), saved.device || '');
  refreshForm();
  $('headless').checked = saved.headless !== false;
  $('grid').checked = !!saved.grid;
  $('gridUrl').value = saved.gridUrl || '';
  $('genericUrls').value = saved.genericUrls || '';
}

function showFormErrors(errors) {
  showErrorList($('form-errors'), errors);
}

async function onSubmit(event) {
  event.preventDefault();
  showFormErrors(null);
  saveForm();
  $('run-btn').disabled = true;
  if ($('grid').checked) $('run-btn').textContent = '⏳ Đang kiểm tra Grid…';
  try {
    const run = await api('/api/runs', { method: 'POST', body: JSON.stringify(formValue()) });
    await loadHistory();
    showRun(run, { live: true });
  } catch (e) {
    showFormErrors(e.errors || [e.message]);
    if (e.body && e.body.activeRunId) openRun(e.body.activeRunId);
  } finally {
    setRunButton();
  }
}

function setRunButton() {
  const busy = currentRun && !FINISHED.has(currentRun.status);
  $('run-btn').disabled = !!busy;
  $('run-btn').textContent = busy ? '⏳ Đang chạy…' : '▶ Chạy';
}

// ---------- 2. live run + log ----------
function showRun(run, { live: isLive }) {
  closeStream();
  currentRun = run;
  live = { pass: 0, fail: 0, skip: 0 };
  clearLog();
  renderRunHeader();
  renderResult();
  highlightHistory();
  if (isLive) {
    openStream(run.id);
  } else {
    loadFullLog(run.id);
  }
}

async function openRun(id) {
  try {
    const run = await api(`/api/runs/${encodeURIComponent(id)}`);
    showRun(run, { live: !FINISHED.has(run.status) });
  } catch (e) {
    showFormErrors(e.errors || [e.message]);
  }
}

function openStream(id) {
  stream = new EventSource(`/api/runs/${encodeURIComponent(id)}/stream`);
  stream.addEventListener('line', (ev) => appendLog(JSON.parse(ev.data).text));
  stream.addEventListener('status', (ev) => {
    currentRun = JSON.parse(ev.data);
    renderRunHeader();
    renderResult();
    if (FINISHED.has(currentRun.status)) {
      closeStream();
      loadHistory();
    }
  });
  stream.onerror = () => {
    // Server closed the stream (run not live any more) or the dashboard stopped
    closeStream();
    if (currentRun && currentRun.id === id) {
      api(`/api/runs/${encodeURIComponent(id)}`).then((run) => {
        currentRun = run;
        renderRunHeader();
        renderResult();
        if (FINISHED.has(run.status) && $('log').childNodes.length === 0) loadFullLog(id);
        loadHistory();
      }).catch(() => appendLog('⚠ Mất kết nối với dashboard'));
    }
  };
}

function closeStream() {
  if (stream) { stream.close(); stream = null; }
}

async function loadFullLog(id) {
  clearLog();
  try {
    const text = await api(`/api/runs/${encodeURIComponent(id)}/log`);
    const lines = text.split(/\r?\n/);
    if (lines.length && lines[lines.length - 1] === '') lines.pop();
    const start = Math.max(0, lines.length - MAX_LOG_LINES);
    if (start > 0) appendLog(`… (${start} dòng đầu đã ẩn — bấm "Log đầy đủ" để xem hết)`);
    lines.slice(start).forEach(appendLog);
  } catch {
    appendLog('(Không có log)');
  }
}

function clearLog() {
  $('log').replaceChildren();
}

let pending = [];
let flushScheduled = false;

function appendLog(line) {
  const m = /===== END \S+ -> (PASSED|FAILED|SKIPPED) =====/.exec(line);
  if (m) {
    live[{ PASSED: 'pass', FAILED: 'fail', SKIPPED: 'skip' }[m[1]]]++;
  }
  pending.push(line);
  if (!flushScheduled) {
    flushScheduled = true;
    requestAnimationFrame(flushLog);
  }
}

function lineClass(line) {
  if (line.startsWith('$ mvn')) return 'l-cmd';
  if (/\[ERROR\]| ERROR |FAILED|BUILD FAILURE|Exception/.test(line)) return 'l-err';
  if (/\[WARNING\]| WARN /.test(line)) return 'l-warn';
  if (/PASSED|BUILD SUCCESS/.test(line)) return 'l-pass';
  return null;
}

function flushLog() {
  flushScheduled = false;
  const log = $('log');
  const frag = document.createDocumentFragment();
  for (const line of pending) {
    const cls = lineClass(line);
    frag.append(cls ? el('span', { class: cls }, line + '\n') : document.createTextNode(line + '\n'));
  }
  pending = [];
  log.append(frag);
  while (log.childNodes.length > MAX_LOG_LINES) log.firstChild.remove();
  if ($('autoscroll').checked) log.scrollTop = log.scrollHeight;
  $('live-pass').textContent = live.pass;
  $('live-fail').textContent = live.fail;
  $('live-skip').textContent = live.skip;
}

function renderRunHeader() {
  const run = currentRun;
  if (!run) return;
  const req = run.request;
  $('run-title').textContent = `${req.suite} · ${req.suite === 'framework' ? 'framework' : req.site}`;
  const parts = [browserText(req) + (req.device ? ` · ${req.device}` : ''), `env ${req.env}`, req.headless ? 'ẩn' : 'hiện trình duyệt'];
  if (req.grid) parts.push(`Grid ${req.gridUrl}`);
  parts.push(`bắt đầu ${fmtTime(run.startedAt)}`);
  $('run-meta').textContent = parts.join(' · ');

  const badge = $('run-status');
  badge.hidden = false;
  badge.className = `badge ${run.status}`;
  badge.textContent = STATUS_LABEL[run.status] || run.status;

  const running = !FINISHED.has(run.status);
  $('stop-btn').hidden = !running;
  $('live-counts').hidden = !running;
  $('run-timer').hidden = false;
  clearInterval(timer);
  const tick = () => {
    const end = run.finishedAt ? new Date(run.finishedAt) : new Date();
    $('run-timer').textContent = '⏱ ' + fmtDuration(end - new Date(run.startedAt));
  };
  tick();
  if (running) timer = setInterval(tick, 1000);
  setRunButton();
}

// ---------- 3. result ----------
function renderResult() {
  const run = currentRun;
  const box = $('result');
  if (!run || !FINISHED.has(run.status)) { box.hidden = true; return; }
  box.hidden = false;
  $('r-tiles').hidden = !run.summary;
  const s = run.summary || { total: 0, passed: 0, failed: 0, skipped: 0, failedTests: [] };
  $('r-total').textContent = s.total;
  $('r-passed').textContent = s.passed;
  $('r-failed').textContent = s.failed;
  $('r-skipped').textContent = s.skipped;

  $('r-error').hidden = !run.error;
  $('r-error').textContent = run.error || '';

  const failures = s.failedTests || [];
  $('r-failures').hidden = failures.length === 0;
  $('r-failure-list').replaceChildren(...failures.map((f) => el('li', {},
    el('div', { class: 'name' }, (f.config ? '⚙ ' : '') + f.method),
    el('div', { class: 'cls' }, f.className + (f.config ? ' (bước chuẩn bị/dọn dẹp)' : '')),
    f.message ? el('div', { class: 'msg' }, f.message) : null)));

  const report = $('report-link');
  report.hidden = !run.reportAvailable;
  report.href = `/runs/${run.id}/report/index.html`;
  const logLink = $('log-link');
  logLink.hidden = false;
  logLink.href = `/api/runs/${run.id}/log`;
}

async function onStop() {
  if (!currentRun) return;
  $('stop-btn').disabled = true;
  try {
    await api(`/api/runs/${encodeURIComponent(currentRun.id)}/stop`, { method: 'POST' });
  } catch (e) {
    showFormErrors(e.errors || [e.message]);
  } finally {
    $('stop-btn').disabled = false;
  }
}

// ---------- 4. history ----------
async function loadHistory() {
  const runs = await api('/api/runs');
  $('history-empty').hidden = runs.length > 0;
  $('history').replaceChildren(...runs.map((run) => {
    const req = run.request;
    const s = run.summary;
    const end = run.finishedAt ? new Date(run.finishedAt) : null;
    const row = el('tr', { 'data-id': run.id, onclick: () => openRun(run.id) },
      el('td', {}, fmtTime(run.startedAt)),
      el('td', {}, req.suite),
      el('td', {}, req.suite === 'framework' ? '—' : req.site),
      el('td', {}, browserText(req) + (req.device ? ` · ${req.device}` : '') + (req.grid ? ' (Grid)' : '')),
      el('td', {}, el('span', { class: `badge ${run.status}` }, STATUS_LABEL[run.status] || run.status)),
      el('td', { class: 'num' }, s ? String(s.passed) : ''),
      el('td', { class: 'num' }, s ? String(s.failed) : ''),
      el('td', { class: 'num' }, end ? fmtDuration(end - new Date(run.startedAt)) : ''),
      el('td', {}, run.reportAvailable
        ? el('a', {
          class: 'btn', href: `/runs/${run.id}/report/index.html`, target: '_blank', rel: 'noopener',
          onclick: (e) => e.stopPropagation(),
        }, '📊 Báo cáo')
        : null));
    return row;
  }));
  highlightHistory();
  return runs;
}

function highlightHistory() {
  for (const row of $('history').children) {
    row.classList.toggle('selected', !!currentRun && row.dataset.id === currentRun.id);
  }
}

// ---------- 5. add a site ----------
function showErrorList(box, errors) {
  box.replaceChildren(el('ul', {}, ...(errors || []).map((e) => el('li', {}, e))));
  box.hidden = !errors || errors.length === 0;
}

function openSiteDialog() {
  $('site-form').reset();
  $('site-form').hidden = false;
  $('site-done').hidden = true;
  showErrorList($('site-errors'), null);
  $('site-dialog').showModal();
  $('new-site-name').focus();
}

async function onCreateSite(event) {
  event.preventDefault();
  showErrorList($('site-errors'), null);
  $('create-site-btn').disabled = true;
  try {
    const created = await api('/api/sites', {
      method: 'POST',
      body: JSON.stringify({
        name: $('new-site-name').value,
        type: document.querySelector('input[name="new-site-type"]:checked').value,
        baseUrl: $('new-site-url').value,
        permitted: $('new-site-permitted').checked,
      }),
    });
    $('site-done-name').textContent = created.site;
    $('site-done-files').replaceChildren(...created.files.map((f) => el('li', {}, f)));
    $('site-form').hidden = true;
    $('site-done').hidden = false;
    $('try-site-btn').focus();
    // Select the new site, keep the rest of the run form
    saveForm();
    await loadOptions();
    $('site').value = created.site;
    refreshForm();
    saveForm();
  } catch (e) {
    showErrorList($('site-errors'), e.errors || [e.message]);
  } finally {
    $('create-site-btn').disabled = false;
  }
}

function onTrySite() {
  $('site-dialog').close();
  $('suite').value = 'smoke';
  refreshForm();
  $('run-form').requestSubmit();
}

// ---------- 6. GitHub Actions ----------
const GITHUB_POLL_MS = 20000;
const GITHUB_CONCLUSION = { success: 'PASSED', failure: 'FAILED', cancelled: 'STOPPED' };
let githubTimer = null;

function githubStatus(run) {
  return run.status === 'completed' ? (GITHUB_CONCLUSION[run.conclusion] || 'ERROR') : 'RUNNING';
}

async function initGitHub() {
  try {
    const branches = await api('/api/github/branches');
    const selected = $('github-branch').value || 'develop';
    $('github-branch').replaceChildren(...branches.map((b) => el('option', { value: b }, b)));
    if (branches.includes(selected)) $('github-branch').value = selected;
    $('github-form').hidden = false;
    $('nightly-btn').hidden = false;
    await loadGitHubRuns();
  } catch (e) {
    $('github-message').textContent = e.message;
    $('github-message').hidden = false;
  }
}

async function loadGitHubRuns() {
  clearTimeout(githubTimer);
  const runs = await api('/api/github/runs');
  $('github-message').textContent = 'Chưa có lần chạy nào.';
  $('github-message').hidden = runs.length > 0;
  $('github-table').hidden = runs.length === 0;
  $('github-runs').replaceChildren(...runs.map((run) => {
    const status = githubStatus(run);
    return el('tr', {},
      el('td', {}, fmtTime(run.createdAt)),
      el('td', {}, run.workflowName),
      el('td', {}, run.displayTitle),
      el('td', {}, run.headBranch),
      el('td', {}, el('span', { class: `badge ${status}` },
        run.status === 'queued' ? 'Đang chờ' : STATUS_LABEL[status])),
      el('td', {}, el('a', { class: 'btn', href: run.url, target: '_blank', rel: 'noopener' }, '↗ Mở trên GitHub')));
  }));
  if (runs.some((run) => run.status !== 'completed')) {
    githubTimer = setTimeout(() => loadGitHubRuns().catch(showGitHubError), GITHUB_POLL_MS);
  }
}

function showGitHubError(e) {
  showErrorList($('github-errors'), e.errors || [e.message]);
}

async function startOnGitHub(button, path, body, showErrors) {
  showErrors(null);
  showErrorList($('github-errors'), null);
  const label = button.textContent;
  button.disabled = true;
  button.textContent = '⏳ Đang gửi…';
  try {
    await api(path, { method: 'POST', body: JSON.stringify(body) });
  } catch (e) {
    showErrors(e.errors || [e.message]);
    return;
  } finally {
    button.disabled = false;
    button.textContent = label;
  }
  document.querySelector('.github-card').scrollIntoView({ behavior: 'smooth' });
  await loadGitHubRuns().catch(showGitHubError);
}

function onGitHubRun() {
  saveForm();
  startOnGitHub($('github-run-btn'), '/api/github/runs',
    { ...formValue(), branch: $('github-branch').value }, showFormErrors);
}

function onNightly() {
  if (!confirm('Chạy toàn bộ nightly regression trên GitHub? Lần chạy này tốn phút CI của nhiều job.')) return;
  startOnGitHub($('nightly-btn'), '/api/github/nightly', {}, (errors) => showErrorList($('github-errors'), errors));
}

function onGitHubRefresh() {
  showErrorList($('github-errors'), null);
  initGitHub();
}

// ---------- start ----------
async function init() {
  $('run-form').addEventListener('submit', onSubmit);
  $('suite').addEventListener('change', refreshForm);
  $('site').addEventListener('change', refreshForm);
  $('grid').addEventListener('change', refreshForm);
  $('stop-btn').addEventListener('click', onStop);
  $('refresh-btn').addEventListener('click', loadHistory);
  $('github-run-btn').addEventListener('click', onGitHubRun);
  $('nightly-btn').addEventListener('click', onNightly);
  $('github-refresh-btn').addEventListener('click', onGitHubRefresh);
  initGitHub();
  $('add-site-btn').addEventListener('click', openSiteDialog);
  $('site-form').addEventListener('submit', onCreateSite);
  $('try-site-btn').addEventListener('click', onTrySite);
  for (const btn of document.querySelectorAll('[data-close]')) {
    btn.addEventListener('click', () => $('site-dialog').close());
  }
  try {
    await loadOptions();
    const runs = await loadHistory();
    if (options.activeRunId) {
      openRun(options.activeRunId);
    } else if (runs.length > 0) {
      showRun(runs[0], { live: false });
    }
  } catch (e) {
    showFormErrors([`Không kết nối được dashboard: ${e.message}`]);
  }
}

init();
