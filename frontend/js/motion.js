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
  if (!IMS_GSAP || !Number.isFinite(to)) { el.textContent = formatter(to); return; }
  const state = { v: 0 };
  IMS_GSAP.to(state, {
    v: to, duration: 0.55, ease: 'power2.out', overwrite: 'auto',
    onUpdate: () => { el.textContent = formatter(state.v); },
    onComplete: () => { el.textContent = formatter(to); },
  });
}

/* View entrance: stagger cards 40ms apart (loading-states guidance) */
function animateViewIn(viewEl) {
  if (!IMS_GSAP || !viewEl) return;
  const cards = viewEl.querySelectorAll(':scope .card, :scope .kpi');
  if (!cards.length) return;
  IMS_GSAP.fromTo(cards,
    { opacity: 0, y: 6 },
    { opacity: 1, y: 0, duration: 0.32, ease: 'power2.out', stagger: 0.04, overwrite: 'auto', clearProps: 'transform' });
}

/* Dialog entrance: wrap showModal once, animate scale/opacity after open */
(function installDialogMotion() {
  const proto = HTMLDialogElement.prototype;
  if (!proto.showModal.__imsWrapped) {
    const orig = proto.showModal;
    proto.showModal = function () {
      orig.call(this);
      if (IMS_GSAP) {
        IMS_GSAP.fromTo(this,
          { opacity: 0, scale: 0.97, y: 6 },
          { opacity: 1, scale: 1, y: 0, duration: 0.2, ease: 'power2.out', overwrite: 'auto', clearProps: 'transform' });
      }
    };
    proto.showModal.__imsWrapped = true;
  }
})();
