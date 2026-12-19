// View only: balances, eligibility, scheduling and ownership live in the shop engine.
const list = value => Array.isArray(value) ? value : [];
const copy = (value, fallback = '') => typeof value === 'string' && value.trim() ? value : fallback;
const number = value => Number.isFinite(value) ? value : '—';
const fragment = value => String(value ?? '').replace(/[^a-z0-9_-]/gi, '-').slice(0, 96) || 'item';

export function renderShopCareer({doc, parent, view, perform, verify, el, button} = {}) {
  if (!doc || !parent || !view?.career) return null;
  const career = view.career;
  const active = view.phase === 'open';
  const shell = el(parent, 'div', null, 'bp-career');
  const hero = el(shell, 'header', null, 'bpc-hero');
  const heroText = el(hero, 'div', null, 'bpc-hero-text');
  el(heroText, 'p', '边境港 · 长线经营', 'bp-kicker');
  el(heroText, 'h3', '从夜班手艺到一纸店契');
  el(heroText, 'p', copy(career.intro, '排好工坊夜班，经营自己的行当，与港区各方周旋，最后决定这间店归谁。'), 'bpc-lede');

  const values = el(heroText, 'dl', null, 'bpc-status-strip');
  for (const [label, value] of [
    ['营业班次', '第 ' + number(view.day) + ' 班'],
    ['手头营运银', number(view.cash) + ' 银'],
    ['仓内修理件', number(view.parts) + ' 枚'],
  ]) {
    const pair = el(values, 'div', null, 'bpc-status-cell');
    el(pair, 'dt', label);
    el(pair, 'dd', value);
  }
  if (!active) el(heroText, 'p', '本班已打烊；查看可以继续，新的承诺等下一班再签。', 'bpc-closed');

  const visible = list(career.panels).filter(p => p && copy(p.title));
  if (!visible.length) return shell;
  const jump = el(shell, 'nav', null, 'bpc-jump');
  jump.setAttribute('aria-label', '长线经营章节');
  const panels = el(shell, 'div', null, 'bpc-panels');

  const focusIds = new Map();
  for (const [index, panel] of visible.entries()) {
    const section = el(panels, 'section', null, 'bpc-section');
    section.id = 'bp-career-' + fragment(panel.id) + '-' + index;
    section.tabIndex = -1;
    const link = el(jump, 'a', panel.title);
    link.href = '#' + section.id;
    link.addEventListener('click', event => {
      event.preventDefault();
      section.focus({preventScroll: true});
      section.scrollIntoView({block: 'start', behavior: 'instant'});
    });
    const head = el(section, 'header', null, 'bpc-heading');
    const mark = String(index + 1).padStart(2, '0');
    const label = el(head, 'span', mark, 'bpc-index');
    label.setAttribute('aria-hidden', 'true');
    const caption = el(head, 'div', null, 'bpc-caption');
    const title = el(caption, 'h4', panel.title);
    title.id = section.id + '-title';
    section.setAttribute('aria-labelledby', title.id);
    if (copy(panel.text)) el(caption, 'p', panel.text, 'bp-muted');
    const rows = el(section, 'div', null, 'bpc-rows');

    for (const [i, entry] of list(panel.entries).filter(Boolean).entries()) {
      const card = el(rows, 'article', null, 'bpc-card');
      const cardHeader = el(card, 'header', null, 'bpc-card-header');
      el(cardHeader, 'h5', copy(entry.title, '营业项目'));
      if (copy(entry.badge)) el(cardHeader, 'span', entry.badge, 'bpc-badge');
      if (copy(entry.text)) el(card, 'p', entry.text, 'bpc-card-copy');
      if (copy(entry.status)) el(card, 'p', entry.status, 'bpc-state');
      const progress = entry.progress;
      if (Number.isFinite(progress?.value) && Number.isFinite(progress?.max) && progress.max > 0) {
        const labelText = copy(progress.label, '完成进度');
        const bar = el(card, 'progress', null, 'bpc-progress');
        bar.max = progress.max;
        bar.value = Math.max(0, Math.min(progress.value, progress.max));
        bar.setAttribute('aria-label', labelText);
      }

      const actions = list(entry.actions).filter(a => copy(a?.title) && copy(a?.type) && copy(a?.id));
      if (!actions.length) continue;
      const controls = el(card, 'div', null, 'bpc-controls');
      for (const [ai, row] of actions.entries()) {
        const slot = el(controls, 'div', null, 'bpc-control');
        const action = {type: row.type, id: row.id};
        if (copy(row.stockId)) action.stockId = row.stockId;
        const base = ['career', fragment(panel.id ?? index), fragment(entry.id ?? i), fragment(row.type), fragment(row.id), fragment(row.stockId)].join(':');
        const copies = focusIds.get(base) ?? 0;
        focusIds.set(base, copies + 1);
        const focusKey = copies ? base + ':' + copies : base;
        const needsConfirm = row.confirm !== false;
        const enabled = active && !row.disabled && typeof (needsConfirm ? verify : perform) === 'function';
        let anchor;
        anchor = button(slot, row.title, () => {
          if (!enabled) return;
          if (needsConfirm) verify({action, title: row.title, detail: copy(row.detail), focusKey, anchor});
          else perform(action, focusKey);
        }, {disabled: !enabled, primary: enabled && needsConfirm, focus: focusKey});
        const note = enabled ? copy(row.detail) : copy(row.reason, !active ? '下一班开门后可操作。' : copy(row.detail));
        if (note) {
          const hint = el(slot, 'p', note, enabled ? 'bpc-control-detail' : 'bpc-control-reason');
          hint.id = section.id + '-act-' + i + '-' + ai;
          anchor.setAttribute('aria-describedby', hint.id);
        }
      }
    }
    if (!rows.childElementCount) el(rows, 'p', '本班没有这一类事务。', 'bp-muted');
  }
  return shell;
}
