// Keep links usable for keyboard navigation and opening sections in a new tab.
const sections = {
  de: { '#seasons': '#jahreszeiten', '#cycle': '#kreislauf' },
  en: { '#jahreszeiten': '#seasons', '#kreislauf': '#cycle' }
};

function updateLanguageLinks() {
  const hash = window.location.hash;
  document.querySelectorAll('[data-language-link]').forEach(link => {
    link.hash = sections[link.hreflang][hash] ?? hash;
  });
}

updateLanguageLinks();
window.addEventListener('hashchange', updateLanguageLinks);
