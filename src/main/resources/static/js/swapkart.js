// SwapKart Global UI & API Helpers
window.SwapKart = (function () {
  function showToast(message, type = 'success') {
    const container = document.getElementById('sk-toast-container');
    if (!container) return;
    const id = 'toast-' + Date.now();
    const bg = type === 'danger' || type === 'error' ? 'bg-danger'
      : type === 'warning' ? 'bg-warning text-dark'
      : type === 'info' ? 'bg-info text-dark'
      : 'bg-success';
    const html = `
      <div id="${id}" class="toast align-items-center text-white ${bg} border-0 shadow" role="alert" aria-live="assertive" aria-atomic="true">
        <div class="d-flex">
          <div class="toast-body fw-medium">${escapeHtml(message)}</div>
          <button type="button" class="btn-close ${type === 'warning' || type === 'info' ? '' : 'btn-close-white'} me-2 m-auto" data-bs-dismiss="toast" aria-label="Close"></button>
        </div>
      </div>`;
    container.insertAdjacentHTML('beforeend', html);
    const el = document.getElementById(id);
    const toast = new bootstrap.Toast(el, { delay: 4200 });
    el.addEventListener('hidden.bs.toast', () => el.remove());
    toast.show();
  }

  function escapeHtml(str) {
    if (str === null || str === undefined) return '';
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function formatINR(value) {
    const num = Number(value || 0);
    return '₹' + num.toLocaleString('en-IN', { maximumFractionDigits: 2 });
  }

  async function api(url, options = {}) {
    const headers = Object.assign({ 'Accept': 'application/json' }, options.headers || {});
    if (options.body && !(options.body instanceof FormData) && typeof options.body === 'object') {
      headers['Content-Type'] = 'application/json';
      options.body = JSON.stringify(options.body);
    }
    const resp = await fetch(url, Object.assign({ credentials: 'same-origin' }, options, { headers }));
    let payload = null;
    try {
      payload = await resp.json();
    } catch (_) {
      payload = { success: resp.ok, message: resp.statusText };
    }
    if (!resp.ok || (payload && payload.success === false)) {
      const err = new Error((payload && payload.message) || 'Request failed');
      err.status = resp.status;
      err.errors = payload && payload.errors;
      throw err;
    }
    return payload;
  }

  function confirmAction(title, body, onConfirm, confirmBtnClass = 'btn-danger', confirmLabel = 'Confirm') {
    const modalEl = document.getElementById('skConfirmModal');
    if (!modalEl) {
      if (window.confirm(body)) onConfirm();
      return;
    }
    modalEl.querySelector('#skConfirmTitle').textContent = title;
    modalEl.querySelector('#skConfirmBody').textContent = body;
    const btn = modalEl.querySelector('#skConfirmBtn');
    btn.className = 'btn ' + confirmBtnClass;
    btn.textContent = confirmLabel;
    const modal = bootstrap.Modal.getOrCreateInstance(modalEl);
    btn.onclick = () => {
      modal.hide();
      onConfirm();
    };
    modal.show();
  }

  function useCurrentLocation(onSuccess, onError) {
    if (!navigator.geolocation) {
      showToast('Geolocation is not supported by your browser.', 'warning');
      if (onError) onError();
      return;
    }
    navigator.geolocation.getCurrentPosition(
      (pos) => onSuccess(pos.coords.latitude, pos.coords.longitude),
      (err) => {
        showToast('Location permission denied or unavailable.', 'warning');
        if (onError) onError(err);
      },
      { enableHighAccuracy: false, timeout: 10000 }
    );
  }

  function initFlashToasts() {
    document.querySelectorAll('[data-flash-toast]').forEach(el => {
      const msg = el.getAttribute('data-flash-toast');
      const type = el.getAttribute('data-flash-type') || 'success';
      if (msg) showToast(msg, type);
    });
  }

  function initConfirmForms() {
    document.querySelectorAll('form[data-confirm]').forEach(form => {
      form.addEventListener('submit', (e) => {
        if (form.dataset.confirmed === 'true') return;
        e.preventDefault();
        confirmAction(
          form.dataset.confirmTitle || 'Please Confirm',
          form.dataset.confirm,
          () => {
            form.dataset.confirmed = 'true';
            form.submit();
          },
          form.dataset.confirmClass || 'btn-danger',
          form.dataset.confirmLabel || 'Confirm'
        );
      });
    });
  }

  function highlightActiveNav() {
    const path = window.location.pathname;
    document.querySelectorAll('.sk-bottom-nav-item[data-nav-match]').forEach(item => {
      const prefixes = item.dataset.navMatch.split(',');
      const matched = prefixes.some(p => p === '/' ? path === '/' : path.startsWith(p));
      item.classList.toggle('active', matched);
    });
    document.querySelectorAll('.sk-navbar .sk-nav-link').forEach(link => {
      const href = link.getAttribute('href');
      if (href && href !== '/' && path.startsWith(href)) {
        link.classList.add('active');
      }
    });
    // Keep active item visible in horizontal scrollable mobile sidebar
    const activeSideLink = document.querySelector('.sk-sidebar .nav-link.active');
    if (activeSideLink && window.innerWidth < 992) {
      activeSideLink.scrollIntoView({ behavior: 'auto', inline: 'center', block: 'nearest' });
    }
  }

  function initChatKeyboardHelper() {
    if (!window.visualViewport) return;
    const chatWin = document.getElementById('inboxChatWindow') || document.getElementById('chatWindow');
    if (!chatWin) return;
    window.visualViewport.addEventListener('resize', () => {
      chatWin.scrollTop = chatWin.scrollHeight;
    });
  }

  document.addEventListener('DOMContentLoaded', () => {
    initFlashToasts();
    initConfirmForms();
    highlightActiveNav();
    initChatKeyboardHelper();
  });

  // Prevent browsers from displaying stale authenticated pages from bfcache after logout
  window.addEventListener('pageshow', (event) => {
    if (event.persisted) {
      window.location.reload();
    }
  });

  return { showToast, escapeHtml, formatINR, api, confirmAction, useCurrentLocation };
})();
