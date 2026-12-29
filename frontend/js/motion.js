/* Motion layer — GSAP (vendored in vendor/gsap.min.js, works offline).
   Principles (micro-interaction + loading-states skills):
   - durations 150-450ms, ease-out, short distances (<=8px / scale .97)
   - answer the user's action only (dialog open, view switch, numbers settling)
   - prefers-reduced-motion: every animation is skipped
   - if GSAP failed to load, the app simply renders without motion (no breakage) */
const IMS_REDUCED = window.matchMedia('(prefers-reduced-motion: reduce)');
const IMS_GSAP = !IMS_REDUCED.matches && window.gsap ? window.gsap : null;

/* KPI count-up: animate a number to its target with formatter applied per frame */
function countUp(el, target, formatter) {
  if (!el) return;
  const to = Number(target) || 0;
  if (typeof IMS_GSAP === 'undefined' || !IMS_GSAP || !Number.isFinite(to)) { el.textContent = formatter(to); return; }
  const state = { v: 0 };
  IMS_GSAP.to(state, {
    v: to, duration: 0.55, ease: 'power2.out', overwrite: 'auto',
    onUpdate: () => { el.textContent = formatter(state.v); },
    onComplete: () => { el.textContent = formatter(to); },
  });
}

/* View entrance: stagger cards 40ms apart (loading-states guidance) */
function animateViewIn(viewEl) {
  if (typeof IMS_GSAP === 'undefined' || !IMS_GSAP || !viewEl) return;
  const cards = viewEl.querySelectorAll(':scope .card, :scope .kpi');
  if (!cards.length) return;
  IMS_GSAP.fromTo(cards,
    { opacity: 0, y: 6 },
    { opacity: 1, y: 0, duration: 0.32, ease: 'power2.out', stagger: 0.04, overwrite: 'auto', clearProps: 'transform' });
}

/* Project-wide GSAP defaults (gsap-core best practice) */
if (IMS_GSAP) IMS_GSAP.defaults({ duration: 0.45, ease: 'power2.out' });

/* Table rows: subtle stagger on fresh data (first 12 rows only — gsap-performance) */
function animateRows(tbody) {
  if (typeof IMS_GSAP === 'undefined' || !IMS_GSAP || !tbody) return;
  const rows = tbody.querySelectorAll(':scope > tr');
  if (!rows.length || rows.length > 40) return;
  IMS_GSAP.fromTo(rows,
    { autoAlpha: 0, y: 4 },
    { autoAlpha: 1, y: 0, duration: 0.3, ease: 'power2.out', stagger: { each: 0.03, from: 'start' }, overwrite: 'auto', clearProps: 'transform' });
}

/* Nav press feedback: quick scale pulse answering the click (transform only) */
document.addEventListener('click', e => {
  const btn = e.target.closest?.('.nav-item');
  if (!btn || !IMS_GSAP) return;
  IMS_GSAP.fromTo(btn, { scale: 0.96 }, { scale: 1, duration: 0.25, ease: 'power2.out', overwrite: 'auto', clearProps: 'transform' });
});

/* Dialog entrance: wrap showModal once, animate scale/opacity after open */
(function installDialogMotion() {
  const proto = HTMLDialogElement.prototype;
  if (!proto.showModal.__imsWrapped) {
    const orig = proto.showModal;
    proto.showModal = function () {
      orig.call(this); // native open first — animation must never block it
      try {
        if (IMS_GSAP) {
          IMS_GSAP.fromTo(this,
            { opacity: 0, scale: 0.97, y: 6 },
            { opacity: 1, scale: 1, y: 0, duration: 0.2, ease: 'power2.out', overwrite: 'auto', clearProps: 'transform' });
        }
      } catch (e) { /* animation is decoration only */ }
    };
    proto.showModal.__imsWrapped = true;
  }
  // Exit animation: wrap close() once — fade/scale out 150ms, then really close.
  // (Esc/backdrop native close bypasses this and simply closes instantly.)
  if (!proto.close.__imsWrapped) {
    const origClose = proto.close;
    proto.close = function () {
      if (typeof IMS_GSAP === 'undefined' || !IMS_GSAP || !this.open) { return origClose.call(this); }
      if (this.__imsClosing) return;
      this.__imsClosing = true;
      IMS_GSAP.to(this, {
        autoAlpha: 0, scale: 0.97, duration: 0.15, ease: 'power2.in', overwrite: 'auto',
        onComplete: () => {
          this.__imsClosing = false;
          IMS_GSAP.set(this, { clearProps: 'opacity,visibility,transform' });
          origClose.call(this);
        },
      });
    };
    proto.close.__imsWrapped = true;
  }
})();
