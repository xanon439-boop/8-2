const studioIdeologySuffixes = Object.freeze({
  '_保': '保守',
  '_社': '社民',
  '_威': '威权民主',
  '_家': '家长制',
  '_自': '社会自由',
  '_贸': '市场自由',
  '_国': '民族民粹',
  '_激': '激进社会',
  '_工': '工团',
  '_极': '极权',
});

let studioGovCatalogCache = {bytes: null, map: null};

function studioIdeologySuffixLabel(suffix) {
  if (!suffix) return '';
  const norm = suffix.startsWith('_') ? suffix : '_' + suffix;
  try {
    if (typeof studioReference === 'function') {
      const bytes = studioReference('game/Governments.json');
      if (bytes) {
        if (studioGovCatalogCache.bytes !== bytes) {
          const map = new Map();
          const doc = typeof jsonDocument === 'function' ? jsonDocument(bytes) : JSON.parse(new TextDecoder('utf-8').decode(bytes));
          if (Array.isArray(doc?.Government)) {
            for (const rec of doc.Government) {
              const extra = rec?.Extra_Tag ?? rec?.extraTag;
              const key = typeof extra === 'string' && extra ? (extra.startsWith('_') ? extra : '_' + extra) : '';
              const name = String(rec?.Name || rec?.name || '').trim();
              if (key && name) map.set(key, name);
            }
          }
          studioGovCatalogCache = {bytes, map};
        }
        const fromGov = studioGovCatalogCache.map?.get(norm);
        if (fromGov) return fromGov;
      }
    }
  } catch {}
  return Object.hasOwn(studioIdeologySuffixes, norm) ? studioIdeologySuffixes[norm] : '';
}

function studioCountryBaseTag(tag) {
  const raw = String(tag || '').trim();
  const idx = raw.indexOf('_');
  return idx > 0 ? raw.slice(0, idx) : raw;
}

function studioCountryZhName(tag) {
  if (!tag) return '';
  const base = studioCountryBaseTag(tag);
  const alias = typeof countryAlias === 'function' ? countryAlias(tag) : base.toUpperCase();
  if (typeof mwGetBundleNames === 'function') {
    try {
      const bundle = mwGetBundleNames();
      const exact = bundle.get(tag);
      if (exact) return exact;
      const baseHit = bundle.get(base) || bundle.get(alias);
      if (baseHit) return baseHit;
    } catch {}
  }
  if (typeof countryNames === 'object' && countryNames) {
    if (countryNames[tag]) return countryNames[tag];
    if (countryNames[base]) return countryNames[base];
    if (countryNames[alias]) return countryNames[alias];
  }
  if (typeof mwCustomCivName === 'function') {
    const custom = mwCustomCivName(tag) || mwCustomCivName(base);
    if (custom) return custom;
  }
  return '';
}

function studioCountryDisplay(tag, slot) {
  const raw = String(tag || '').trim();
  if (!raw) return slot > 0 ? '#' + slot : '无主 #0';
  const base = studioCountryBaseTag(raw);
  const suffix = raw.slice(base.length);
  const zh = studioCountryZhName(raw);
  const ideology = studioIdeologySuffixLabel(suffix);
  const mainName = zh && zh !== raw ? zh : base;
  const decorated = ideology ? mainName + '（' + ideology + '）' : mainName;
  const idPart = slot > 0 ? ' #' + slot : '';
  if (decorated === raw) return raw + idPart;
  return decorated + ' · ' + raw + idPart;
}

function studioEnsurePickerStyle() {
  if (document.getElementById('studio-country-picker-style')) return;
  const style = document.createElement('style');
  style.id = 'studio-country-picker-style';
  style.textContent = [
    '.studio-country-filter{min-height:44px;box-sizing:border-box;max-width:100%}',
    '.studio-country-filter-hint{margin:4px 0 6px;display:flex;flex-wrap:wrap;align-items:center;gap:6px;max-width:100%}',
    '.studio-country-filter-note{font-size:12px;color:#4a5e52}',
    '.studio-country-filter-only{min-height:44px;padding:6px 12px;border:2px solid #285745;background:#e4f2ea;color:#183a2d;border-radius:8px;font-weight:600;cursor:pointer;text-align:left;max-width:100%;white-space:normal;word-break:break-word}',
    '.studio-country-filter-only:active{background:#cfe8da}',
    '.studio-visually-hidden{position:absolute!important;width:1px!important;height:1px!important;padding:0!important;margin:-1px!important;overflow:hidden!important;clip:rect(0,0,0,0)!important;white-space:nowrap!important;border:0!important}',
    '.studio-file-trigger{min-height:44px;min-width:44px;padding:0 12px;display:inline-flex;align-items:center;justify-content:center}',
    '.studio-confirm h3{margin:0 0 8px;font-size:16px}',
    '.studio-confirm .studio-confirm-actions{display:flex;gap:8px;flex-wrap:wrap;justify-content:flex-end;margin-top:12px}',
    '.studio-confirm .studio-confirm-actions button{min-height:44px;min-width:44px;padding:0 14px}',
    '.studio-confirm .studio-confirm-danger{background:#9b2626;color:#fff;border-color:#9b2626;font-weight:600}',
    '.studio-country-links{display:flex;flex-wrap:wrap;gap:6px;margin:6px 0 10px}',
    '.studio-country-links button{min-height:44px;min-width:44px;padding:0 12px}',
  ].join('\n');
  document.head.appendChild(style);
}

function studioConfirmDialog({title = '', message = '', confirmLabel = '确认', cancelLabel = '取消', danger = false, onConfirm, onCancel} = {}) {
  studioEnsurePickerStyle();
  if (document.querySelector('dialog.studio-confirm[open]')) return null;
  const dialog = document.createElement('dialog');
  dialog.className = 'studio-confirm';
  document.body.appendChild(dialog);
  let decided = false;
  dialog.onclose = () => {
    dialog.remove();
    if (!decided && typeof onCancel === 'function') onCancel();
  };
  if (title) {
    const h = document.createElement('h3');
    h.textContent = title;
    dialog.appendChild(h);
  }
  if (message) {
    const p = document.createElement('p');
    p.textContent = message;
    dialog.appendChild(p);
  }
  const actions = document.createElement('div');
  actions.className = 'studio-confirm-actions';
  dialog.appendChild(actions);
  const cancelBtn = document.createElement('button');
  cancelBtn.type = 'button';
  cancelBtn.textContent = cancelLabel;
  cancelBtn.onclick = () => {
    decided = true;
    dialog.close();
    if (typeof onCancel === 'function') onCancel();
  };
  actions.appendChild(cancelBtn);
  const okBtn = document.createElement('button');
  okBtn.type = 'button';
  okBtn.textContent = confirmLabel;
  if (danger) okBtn.className = 'studio-confirm-danger';
  okBtn.onclick = () => {
    decided = true;
    dialog.close();
    if (typeof onConfirm === 'function') onConfirm();
  };
  actions.appendChild(okBtn);
  dialog.showModal();
  return dialog;
}

function studioEnsureCountryLinks(panel, currentSection) {
  studioEnsurePickerStyle();
  const dialog = panel?.closest?.('dialog.studio-parity');
  if (!dialog || typeof dialog.studioGoto !== 'function') return null;
  const host = panel.parentElement;
  let links = host?.querySelector?.(':scope > .studio-country-links') || panel.querySelector(':scope > .studio-country-links');
  if (!links) {
    links = document.createElement('div');
    links.className = 'studio-country-links';
    const items = [
      ['首都', '国家与首都'],
      ['开局', '国家开局'],
      ['工业', '工业与法律'],
      ['陆军', '陆军与编制'],
      ['海军', '海军与船坞'],
      ['民族精神', '开局政治'],
    ];
    for (const [label, target] of items) {
      const b = document.createElement('button');
      b.type = 'button';
      b.textContent = label;
      b.dataset.studioSection = target;
      b.setAttribute('aria-current', target === currentSection ? 'page' : 'false');
      b.onclick = () => dialog.studioGoto(target);
      links.appendChild(b);
    }
    panel.prepend(links);
    return links;
  }
  const hasSpirit = Array.from(links.querySelectorAll('button')).some(
    b => b.dataset.studioSection === '开局政治' || /民族精神|政治/.test(b.textContent || '')
  );
  if (!hasSpirit) {
    const b = document.createElement('button');
    b.type = 'button';
    b.textContent = '民族精神';
    b.dataset.studioSection = '开局政治';
    b.setAttribute('aria-current', currentSection === '开局政治' ? 'page' : 'false');
    b.onclick = () => dialog.studioGoto('开局政治');
    links.appendChild(b);
  }
  return links;
}

function studioFileButton(parent, label, accept, options = {}) {
  studioEnsurePickerStyle();
  const wrap = document.createElement('span');
  wrap.style.cssText = 'position:relative;display:inline-flex;align-items:center;gap:6px;flex-wrap:wrap';
  const fileInput = document.createElement('input');
  fileInput.type = 'file';
  fileInput.tabIndex = -1;
  fileInput.className = 'studio-visually-hidden';
  fileInput.setAttribute('aria-label', options.ariaLabel || label);
  if (accept) fileInput.accept = accept;
  if (options.multiple) fileInput.multiple = true;
  if (options.dataset) {
    for (const [k, v] of Object.entries(options.dataset)) fileInput.dataset[k] = v;
  }
  const trigger = document.createElement('button');
  trigger.type = 'button';
  trigger.className = 'studio-file-trigger';
  trigger.textContent = label;
  trigger.onclick = () => {
    if (!fileInput.disabled) fileInput.click();
  };
  wrap.appendChild(fileInput);
  wrap.appendChild(trigger);
  if (parent) parent.appendChild(wrap);
  return {wrap, input: fileInput, button: trigger};
}

function studioCountrySearchText(option, tags) {
  const parts = [option.textContent || '', option.value || ''];
  const text = option.textContent || '';
  const hash = /#(\d+)/.exec(text);
  let slot = hash ? Number(hash[1]) : 0;
  if (!slot && /^\d+$/.test(option.value) && Number(option.value) > 0) {
    slot = Number(option.value);
  }
  if (slot > 0) {
    parts.push('#' + slot, String(slot));
    const tag = tags?.[slot - 1];
    if (tag) {
      parts.push(tag, studioCountryBaseTag(tag));
      const zh = studioCountryZhName(tag);
      if (zh) parts.push(zh);
      const suffix = tag.slice(studioCountryBaseTag(tag).length);
      const ideo = studioIdeologySuffixLabel(suffix);
      if (ideo) parts.push(ideo);
    }
  } else if (option.value) {
    const zh = studioCountryZhName(option.value);
    if (zh) parts.push(zh);
  }
  return parts.join(' ').toLowerCase();
}

function studioCountryFilter(select) {
  if (!select || select.tagName !== 'SELECT') return null;
  if (select.dataset.studioCountryFilter) return null;
  if (select.options.length < 15) return null;
  const host = select.parentElement?.tagName === 'LABEL' ? select.parentElement : select;
  if (!host.parentNode) return null;
  select.dataset.studioCountryFilter = '1';
  studioEnsurePickerStyle();

  const search = document.createElement('input');
  search.type = 'search';
  search.className = 'studio-country-filter';
  search.setAttribute('aria-label', '筛选国家');
  search.placeholder = '搜索中文名 / 标签 / 编号';
  search.dataset.studioNav = '1';
  host.parentNode.insertBefore(search, host);

  const hint = document.createElement('div');
  hint.className = 'studio-country-filter-hint';
  hint.hidden = true;
  host.parentNode.insertBefore(hint, host);

  let tags = null;
  try {
    if (typeof scenarioInfo !== 'undefined' && Array.isArray(scenarioInfo?.tags) && scenarioInfo.tags.length) {
      tags = scenarioInfo.tags;
    } else if (typeof studioDoc === 'function' && studioDoc('')) {
      tags = of(studioGraph('').root, 'lCivsTags').map(node => node.s);
    }
  } catch {}

  const index = new WeakMap();
  const textFor = opt => {
    let cached = index.get(opt);
    if (cached === undefined) {
      cached = studioCountrySearchText(opt, tags);
      index.set(opt, cached);
    }
    return cached;
  };

  let uniqueOption = null;
  let composing = false;

  function confirmUnique() {
    if (!uniqueOption) return;
    const targetVal = uniqueOption.value;
    if (select.value !== targetVal) {
      select.value = targetVal;
      select.dispatchEvent(new Event('change', {bubbles: true}));
    }
  }

  function applyFilter() {
    const query = search.value.trim().toLowerCase();
    const options = Array.from(select.options);
    uniqueOption = null;
    delete search.dataset.uniqueMatch;
    hint.replaceChildren();
    if (!query) {
      for (const opt of options) opt.hidden = false;
      hint.hidden = true;
      return;
    }
    const matches = options.filter(opt => opt.value !== '' && textFor(opt).includes(query));
    if (matches.length === 1) {
      const only = matches[0];
      uniqueOption = only;
      search.dataset.uniqueMatch = only.value;
      for (const opt of options) opt.hidden = opt !== only && !opt.selected;
      hint.hidden = false;
      const pickBtn = document.createElement('button');
      pickBtn.type = 'button';
      pickBtn.className = 'studio-country-filter-only';
      pickBtn.dataset.studioNav = '1';
      pickBtn.textContent = '点选或回车确认：' + only.textContent;
      pickBtn.onclick = confirmUnique;
      hint.appendChild(pickBtn);
      return;
    }
    const matchSet = new Set(matches);
    for (const opt of options) {
      opt.hidden = !matchSet.has(opt) && !opt.selected;
    }
    hint.hidden = false;
    const note = document.createElement('span');
    note.className = 'studio-country-filter-note';
    note.textContent = matches.length ? '匹配 ' + matches.length + ' 个国家，请在下方选择' : '未找到匹配国家';
    hint.appendChild(note);
  }

  search.addEventListener('compositionstart', () => { composing = true; });
  search.addEventListener('compositionend', () => {
    composing = false;
    applyFilter();
  });
  search.addEventListener('input', () => {
    if (!composing) applyFilter();
  });
  search.addEventListener('keydown', event => {
    if (event.key === 'Enter' && !composing && uniqueOption) {
      event.preventDefault();
      confirmUnique();
    }
  });
  return search;
}
