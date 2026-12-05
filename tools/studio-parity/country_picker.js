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
      parts.push(tag);
      if (typeof countryNames === 'object' && countryNames && typeof countryAlias === 'function') {
        const zh = countryNames[countryAlias(tag)];
        if (zh) parts.push(zh);
      }
    }
  } else if (option.value && typeof countryNames === 'object' && countryNames && typeof countryAlias === 'function') {
    const zh = countryNames[countryAlias(option.value)];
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

  const search = document.createElement('input');
  search.type = 'search';
  search.className = 'studio-country-filter';
  search.setAttribute('aria-label', '筛选国家');
  search.placeholder = '搜索名称 / 标签 / 编号';
  search.dataset.studioNav = '1';
  host.parentNode.insertBefore(search, host);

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

  search.addEventListener('input', () => {
    const query = search.value.trim().toLowerCase();
    const options = Array.from(select.options);
    if (!query) {
      for (const opt of options) opt.hidden = false;
      return;
    }
    const matches = options.filter(opt => opt.value !== '' && textFor(opt).includes(query));
    if (matches.length === 1) {
      const only = matches[0];
      for (const opt of options) opt.hidden = opt !== only;
      if (select.value !== only.value) {
        select.value = only.value;
        select.dispatchEvent(new Event('change', {bubbles: true}));
      }
      return;
    }
    const matchSet = new Set(matches);
    for (const opt of options) {
      opt.hidden = !matchSet.has(opt) && !opt.selected;
    }
  });
  return search;
}
