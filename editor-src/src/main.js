// Editor WEB STUDIO: CodeMirror 6 di dalam Android WebView.
// Dibundel oleh `npm run build` (lihat build.mjs) menjadi app/src/main/assets/editor/editor.js.
//
// Kontrak dengan Kotlin (app/src/main/java/com/webstudio/editor/CodeEditor.kt):
//   Kotlin -> JS : window.wsEditor.openTab / activate / close / markSaved / getText / openSearch
//   JS -> Kotlin : window.Android.onReady / onDirty / onSaveRequest (jembatan @JavascriptInterface)
//
// Setiap tab memiliki EditorState sendiri, sehingga riwayat undo dan posisi kursor tetap terpisah.

import { EditorState } from "@codemirror/state";
import {
  EditorView, keymap, lineNumbers, highlightActiveLine, highlightActiveLineGutter,
  drawSelection, dropCursor, highlightSpecialChars,
} from "@codemirror/view";
import { defaultKeymap, history, historyKeymap, indentWithTab } from "@codemirror/commands";
import { search, searchKeymap, highlightSelectionMatches, openSearchPanel } from "@codemirror/search";
import {
  HighlightStyle, syntaxHighlighting, indentOnInput, bracketMatching, foldGutter, foldKeymap,
} from "@codemirror/language";
import { tags } from "@lezer/highlight";
import { html } from "@codemirror/lang-html";
import { css } from "@codemirror/lang-css";
import { javascript } from "@codemirror/lang-javascript";
import { json } from "@codemirror/lang-json";
import { markdown } from "@codemirror/lang-markdown";

// Warna dari PRD 7.2
const C = {
  bg: "#080B12", gutter: "#0D1320", panel: "#111827", border: "#263247",
  accent: "#168BFF", violet: "#795BFF", success: "#19D68C", warning: "#F5B942",
  error: "#FF465C", text: "#F1F5F9", muted: "#94A3B8",
};

const theme = EditorView.theme({
  "&": { color: C.text, backgroundColor: C.bg, height: "100%", fontSize: "13px" },
  ".cm-scroller": { fontFamily: "monospace", lineHeight: "1.5" },
  ".cm-content": { caretColor: C.accent },
  ".cm-cursor": { borderLeftColor: C.accent },
  ".cm-gutters": { backgroundColor: C.gutter, color: C.muted, borderRight: `1px solid ${C.border}` },
  ".cm-activeLine": { backgroundColor: "#16203080" },
  ".cm-activeLineGutter": { backgroundColor: C.panel, color: C.text },
  ".cm-selectionBackground, &.cm-focused .cm-selectionBackground": { backgroundColor: "#168BFF40" },
  ".cm-panels": { backgroundColor: C.panel, color: C.text },
  ".cm-panels.cm-panels-top": { borderBottom: `1px solid ${C.border}` },
  ".cm-searchMatch": { backgroundColor: "#F5B94250" },
  ".cm-searchMatch-selected": { backgroundColor: "#168BFF70" },
  ".cm-button": { backgroundColor: C.panel, border: `1px solid ${C.border}`, color: C.text },
  ".cm-textfield": { backgroundColor: C.bg, border: `1px solid ${C.border}`, color: C.text },
}, { dark: true });

const wsHighlight = HighlightStyle.define([
  { tag: [tags.keyword, tags.modifier, tags.operatorKeyword], color: C.violet },
  { tag: [tags.string, tags.special(tags.string)], color: C.success },
  { tag: [tags.number, tags.bool, tags.null, tags.atom], color: C.warning },
  { tag: [tags.comment, tags.lineComment, tags.blockComment], color: C.muted, fontStyle: "italic" },
  { tag: [tags.tagName, tags.typeName, tags.className], color: C.accent },
  { tag: [tags.propertyName, tags.attributeName], color: "#7DD3FC" },
  { tag: tags.function(tags.variableName), color: "#93C5FD" },
  { tag: tags.invalid, color: C.error },
]);

// Nama bahasa harus cocok dengan EditorLanguage.kt.
function langExtension(lang) {
  switch (lang) {
    case "html": return html();
    case "css": return css();
    case "javascript": return javascript();
    case "jsx": return javascript({ jsx: true });
    case "typescript": return javascript({ typescript: true });
    case "tsx": return javascript({ typescript: true, jsx: true });
    case "json": return json();
    case "markdown": return markdown();
    default: return [];
  }
}

// Jembatan ke Kotlin. Di luar Android (window.Android tidak ada) panggilan ini diabaikan.
const bridge = {
  ready() { window.Android?.onReady?.(); },
  dirty(id, dirty) { window.Android?.onDirty?.(id, dirty); },
  save(id) { window.Android?.onSaveRequest?.(id); },
};

// id -> { state, saved, dirty, sep }
//   saved : teks terakhir yang berhasil disimpan (format baris sama dengan sliceDoc)
//   sep   : "\r\n" jika file memakai CRLF, agar sliceDoc tidak mengubah akhir baris
const tabs = new Map();
let activeId = null;
let view = null;

function makeState(id, doc, lang, sep) {
  const extensions = [
    lineNumbers(),
    highlightActiveLineGutter(),
    highlightSpecialChars(),
    history(),
    foldGutter(),
    drawSelection(),
    dropCursor(),
    EditorState.allowMultipleSelections.of(true),
    indentOnInput(),
    syntaxHighlighting(wsHighlight),
    bracketMatching(),
    highlightActiveLine(),
    highlightSelectionMatches(),
    search({ top: true }),
    keymap.of([
      {
        key: "Mod-s",
        run: () => {
          if (id !== null) bridge.save(id);
          return true; // mencegah dialog simpan bawaan browser
        },
      },
      indentWithTab,
      ...defaultKeymap,
      ...historyKeymap,
      ...searchKeymap,
      ...foldKeymap,
    ]),
    theme,
    langExtension(lang),
    EditorView.updateListener.of((update) => {
      if (update.docChanged && id !== null) refreshDirty(id);
    }),
  ];
  if (sep) extensions.push(EditorState.lineSeparator.of(sep));
  return EditorState.create({ doc, extensions });
}

// State yang sedang tampil: untuk tab aktif ambil dari view, selain itu dari tabel.
function currentState(id) {
  if (id === activeId && view) return view.state;
  return tabs.get(id)?.state ?? null;
}

function refreshDirty(id) {
  const tab = tabs.get(id);
  const state = currentState(id);
  if (!tab || !state) return;
  const dirty = state.sliceDoc() !== tab.saved;
  if (dirty !== tab.dirty) {
    tab.dirty = dirty;
    bridge.dirty(id, dirty);
  }
}

function activateTab(id) {
  const tab = tabs.get(id);
  if (!tab || !view) return false;
  if (activeId !== null && activeId !== id) {
    const prev = tabs.get(activeId);
    if (prev) prev.state = view.state; // simpan kondisi tab yang ditinggalkan
  }
  activeId = id;
  view.setState(tab.state);
  return true;
}

function closeTab(id) {
  if (!tabs.has(id)) return false;
  const wasActive = activeId === id;
  tabs.delete(id);
  if (wasActive) {
    activeId = null;
    const next = [...tabs.keys()].pop() ?? null;
    if (next !== null) activateTab(next);
    else view.setState(makeState(null, "", "plain", null));
  }
  return true;
}

window.wsEditor = {
  openTab(id, lang, text) {
    if (tabs.has(id)) return activateTab(id);
    const sep = text.includes("\r\n") ? "\r\n" : null;
    tabs.set(id, {
      state: makeState(id, text, lang, sep),
      saved: text,
      dirty: false,
      sep,
    });
    return activateTab(id);
  },
  activate(id) {
    return activateTab(id);
  },
  close(id) {
    return closeTab(id);
  },
  markSaved(id, text) {
    const tab = tabs.get(id);
    if (!tab) return false;
    tab.saved = text; // teks yang benar-benar tertulis ke disk
    refreshDirty(id);
    return true;
  },
  getText(id) {
    const state = currentState(id);
    return state ? state.sliceDoc() : null;
  },
  openSearch() {
    if (!view) return false;
    openSearchPanel(view);
    return true;
  },
};

// Editor awal kosong, menunggu tab pertama dari Kotlin.
view = new EditorView({
  parent: document.getElementById("editor"),
  state: makeState(null, "", "plain", null),
});

bridge.ready();
