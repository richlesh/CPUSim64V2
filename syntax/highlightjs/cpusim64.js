/*
 * highlight.js language definition for CPUSim64 assembly language.
 *
 * Browser / WebView: load this file after highlight.js.  It registers the
 * language as "cpusim64" (aliases "cpusim" and "cpusim64asm"), so a fenced
 * block such as
 *
 *     ```cpusim64
 *     MAIN:  move  r1, 42
 *            stop
 *     ```
 *
 * is highlighted.
 *
 * Node.js:  const hljs = require('highlight.js');
 *           hljs.registerLanguage('cpusim64', require('./cpusim64.js'));
 *
 * The token rules follow cpusim64/src/main/antlr4/CPUSim64.g4 and
 * PreprocessorLexer.g4.  Mnemonics, registers, directives and preprocessor
 * words are not case sensitive.
 */
(function () {
  'use strict';

  function cpusim64(hljs) {
    // [mM][oO][vV][eE] style pattern so the rest of the definition can stay case sensitive
    const ci = (word) => word.replace(/[a-zA-Z]/g, (c) => '[' + c.toLowerCase() + c.toUpperCase() + ']');
    const ciAlternation = (words) =>
      words.slice().sort((a, b) => b.length - a.length).map(ci).join('|');

    // Mnemonics, including the abbreviations the assembler accepts
    const MNEMONICS = [
      'nop', 'debug', 'clear', 'move', 'mov', 'load', 'loa', 'store', 'sto', 'st',
      'ldb', 'stb', 'ldcr', 'stcr', 'iret', 'pop', 'push', 'jump', 'call',
      'return', 'ret', 'interrupt', 'int', 'stop', 'neg', 'add', 'sub', 'mult', 'mul',
      'div', 'recip', 'compl', 'not', 'and', 'or', 'xor', 'test', 'tst', 'cmp',
      'lshift', 'lsh', 'rshift', 'rsh', 'arshift', 'arsh', 'lrotate', 'lrot',
      'rrotate', 'rrot', 'in', 'out', 'pack', 'pack64', 'unpack', 'unpack64', 'cas',
      'endian', 'save', 'restore', 'rest', 'readonly'
    ];

    // Condition codes used by JUMP, CALL and MOVE
    const CONDITIONS = [
      'u', 'z', 'nz', 'eq', 'ne', 'n', 'lt', 'p', 'gt', 'nn', 'ge', 'np', 'le',
      'o', 'no', 'pe', 'po'
    ];

    const DIRECTIVES = [
      'dci', 'dcf', 'dca', 'dcb', 'dcc', 'dcw', 'dcs', 'org', 'line_begin', 'line_end',
      'line', 'source_end', 'source', 'block_end', 'block'
    ];

    const IDENT = '[A-Za-z_$][\\w$]*';

    const ESCAPE = {
      scope: 'char.escape',
      match: /\\(?:[0btnfr"'\\]|[uU]\{[0-9A-Fa-f]+\})/
    };

    const STRING = {
      scope: 'string',
      begin: /"/,
      end: /"/,
      illegal: /\n/,
      contains: [ESCAPE]
    };

    const CHAR = {
      scope: 'string',
      begin: /'(?:\\(?:[0btnfr"'\\]|[uU]\{[0-9A-Fa-f]+\})|[^'\\\n])'/
    };

    // .line «file.asm» 12
    const FILE_NAME = {
      scope: 'string',
      begin: /«/,
      end: /»/,
      illegal: /\n/
    };

    const NUMBER = {
      scope: 'number',
      relevance: 0,
      variants: [
        { match: /-?\b0[xX][0-9A-Fa-f]+\b/ },
        { match: /-?\b\d+\.\d*(?:[eE][+-]?\d+)?\b/ },
        { match: /-?\.\d+(?:[eE][+-]?\d+)?\b/ },
        { match: /-?\b\d+(?:[eE][+-]?\d+)?\b/ }
      ]
    };

    // ${name} and ${...} in macros and functions
    const PLACEHOLDER = {
      scope: 'subst',
      match: /\$\{(?:[A-Za-z_]\w*|\.\.\.)\}/
    };

    const REGISTER = {
      scope: 'variable.language',
      match: new RegExp('\\b(?:[rR]\\d+|[fF]\\d+|' + ciAlternation(['sp', 'sf', 'pc', 'sr']) + ')\\b')
    };

    // JUMP z, label    CALL nz, label    MOVE ge, r1, r2, r3
    const CONDITION = {
      match: [
        new RegExp('\\b(?:' + ciAlternation(['jump', 'call', 'move', 'mov']) + ')'),
        /[ \t]+/,
        new RegExp('(?:' + ciAlternation(CONDITIONS) + ')(?=[ \\t]*,)')
      ],
      scope: { 1: 'keyword', 3: 'literal' }
    };

    const MNEMONIC = {
      scope: 'keyword',
      begin: new RegExp('\\b(?:' + ciAlternation(MNEMONICS) + ')\\b(?![:\\w$])')
    };

    const DATA_DIRECTIVE = {
      scope: 'built_in',
      begin: new RegExp('\\.(?:' + ciAlternation(DIRECTIVES) + ')\\b')
    };

    // A label at the start of a line:   MAIN:   loop_1:
    const LABEL = {
      scope: 'symbol',
      begin: new RegExp('^[ \\t]*' + IDENT + ':')
    };

    // #include <system/io.asm>
    const INCLUDE = {
      scope: 'meta',
      begin: new RegExp('#' + ci('include') + '\\b'),
      end: /$/,
      contains: [
        { scope: 'string', begin: /</, end: />/, illegal: /\n/ },
        STRING,
        hljs.C_LINE_COMMENT_MODE,
        hljs.C_BLOCK_COMMENT_MODE
      ]
    };

    // #def_func name(...)   #call name(...)   #macro NAME(...)   #def_macro NAME(...)
    const NAMED_DIRECTIVE = {
      match: [
        new RegExp('#(?:' + ciAlternation(['def_function', 'define_function', 'def_func', 'define_func',
          'def_macro', 'define_macro', 'call', 'macro']) + ')'),
        /[ \t]+/,
        new RegExp(IDENT)
      ],
      scope: { 1: 'meta', 3: 'title.function' }
    };

    // #define NAME value   #undef NAME
    const DEFINE_DIRECTIVE = {
      match: [
        new RegExp('#(?:' + ciAlternation(['define', 'undef', 'ifdef', 'ifndef']) + ')'),
        /[ \t]+/,
        new RegExp(IDENT)
      ],
      scope: { 1: 'meta', 3: 'variable.constant' }
    };

    // #global NAME: .dci 0
    const GLOBAL_DIRECTIVE = {
      match: [new RegExp('#' + ci('global')), /[ \t]+/, new RegExp(IDENT + ':')],
      scope: { 1: 'meta', 3: 'symbol' }
    };

    // Any other #word is a preprocessor directive:  #if_cond  #var  #export  #end_func ...
    const PREPROCESSOR = {
      scope: 'meta',
      begin: /#[A-Za-z_]+/
    };

    const FUNCTION_CALL = {
      scope: 'title.function.invoke',
      relevance: 0,
      begin: new RegExp('\\b' + IDENT + '(?=\\()')
    };

    const CONSTANT = {
      scope: 'variable.constant',
      relevance: 0,
      match: /\b[A-Z_][A-Z0-9_]{2,}\b/
    };

    const COMPARISON = {
      scope: 'operator',
      relevance: 0,
      match: /[=!<>]=|<|>/
    };

    return {
      name: 'CPUSim64 Assembly',
      aliases: ['cpusim', 'cpusim64asm'],
      case_insensitive: false,
      contains: [
        hljs.C_LINE_COMMENT_MODE,
        hljs.C_BLOCK_COMMENT_MODE,
        INCLUDE,
        NAMED_DIRECTIVE,
        DEFINE_DIRECTIVE,
        GLOBAL_DIRECTIVE,
        PREPROCESSOR,
        STRING,
        CHAR,
        FILE_NAME,
        PLACEHOLDER,
        LABEL,
        DATA_DIRECTIVE,
        CONDITION,
        MNEMONIC,
        REGISTER,
        NUMBER,
        FUNCTION_CALL,
        CONSTANT,
        COMPARISON
      ]
    };
  }

  if (typeof hljs !== 'undefined' && hljs.registerLanguage) {
    hljs.registerLanguage('cpusim64', cpusim64);
  }
  if (typeof module !== 'undefined' && module.exports) {
    module.exports = cpusim64;
  }
})();
