'use strict';

const german = document.documentElement.lang === 'de';
const lightbox = document.querySelector('[data-lightbox]');
// The hero opens the first scene without adding a ninth slide.
const gallery = Array.from(document.querySelectorAll('.gallery [data-gallery]'));

if (lightbox && gallery.length && typeof lightbox.showModal === 'function') {
  const fullImage = lightbox.querySelector('img');
  const caption = lightbox.querySelector('[data-caption]');
  const position = lightbox.querySelector('[data-position]');
  const count = lightbox.querySelector('[data-count]');
  const closeButton = lightbox.querySelector('[data-close]');
  const zoomButton = lightbox.querySelector('[data-zoom]');
  const viewport = lightbox.querySelector('#lightbox-view');
  let current = 0;
  let opener;

  function setZoom(zoomed) {
    zoomButton.setAttribute('aria-pressed', String(zoomed));
    viewport.dataset.zoomed = String(zoomed);
    viewport.scrollTo({ top: 0, left: 0, behavior: 'instant' });
  }

  function show(index) {
    setZoom(false);
    lightbox.scrollTop = 0;
    current = (index + gallery.length) % gallery.length;
    const link = gallery[current];
    fullImage.src = link.href;
    fullImage.alt = link.querySelector('img').alt;
    count.textContent = `${current + 1} / ${gallery.length}`;
    position.textContent = german
      ? `Bild ${current + 1} von ${gallery.length}. `
      : `Image ${current + 1} of ${gallery.length}. `;
    caption.textContent = link.closest('figure').querySelector('figcaption').textContent.trim();
  }

  for (const link of document.querySelectorAll('[data-gallery]')) {
    link.setAttribute('aria-haspopup', 'dialog');
    link.addEventListener('click', event => {
      if (event.button !== 0 || event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
      const index = gallery.findIndex(item => item.href === link.href);
      if (index < 0) return;
      event.preventDefault();
      opener = link;
      show(index);
      lightbox.showModal();
      closeButton.focus();
    });
  }

  lightbox.querySelector('[data-previous]').addEventListener('click', () => show(current - 1));
  lightbox.querySelector('[data-next]').addEventListener('click', () => show(current + 1));
  zoomButton.addEventListener('click', () => {
    const zoomed = viewport.dataset.zoomed !== 'true';
    setZoom(zoomed);
    if (zoomed) viewport.focus();
  });
  closeButton.addEventListener('click', () => lightbox.close());
  lightbox.addEventListener('close', () => {
    fullImage.removeAttribute('src');
    fullImage.alt = caption.textContent = position.textContent = count.textContent = '';
    opener?.focus();
    opener = undefined;
  });
  lightbox.addEventListener('keydown', event => {
    if (event.metaKey || event.ctrlKey || event.shiftKey || event.altKey) return;
    if (event.target === viewport && viewport.dataset.zoomed === 'true') return; // Pan with the arrow keys.
    switch (event.key) {
      case 'ArrowLeft': show(current - 1); break;
      case 'ArrowRight': show(current + 1); break;
      case 'Home': show(0); break;
      case 'End': show(gallery.length - 1); break;
      default: return; // Native dialog handles Escape and Tab.
    }
    event.preventDefault();
  });
  lightbox.addEventListener('click', event => {
    if (event.target !== lightbox) return;
    const bounds = lightbox.getBoundingClientRect();
    if (event.clientX < bounds.left || event.clientX > bounds.right ||
        event.clientY < bounds.top || event.clientY > bounds.bottom) lightbox.close();
  });
}
