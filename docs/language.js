'use strict';

// Wiki anchors and shared IDs stay identical across translations.
const sections = {
  de: { '#gallery': '#galerie', '#seasons': '#jahreszeiten', '#cycle': '#kreislauf' },
  en: { '#galerie': '#gallery', '#jahreszeiten': '#seasons', '#kreislauf': '#cycle' }
};

function updateLanguageLinks() {
  const hash = window.location.hash;
  document.querySelectorAll('[data-language-link]').forEach(link => {
    link.hash = sections[link.hreflang][hash] ?? hash;
  });
}

updateLanguageLinks();
window.addEventListener('hashchange', updateLanguageLinks);
