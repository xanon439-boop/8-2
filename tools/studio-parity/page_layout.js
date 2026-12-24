(function () {
  function labelTextOf(label) {
    if (!label) return '';
    return Array.from(label.childNodes)
      .filter(node => node.nodeType === 3)
      .map(node => node.textContent.trim())
      .join(' ')
      .trim();
  }

  function wrapLabelText(label) {
    if (!label || label.querySelector('.pl-sr-label')) return;
    const textNodes = Array.from(label.childNodes).filter(
      node => node.nodeType === 3 && node.textContent.trim()
    );
    if (!textNodes.length) return;
    const span = document.createElement('span');
    span.className = 'pl-sr-label';
    for (const node of textNodes) span.appendChild(node);
    label.insertBefore(span, label.firstChild);
  }

  const fileSyncers = [];

  function defaultFileName(input) {
    if (input.id === 'inF' && typeof fName === 'string' && fName) return fName;
    if (input.id === 'inE' && typeof eName === 'string' && eName) return eName;
    return '未选择文件';
  }

  function fileButtonCaption(input, labelText) {
    if (input.id === 'inF') return '选择国策文件';
    if (input.id === 'inE') return '选择事件文件';
    if (labelText.includes('国家名单')) return '选择国家名单';
    return '选择文件';
  }

  function enhanceFileInput(input) {
    if (!input || input.dataset.plFile === '1') return;
    if (input.closest('dialog.studio-parity, #studio-map-workspace')) return;
    input.dataset.plFile = '1';

    const label = input.closest('label');
    const text = labelTextOf(label) || input.getAttribute('aria-label') || '';
    if (label) label.classList.add('pl-file-label');
    input.classList.add('pl-sr-file');

    const control = document.createElement('span');
    control.className = 'pl-file-control';
    const trigger = document.createElement('button');
    trigger.type = 'button';
    trigger.className = 'pl-file-btn';
    trigger.textContent = fileButtonCaption(input, text);
    trigger.addEventListener('click', event => {
      event.preventDefault();
      event.stopPropagation();
      input.click();
    });

    const nameSpan = document.createElement('span');
    nameSpan.className = 'pl-file-name';
    const sync = () => {
      const picked = input.files && input.files[0] ? input.files[0].name : '';
      const display = picked || defaultFileName(input);
      nameSpan.textContent = display;
      nameSpan.title = display;
    };
    input.addEventListener('change', sync);
    sync();
    fileSyncers.push(sync);

    control.append(trigger, nameSpan);
    input.insertAdjacentElement('afterend', control);
  }

  function enhanceHeaderAndMenu(embedded, isFocus) {
    const header = document.querySelector('body > header');
    if (!header) return;

    header.querySelectorAll('input[type="file"]').forEach(enhanceFileInput);
    if (!embedded) return;

    const bar = header.querySelector('.row, .bar');
    if (!bar) return;

    header.classList.add('pl-compact-header');

    const left = document.createElement('div');
    left.className = 'pl-head-left';
    const mid = document.createElement('div');
    mid.className = 'pl-head-mid';
    const right = document.createElement('div');
    right.className = 'pl-head-right';

    const menu = document.createElement('div');
    menu.className = 'pl-file-menu';
    menu.hidden = true;
    menu.setAttribute('role', 'region');
    menu.setAttribute('aria-label', '文件与联动操作');

    const menuActions = document.createElement('div');
    menuActions.className = 'pl-menu-actions';

    if (isFocus) {
      const editorToggle = document.createElement('button');
      editorToggle.type = 'button';
      editorToggle.className = 'pl-editor-toggle';
      editorToggle.setAttribute('aria-expanded', 'true');
      editorToggle.setAttribute('aria-label', '收起或展开国策属性');
      editorToggle.textContent = '收起属性';
      editorToggle.addEventListener('click', () => {
        const collapsed = document.body.dataset.editorCollapsed === '1';
        if (collapsed) {
          delete document.body.dataset.editorCollapsed;
          editorToggle.setAttribute('aria-expanded', 'true');
          editorToggle.textContent = '收起属性';
        } else {
          document.body.dataset.editorCollapsed = '1';
          editorToggle.setAttribute('aria-expanded', 'false');
          editorToggle.textContent = '展开属性';
        }
      });
      left.appendChild(editorToggle);
    } else {
      const asideToggle = document.createElement('button');
      asideToggle.type = 'button';
      asideToggle.className = 'pl-aside-toggle';
      asideToggle.setAttribute('aria-expanded', 'true');
      asideToggle.setAttribute('aria-label', '收起或展开事件列表');
      asideToggle.textContent = '收起列表';
      asideToggle.addEventListener('click', () => {
        const collapsed = document.body.dataset.asideCollapsed === '1';
        if (collapsed) {
          delete document.body.dataset.asideCollapsed;
          asideToggle.setAttribute('aria-expanded', 'true');
          asideToggle.textContent = '收起列表';
        } else {
          document.body.dataset.asideCollapsed = '1';
          asideToggle.setAttribute('aria-expanded', 'false');
          asideToggle.textContent = '展开列表';
        }
      });
      left.appendChild(asideToggle);
    }

    const fileTrigger = document.createElement('button');
    fileTrigger.type = 'button';
    fileTrigger.className = 'pl-file-trigger';
    fileTrigger.textContent = '文件 ▾';
    fileTrigger.setAttribute('aria-expanded', 'false');
    fileTrigger.setAttribute('aria-haspopup', 'true');
    const setMenuOpen = open => {
      menu.hidden = !open;
      fileTrigger.setAttribute('aria-expanded', open ? 'true' : 'false');
      if (open) fileSyncers.forEach(fn => fn());
    };
    fileTrigger.addEventListener('click', event => {
      event.stopPropagation();
      setMenuOpen(menu.hidden);
    });
    left.appendChild(fileTrigger);

    const primarySave = document.getElementById(isFocus ? 'saveF' : 'saveE');
    const newEventBtn = isFocus ? null : document.getElementById('newEventFile');
    const barChildren = Array.from(bar.children);
    let infoNode = null;
    for (const child of barChildren) {
      if (child === primarySave) {
        continue;
      } else if (child === newEventBtn) {
        right.appendChild(child);
      } else if (child.tagName === 'SMALL') {
        infoNode = child;
        infoNode.classList.add('pl-file-info');
      } else if (child.tagName === 'BUTTON') {
        menuActions.appendChild(child);
      } else if (child.tagName === 'DETAILS') {
        menu.appendChild(child);
      } else {
        menu.insertBefore(child, menu.firstChild);
      }
    }
    if (primarySave) right.appendChild(primarySave);
    if (menuActions.childElementCount) {
      const firstDetails = menu.querySelector('details');
      if (firstDetails) menu.insertBefore(menuActions, firstDetails);
      else menu.appendChild(menuActions);
    }

    const statusEl = document.getElementById('status');
    if (statusEl) {
      mid.appendChild(statusEl);
      const syncStatusTitle = () => {
        statusEl.title = statusEl.textContent || '';
      };
      new MutationObserver(syncStatusTitle).observe(statusEl, {
        childList: true,
        characterData: true,
        subtree: true,
      });
      syncStatusTitle();
    }
    if (infoNode) mid.appendChild(infoNode);

    bar.remove();
    header.append(left, mid, right, menu);

    menu.addEventListener('click', event => {
      const target = event.target.closest('button');
      if (!target || target.classList.contains('pl-file-btn')) return;
      setMenuOpen(false);
    });

    document.addEventListener('click', event => {
      if (menu.hidden) return;
      if (menu.contains(event.target) || fileTrigger.contains(event.target)) return;
      setMenuOpen(false);
    });

    document.addEventListener('keydown', event => {
      if (event.key === 'Escape' && !menu.hidden) setMenuOpen(false);
    });
  }

  function enhanceEventsLayout() {
    const aside = document.querySelector('main > aside');
    if (!aside) return;
    const typeLabel = document.getElementById('type')?.closest('label');
    const searchInput = document.getElementById('search');
    const searchLabel = searchInput?.closest('label');
    if (!searchLabel) return;

    const sticky = document.createElement('div');
    sticky.className = 'pl-aside-sticky';
    if (typeLabel) sticky.appendChild(typeLabel);
    wrapLabelText(searchLabel);
    if (searchInput && !searchInput.placeholder.includes('查找')) {
      searchInput.placeholder = '查找事件（标题或标签）';
    }
    sticky.appendChild(searchLabel);
    aside.insertBefore(sticky, aside.firstChild);
  }

  function enhanceFocusLayout() {
    const panel = document.querySelector('main > section.panel:first-child');
    if (!panel) return;
    const canvas = document.getElementById('canvas');
    if (!canvas) return;

    const boardHead = document.getElementById('boardHead');
    const navigatorBox = document.getElementById('navigator');
    const modeTip = document.getElementById('modeTip');
    const legend = panel.querySelector('.legend');

    const treeLabel = document.getElementById('tree')?.closest('label');
    const newTree = document.getElementById('newTree');
    const newNode = document.getElementById('newNode');
    const undo = document.getElementById('undo');
    const redo = document.getElementById('redo');
    const modeLabel = document.getElementById('mode')?.closest('label');

    const focusBar = document.createElement('div');
    focusBar.className = 'pl-focus-bar';

    if (treeLabel) {
      wrapLabelText(treeLabel);
      focusBar.appendChild(treeLabel);
    }
    if (newNode) focusBar.appendChild(newNode);
    if (modeLabel) {
      wrapLabelText(modeLabel);
      focusBar.appendChild(modeLabel);
      const modeSelect = modeLabel.querySelector('#mode');
      if (modeSelect) {
        const syncMode = () => {
          document.body.dataset.focusMode = modeSelect.value || 'select';
        };
        modeSelect.addEventListener('change', syncMode);
        syncMode();
      }
    }
    if (undo) focusBar.appendChild(undo);
    if (redo) focusBar.appendChild(redo);

    const toolsTrigger = document.createElement('button');
    toolsTrigger.type = 'button';
    toolsTrigger.className = 'pl-tools-trigger';
    toolsTrigger.textContent = '画布工具 ▾';
    toolsTrigger.setAttribute('aria-expanded', 'false');
    toolsTrigger.setAttribute('aria-haspopup', 'true');
    focusBar.appendChild(toolsTrigger);

    const toolsMenu = document.createElement('div');
    toolsMenu.className = 'pl-focus-tools-menu';
    toolsMenu.hidden = true;
    toolsMenu.setAttribute('role', 'region');
    toolsMenu.setAttribute('aria-label', '画布工具与查找');

    const setToolsOpen = open => {
      toolsMenu.hidden = !open;
      toolsTrigger.setAttribute('aria-expanded', open ? 'true' : 'false');
    };
    toolsTrigger.addEventListener('click', event => {
      event.stopPropagation();
      setToolsOpen(toolsMenu.hidden);
    });

    if (navigatorBox) toolsMenu.appendChild(navigatorBox);

    const viewRow = document.createElement('div');
    viewRow.className = 'row';
    for (const id of ['out', 'zoom', 'locate', 'fit']) {
      const btn = document.getElementById(id);
      if (btn) viewRow.appendChild(btn);
    }
    if (viewRow.childElementCount) toolsMenu.appendChild(viewRow);

    const extraRow = document.createElement('div');
    extraRow.className = 'row';
    if (newTree) extraRow.appendChild(newTree);
    for (const id of ['audit', 'guide']) {
      const btn = document.getElementById(id);
      if (btn) extraRow.appendChild(btn);
    }
    if (extraRow.childElementCount) toolsMenu.appendChild(extraRow);

    const manageDetails = document.getElementById('manageTrees')?.closest('details');
    if (manageDetails) toolsMenu.appendChild(manageDetails);
    if (legend) toolsMenu.appendChild(legend);

    // 清理已经搬空的原有容器行
    for (const child of Array.from(panel.children)) {
      if (child === canvas || child === modeTip) continue;
      if (child === boardHead || child.classList.contains('row')) {
        if (!child.querySelector('button, select, input, details')) {
          child.remove();
        }
      }
    }

    panel.insertBefore(focusBar, panel.firstChild);
    panel.appendChild(toolsMenu);

    document.addEventListener('click', event => {
      if (toolsMenu.hidden) return;
      if (toolsMenu.contains(event.target) || toolsTrigger.contains(event.target)) return;
      setToolsOpen(false);
    });
    document.addEventListener('keydown', event => {
      if (event.key === 'Escape' && !toolsMenu.hidden) setToolsOpen(false);
    });
  }

  function initPageLayout() {
    if (document.body.dataset.plReady === '1') return;
    document.body.dataset.plReady = '1';

    const embedded = !!(typeof projectHost !== 'undefined' && projectHost);
    const isFocus = !!(typeof projectFocus !== 'undefined' && projectFocus);
    if (embedded) {
      document.body.dataset.studioEmbedded = '1';
      document.body.dataset.studioPage = isFocus ? 'focus' : 'events';
    }

    enhanceHeaderAndMenu(embedded, isFocus);

    if (typeof window.showCompanionEdits === 'function') {
      const originalShow = window.showCompanionEdits;
      window.showCompanionEdits = function (dirty) {
        originalShow(dirty);
        fileSyncers.forEach(fn => fn());
      };
      fileSyncers.forEach(fn => fn());
    }

    if (embedded) {
      if (isFocus) enhanceFocusLayout();
      else enhanceEventsLayout();
    }
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', () => queueMicrotask(initPageLayout), { once: true });
  } else {
    queueMicrotask(initPageLayout);
  }
})();
