import { EditorState, Compartment } from '@codemirror/state';
import {
  EditorView,
  keymap,
  lineNumbers,
  highlightActiveLine,
  highlightActiveLineGutter,
  drawSelection,
  dropCursor,
  rectangularSelection,
  crosshairCursor,
  highlightSpecialChars,
  hoverTooltip,
  placeholder as cmPlaceholder,
  tooltips
} from '@codemirror/view';
import {
  defaultKeymap,
  history,
  historyKeymap,
  indentWithTab
} from '@codemirror/commands';
import {
  defaultHighlightStyle,
  syntaxHighlighting,
  indentOnInput,
  bracketMatching,
  foldGutter,
  foldKeymap
} from '@codemirror/language';
import {
  autocompletion,
  completionKeymap,
  closeBrackets,
  closeBracketsKeymap
} from '@codemirror/autocomplete';
import { linter, lintGutter, forceLinting } from '@codemirror/lint';
import { searchKeymap, highlightSelectionMatches } from '@codemirror/search';
import { json } from '@codemirror/lang-json';
import { getLanguageService } from 'vscode-json-languageservice';
import { TextDocument } from 'vscode-languageserver-textdocument';

const instances = new Map();

function mapCompletionKind(kind) {
  // LSP CompletionItemKind -> CodeMirror completion type
  switch (kind) {
    case 10: // Property
      return 'property';
    case 12: // Value
      return 'constant';
    case 13: // Enum
    case 20: // EnumMember
      return 'enum';
    case 14: // Keyword
      return 'keyword';
    case 15: // Snippet
      return 'text';
    case 6: // Variable
      return 'variable';
    default:
      return 'text';
  }
}

function unescapeMarkdown(text) {
  if (!text) return '';
  return text.replace(/\\([\\`*_{}\[\]()#+\-.!~|<>])/g, '$1');
}

function extractDocText(doc) {
  if (!doc) return '';
  if (typeof doc === 'string') return unescapeMarkdown(doc);
  if (typeof doc.value === 'string') return unescapeMarkdown(doc.value);
  return '';
}

function parseLspSnippet(rawText) {
  // Convert LSP snippet syntax ($1, ${1:default}, $0) to plain text + cursor range
  let result = '';
  let cursorStart = -1;
  let cursorEnd = -1;
  let i = 0;

  while (i < rawText.length) {
    const ch = rawText[i];
    if (ch === '\\' && i + 1 < rawText.length) {
      const next = rawText[i + 1];
      if (next === '$' || next === '}' || next === '\\') {
        result += next;
        i += 2;
        continue;
      }
    }
    if (ch === '$') {
      // ${N:placeholder} or ${N}
      const braceMatch = /^\$\{(\d+)(?::((?:\\.|[^}\\])*))?\}/.exec(rawText.slice(i));
      if (braceMatch) {
        const tabstop = Number(braceMatch[1]);
        const defaultVal = (braceMatch[2] || '').replace(/\\([$}\\])/g, '$1');
        const start = result.length;
        result += defaultVal;
        const end = result.length;
        if (cursorStart === -1 || tabstop === 1) {
          cursorStart = start;
          cursorEnd = end;
        }
        i += braceMatch[0].length;
        continue;
      }
      // $N
      const numMatch = /^\$(\d+)/.exec(rawText.slice(i));
      if (numMatch) {
        const tabstop = Number(numMatch[1]);
        if (cursorStart === -1 || tabstop === 1) {
          cursorStart = result.length;
          cursorEnd = result.length;
        }
        i += numMatch[0].length;
        continue;
      }
    }
    result += ch;
    i++;
  }

  if (cursorStart === -1) {
    cursorStart = result.length;
    cursorEnd = result.length;
  }
  return { text: result, cursorStart, cursorEnd };
}

function createEditorTheme() {
  return EditorView.theme({
    '&': {
      height: '100%',
      minHeight: '220px',
      border: '1px solid #cbd5e0',
      borderRadius: '4px',
      backgroundColor: '#ffffff',
      fontSize: '12.5px'
    },
    '&.cm-focused': {
      outline: 'none',
      borderColor: '#3182ce',
      boxShadow: '0 0 0 1px rgba(49, 130, 206, 0.35)'
    },
    '.cm-scroller': {
      overflow: 'auto',
      fontFamily: 'ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, "Liberation Mono", "Courier New", monospace',
      lineHeight: '1.45'
    },
    '.cm-gutters': {
      backgroundColor: '#f8fafc',
      borderRight: '1px solid #e2e8f0',
      color: '#94a3b8'
    },
    '.cm-tooltip': {
      zIndex: '9999'
    },
    '.cm-tooltip-autocomplete': {
      border: '1px solid #cbd5e0',
      borderRadius: '4px',
      boxShadow: '0 4px 12px rgba(15, 23, 42, 0.12)'
    },
    '.cm-json-hover': {
      padding: '6px 10px',
      maxWidth: '420px',
      fontSize: '12px',
      lineHeight: '1.45',
      whiteSpace: 'pre-wrap',
      backgroundColor: '#ffffff',
      color: '#1e293b',
      border: '1px solid #cbd5e0',
      borderRadius: '4px',
      boxShadow: '0 4px 12px rgba(15, 23, 42, 0.12)'
    }
  });
}

function sendValueToZk(uuid, value) {
  if (typeof zk === 'undefined' || typeof zAu === 'undefined') return;
  const wgt = zk.Widget.$('#' + uuid);
  if (!wgt) return;
  zAu.send(new zk.Event(wgt, 'onJsonChange', { value }, { toServer: true }));
}

function mount(uuid, options) {
  destroy(uuid);

  const container = document.getElementById(uuid);
  if (!container) return;

  const opts = options || {};
  const docUri = 'inmemory://idempiere/' + uuid + '.json';
  const schemaUri = 'inmemory://idempiere/' + uuid + '.schema.json';

  const jsonService = getLanguageService({});

  let currentSchema = null;
  let docVersion = 1;
  let suppressSync = false;
  let syncTimer = null;
  let lastSentValue = typeof opts.value === 'string' ? opts.value : '';

  function configureSchema(schemaJson) {
    currentSchema = null;
    if (schemaJson && typeof schemaJson === 'string' && schemaJson.trim().length > 0) {
      try {
        currentSchema = JSON.parse(schemaJson);
      } catch (e) {
        currentSchema = null;
      }
    } else if (schemaJson && typeof schemaJson === 'object') {
      currentSchema = schemaJson;
    }

    if (currentSchema) {
      jsonService.configure({
        validate: true,
        allowComments: false,
        schemas: [
          {
            uri: schemaUri,
            fileMatch: [docUri],
            schema: currentSchema
          }
        ]
      });
    } else {
      jsonService.configure({
        validate: true,
        allowComments: false,
        schemas: []
      });
    }
  }

  configureSchema(opts.schema);

  function buildTextDocument(text) {
    return TextDocument.create(docUri, 'json', docVersion++, text);
  }

  const readOnlyCompartment = new Compartment();
  const placeholderCompartment = new Compartment();

  const jsonLinter = linter(
    async (view) => {
      const text = view.state.doc.toString();
      if (!text || text.trim().length === 0) {
        return [];
      }
      const textDoc = buildTextDocument(text);
      const jsonDoc = jsonService.parseJSONDocument(textDoc);
      const lspDiagnostics = await jsonService.doValidation(textDoc, jsonDoc);
      if (!lspDiagnostics || lspDiagnostics.length === 0) {
        return [];
      }
      const docLen = text.length;
      return lspDiagnostics.map((d) => {
        const from = Math.max(0, Math.min(docLen, textDoc.offsetAt(d.range.start)));
        const to = Math.max(from, Math.min(docLen, textDoc.offsetAt(d.range.end)));
        const severity =
          d.severity === 1 ? 'error' : d.severity === 2 ? 'warning' : 'info';
        return {
          from,
          to,
          severity,
          message: d.message
        };
      });
    },
    { delay: 400 }
  );

  const jsonCompletion = autocompletion({
    activateOnTyping: true,
    override: [
      async (context) => {
        const text = context.state.doc.toString();
        const textDoc = buildTextDocument(text);
        const jsonDoc = jsonService.parseJSONDocument(textDoc);
        const lspPos = textDoc.positionAt(context.pos);
        const list = await jsonService.doComplete(textDoc, lspPos, jsonDoc);
        if (!list || !list.items || list.items.length === 0) {
          return null;
        }

        // Determine replacement start offset from the first textEdit if available
        let defaultFrom = context.pos;
        const word = context.matchBefore(/["\w$-]*/);
        if (word) {
          defaultFrom = word.from;
        }

        const options = list.items.map((item) => {
          const docStr = extractDocText(item.documentation);
          const completion = {
            label: item.label,
            type: mapCompletionKind(item.kind),
            detail: item.detail || undefined,
            info: docStr || undefined,
            apply: (view, _comp, from, to) => {
              let start = from;
              let end = to;
              let rawInsert = item.insertText != null ? item.insertText : item.label;

              if (item.textEdit && item.textEdit.range) {
                start = Math.max(0, Math.min(text.length, textDoc.offsetAt(item.textEdit.range.start)));
                end = Math.max(start, Math.min(text.length, textDoc.offsetAt(item.textEdit.range.end)));
                rawInsert = item.textEdit.newText;
              }

              // Clamp against current view doc length in case of concurrent edits
              const curLen = view.state.doc.length;
              start = Math.max(0, Math.min(curLen, start));
              end = Math.max(start, Math.min(curLen, end));

              if (item.insertTextFormat === 2) {
                const parsed = parseLspSnippet(rawInsert);
                view.dispatch({
                  changes: { from: start, to: end, insert: parsed.text },
                  selection: {
                    anchor: start + parsed.cursorStart,
                    head: start + parsed.cursorEnd
                  }
                });
              } else {
                view.dispatch({
                  changes: { from: start, to: end, insert: rawInsert },
                  selection: { anchor: start + rawInsert.length }
                });
              }
            }
          };
          return completion;
        });

        return {
          from: defaultFrom,
          options,
          filter: true
        };
      }
    ]
  });

  const jsonHover = hoverTooltip(async (view, pos) => {
    const text = view.state.doc.toString();
    if (!text || text.trim().length === 0) return null;
    const textDoc = buildTextDocument(text);
    const jsonDoc = jsonService.parseJSONDocument(textDoc);
    const hover = await jsonService.doHover(textDoc, textDoc.positionAt(pos), jsonDoc);
    if (!hover || !hover.contents) return null;

    let parts = [];
    if (Array.isArray(hover.contents)) {
      parts = hover.contents.map((c) => extractDocText(c)).filter(Boolean);
    } else {
      const single = extractDocText(hover.contents);
      if (single) parts = [single];
    }
    const contentText = parts.join('\n').trim();
    if (!contentText) return null;

    let from = pos;
    let to = pos;
    if (hover.range) {
      from = Math.max(0, Math.min(text.length, textDoc.offsetAt(hover.range.start)));
      to = Math.max(from, Math.min(text.length, textDoc.offsetAt(hover.range.end)));
    }

    return {
      pos: from,
      end: to,
      above: true,
      create() {
        const dom = document.createElement('div');
        dom.className = 'cm-json-hover';
        dom.textContent = contentText;
        return { dom };
      }
    };
  });

  function flushSync(view) {
    if (syncTimer) {
      clearTimeout(syncTimer);
      syncTimer = null;
    }
    const val = view.state.doc.toString();
    if (val !== lastSentValue) {
      lastSentValue = val;
      sendValueToZk(uuid, val);
    }
  }

  const updateListener = EditorView.updateListener.of((update) => {
    if (update.docChanged && !suppressSync) {
      if (syncTimer) clearTimeout(syncTimer);
      syncTimer = setTimeout(() => {
        syncTimer = null;
        const val = update.view.state.doc.toString();
        if (val !== lastSentValue) {
          lastSentValue = val;
          sendValueToZk(uuid, val);
        }
      }, 300);
    }
  });

  const blurHandler = EditorView.domEventHandlers({
    blur: (_event, view) => {
      if (!suppressSync) {
        flushSync(view);
      }
    }
  });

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
    syntaxHighlighting(defaultHighlightStyle, { fallback: true }),
    bracketMatching(),
    closeBrackets(),
    rectangularSelection(),
    crosshairCursor(),
    highlightActiveLine(),
    highlightSelectionMatches(),
    keymap.of([
      ...closeBracketsKeymap,
      ...defaultKeymap,
      ...searchKeymap,
      ...historyKeymap,
      ...foldKeymap,
      ...completionKeymap,
      indentWithTab
    ]),
    json(),
    jsonLinter,
    lintGutter(),
    jsonCompletion,
    jsonHover,
    EditorView.lineWrapping,
    tooltips({ position: 'fixed' }),
    createEditorTheme(),
    readOnlyCompartment.of([
      EditorState.readOnly.of(!!opts.readonly),
      EditorView.editable.of(!opts.readonly)
    ]),
    placeholderCompartment.of(opts.placeholder ? cmPlaceholder(opts.placeholder) : []),
    updateListener,
    blurHandler
  ];

  container.innerHTML = '';
  const view = new EditorView({
    state: EditorState.create({
      doc: lastSentValue,
      extensions
    }),
    parent: container
  });

  instances.set(uuid, {
    view,
    readOnlyCompartment,
    placeholderCompartment,
    configureSchema,
    setValue(newVal) {
      const str = typeof newVal === 'string' ? newVal : '';
      if (syncTimer) {
        clearTimeout(syncTimer);
        syncTimer = null;
      }
      lastSentValue = str;
      const cur = view.state.doc.toString();
      if (cur === str) return;
      suppressSync = true;
      try {
        view.dispatch({
          changes: { from: 0, to: cur.length, insert: str }
        });
      } finally {
        suppressSync = false;
      }
    },
    setSchema(schemaJson) {
      configureSchema(schemaJson);
      forceLinting(view);
    },
    setReadonly(readonly) {
      view.dispatch({
        effects: readOnlyCompartment.reconfigure([
          EditorState.readOnly.of(!!readonly),
          EditorView.editable.of(!readonly)
        ])
      });
    },
    setPlaceholder(text) {
      view.dispatch({
        effects: placeholderCompartment.reconfigure(text ? cmPlaceholder(text) : [])
      });
    },
    focus() {
      view.focus();
    },
    selectRange(from, to) {
      const len = view.state.doc.length;
      const start = Math.max(0, Math.min(len, Number(from) || 0));
      const end = Math.max(start, Math.min(len, Number(to) || start));
      view.dispatch({
        selection: { anchor: start, head: end },
        effects: EditorView.scrollIntoView(start, { y: 'center' })
      });
      view.focus();
    },
    destroy() {
      if (syncTimer) {
        clearTimeout(syncTimer);
        syncTimer = null;
      }
      view.destroy();
    }
  });
}

function setValue(uuid, value) {
  const inst = instances.get(uuid);
  if (inst) {
    inst.setValue(value);
  }
}

function setSchema(uuid, schemaJson) {
  const inst = instances.get(uuid);
  if (inst) {
    inst.setSchema(schemaJson);
  }
}

function setReadonly(uuid, readonly) {
  const inst = instances.get(uuid);
  if (inst) {
    inst.setReadonly(readonly);
  }
}

function setPlaceholder(uuid, text) {
  const inst = instances.get(uuid);
  if (inst) {
    inst.setPlaceholder(text);
  }
}

function focus(uuid) {
  const inst = instances.get(uuid);
  if (inst) {
    inst.focus();
  }
}

function selectRange(uuid, from, to) {
  const inst = instances.get(uuid);
  if (inst) {
    inst.selectRange(from, to);
  }
}

function destroy(uuid) {
  const inst = instances.get(uuid);
  if (inst) {
    inst.destroy();
    instances.delete(uuid);
  }
}

window.idempiere = window.idempiere || {};
window.idempiere.jsonEditor = {
  mount,
  setValue,
  setSchema,
  setReadonly,
  setPlaceholder,
  focus,
  selectRange,
  destroy
};
