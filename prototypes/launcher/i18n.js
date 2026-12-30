"use strict";

// Shows the launcher in another language. The page and the code stay in Uzbek; every text that
// reaches the screen is looked up in the chosen dictionary (i18n/<lang>.js, built from
// tools/i18n/<lang>.json). A text that is not in it as a whole has its known pieces replaced,
// longest first, because the code joins many sentences from pieces and numbers.
// Written for the head unit's WebView (Chrome 74).
const I18n = (() => {
  const LANGUAGES = ["uz", "ru", "en", "tr", "kk", "ky"];
  const STORE = "byd-launcher:lang";
  const ATTRIBUTES = ["aria-label", "title", "placeholder", "alt"];
  const LETTER = "[\\p{L}\\p{M}‘’ʻʼ]";
  const SKIP = "script, style, [translate=no], .icon, .analytics-icon";
  const HAS_LETTER = /\p{L}/u;
  const compiled = {};
  let lang = "uz";
  let observer = null;

  function stored() {
    try {
      const saved = localStorage.getItem(STORE);
      return LANGUAGES.indexOf(saved) >= 0 ? saved : "uz";
    } catch (restricted) {
      return "uz";
    }
  }

  function compile(code) {
    if (compiled[code]) return compiled[code];
    const words = (window.BYD_I18N && window.BYD_I18N[code]) || {};
    const edge = new RegExp(LETTER, "u");
    const keys = Object.keys(words).filter((key) => key.length >= 3 && words[key] !== key)
      .sort((a, b) => b.length - a.length);
    const parts = keys.map((key) => {
      const body = key.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
      return (edge.test(key[0]) ? "(?<!" + LETTER + ")" : "") + body
        + (edge.test(key[key.length - 1]) ? "(?!" + LETTER + ")" : "");
    });
    compiled[code] = {
      words,
      pieces: parts.length ? new RegExp(parts.join("|"), "gu") : null,
      cache: new Map(),
    };
    return compiled[code];
  }

  /** The text in the chosen language; the text itself when there is nothing to change. */
  function translate(text) {
    if (lang === "uz" || !text || !HAS_LETTER.test(text)) return text;
    const table = compile(lang);
    const known = table.cache.get(text);
    if (known !== undefined) return known;
    // The page keeps numbers and units together with no-break spaces; the dictionaries use plain ones.
    const plain = text.replace(/\u00a0/g, " ");
    const core = plain.trim();
    let result = text;
    if (core) {
      const whole = table.words[core];
      if (whole !== undefined) result = plain.replace(core, () => whole);
      else if (table.pieces) {
        const pieced = plain.replace(table.pieces, (piece) => table.words[piece]);
        if (pieced !== plain) result = pieced;
      }
    }
    if (table.cache.size > 4000) table.cache.clear();
    table.cache.set(text, result);
    return result;
  }

  function skipped(element) {
    return !element || (element.closest && element.closest(SKIP) !== null);
  }

  // A text node remembers the Uzbek it was given and what it was turned into. When the page
  // writes something new, the node no longer matches what was put there, and it is read again.
  function showText(node) {
    if (node.nodeValue !== node.i18nShown) node.i18nSource = node.nodeValue;
    const shown = translate(node.i18nSource);
    node.i18nShown = shown;
    if (node.nodeValue !== shown) node.nodeValue = shown;
  }

  function showAttributes(element) {
    for (const name of ATTRIBUTES) {
      if (!element.hasAttribute(name)) continue;
      const value = element.getAttribute(name);
      const memory = element.i18nAttributes || (element.i18nAttributes = {});
      const kept = memory[name];
      if (!kept || kept.shown !== value) memory[name] = { source: value, shown: value };
      const shown = translate(memory[name].source);
      memory[name].shown = shown;
      if (value !== shown) element.setAttribute(name, shown);
    }
  }

  function show(root) {
    if (root.nodeType === Node.TEXT_NODE) {
      if (!skipped(root.parentElement)) showText(root);
      return;
    }
    if (root.nodeType !== Node.ELEMENT_NODE || skipped(root)) return;
    showAttributes(root);
    const walker = document.createTreeWalker(root, NodeFilter.SHOW_ELEMENT | NodeFilter.SHOW_TEXT, {
      acceptNode(node) {
        if (node.nodeType === Node.TEXT_NODE) return NodeFilter.FILTER_ACCEPT;
        return node.matches(SKIP) ? NodeFilter.FILTER_REJECT : NodeFilter.FILTER_ACCEPT;
      },
    });
    for (let node = walker.nextNode(); node; node = walker.nextNode()) {
      if (node.nodeType === Node.TEXT_NODE) showText(node);
      else showAttributes(node);
    }
  }

  function watch() {
    if (observer || lang === "uz") return;
    observer = new MutationObserver((changes) => {
      for (const change of changes) {
        if (change.type === "characterData") show(change.target);
        else if (change.type === "attributes") {
          if (!skipped(change.target)) showAttributes(change.target);
        } else {
          for (const node of change.addedNodes) show(node);
        }
      }
    });
    observer.observe(document.body, {
      subtree: true, childList: true, characterData: true, attributes: true, attributeFilter: ATTRIBUTES,
    });
  }

  function apply() {
    document.documentElement.lang = lang;
    if (!document.body) return;
    if (lang === "uz") {
      if (observer) {
        observer.disconnect();
        observer = null;
      }
      restore();
      return;
    }
    show(document.body);
    watch();
  }

  // Back to Uzbek: every node gets the text the page gave it.
  function restore() {
    const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_ELEMENT | NodeFilter.SHOW_TEXT);
    for (let node = walker.nextNode(); node; node = walker.nextNode()) {
      if (node.nodeType === Node.TEXT_NODE) {
        if (node.i18nShown !== undefined && node.nodeValue === node.i18nShown) node.nodeValue = node.i18nSource;
        node.i18nShown = undefined;
      } else if (node.i18nAttributes) {
        for (const name of Object.keys(node.i18nAttributes)) {
          const kept = node.i18nAttributes[name];
          if (node.getAttribute(name) === kept.shown) node.setAttribute(name, kept.source);
        }
        node.i18nAttributes = null;
      }
    }
  }

  function set(code) {
    lang = LANGUAGES.indexOf(code) >= 0 ? code : "uz";
    try {
      localStorage.setItem(STORE, lang);
    } catch (restricted) {
      // The choice still holds until the page is closed.
    }
    apply();
    return lang;
  }

  lang = stored();
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", apply);
  else apply();

  return {
    languages: LANGUAGES,
    get language() { return lang; },
    set,
    translate,
  };
})();
