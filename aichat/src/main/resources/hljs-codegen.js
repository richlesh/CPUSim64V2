/*
 * highlight.js language definition for the Codegen language.
 *
 * Browser / WebView: load this file after highlight.js.  It registers the
 * language as "codegen" (aliases "cg" and "src"), so a fenced block such as
 *
 *     ```codegen
 *     BeginProgram: HelloWorld
 *     ...
 *
 * is highlighted.
 *
 * Node.js:  const hljs = require('highlight.js');
 *           hljs.registerLanguage('codegen', require('./codegen.js'));
 *
 * The token rules follow src/main/grammar/Codegen.g4.
 */
(function () {
  'use strict';

  function codegen(hljs) {
    // Statements that open or close a block, or start a section of one
    const STRUCTURE = [
      'BeginProgram', 'EndProgram', 'BeginMain', 'EndMain', 'BeginBlock', 'EndBlock',
      'BeginFunction', 'EndFunction', 'BeginClass', 'EndClass', 'BeginEnum', 'EndEnum',
      'BeginIf', 'ElseIf', 'Else', 'EndIf', 'BeginEval', 'ElseIfEval', 'ElseEval', 'EndEval',
      'BeginSwitch', 'Case', 'Default', 'EndSwitch', 'BeginWhile', 'EndWhile',
      'BeginDoWhile', 'EndDoWhile', 'BeginFor', 'EndFor', 'BeginForEach', 'EndForEach',
      'BeginTry', 'Catch', 'EndTry', 'BeginFinally', 'EndFinally', 'BeginDefer', 'EndDefer',
      'EndListDecl', 'EndMapDecl', 'EndTupleDecl', 'Public', 'Private', 'Protected'
    ];

    // Statements that do something
    const STATEMENTS = [
      'Pragma', 'ScalarDecl', 'ListDecl', 'MapDecl', 'TupleDecl', 'UserTypeDecl',
      'UnpackTuple', 'Statement', 'Expression', 'Assign', 'Print', 'PrintLine',
      'Return', 'Break', 'Continue', 'CanThrow', 'Throw', 'Assertion', 'Invariant',
      'Precondition', 'Postcondition', 'Debug', 'Delete'
    ];

    // Longest first so that PrintLine wins over Print and ElseIfEval over ElseIf
    const alternation = (words) =>
      words.slice().sort((a, b) => b.length - a.length).join('|');

    const STRUCTURE_KEYWORD = {
      scope: 'keyword',
      begin: new RegExp('\\b(?:' + alternation(STRUCTURE) + ')\\b:?')
    };

    const STATEMENT_KEYWORD = {
      scope: 'built_in',
      begin: new RegExp('\\b(?:' + alternation(STATEMENTS) + ')\\b:?')
    };

    const ESCAPE = {
      scope: 'char.escape',
      match: /\\(?:[\\"'0bNnrt]|u\{[0-9A-Fa-f]+\})/
    };

    // {0}, {1:.2f}, {2:>10s}: positions in format() templates
    const FORMAT_FIELD = {
      scope: 'subst',
      match: /\{\d+(?::[^}"\\]*)?\}/
    };

    const STRING = {
      scope: 'string',
      variants: [
        { begin: /\b[fo]"/, end: /"/ },
        { begin: /"/, end: /"/ }
      ],
      contains: [ESCAPE, FORMAT_FIELD]
    };

    const CHAR = {
      scope: 'string',
      begin: /'(?:\\(?:[\\"'0bNnrt]|u\{[0-9A-Fa-f]+\})|[^'\\\n])'/
    };

    const BACKTICK = {
      scope: 'string',
      begin: /`/,
      end: /`/,
      contains: [ESCAPE]
    };

    // qr/pattern/gi and m/pattern/ (also used in BeginEval conditions)
    const REGEX = {
      scope: 'regexp',
      begin: /\b(?:qr|m)\//,
      end: /\/[gi]{0,2}/,
      contains: [{ begin: /\\./ }]
    };

    // @@@ code in the target language @@@
    const PASSTHROUGH = {
      scope: 'meta',
      begin: /@@@/,
      end: /@@@/
    };

    // Comments that are copied into the generated code
    const COMMENT_STATEMENT = hljs.COMMENT(/\bComment:/, /$/);
    const BLOCK_COMMENT_STATEMENT = hljs.COMMENT(/^[ \t]*BeginComment:/, /^[ \t]*EndComment:?/);

    // Comments that are discarded: # to end of line, /# ... #/ (nestable), /* ... */
    const HASH_COMMENT = hljs.COMMENT(/#(?!\/)/, /$/);
    const NESTED_COMMENT = hljs.COMMENT(/\/#/, /#\//, { contains: ['self'] });

    const NUMBER = {
      scope: 'number',
      relevance: 0,
      variants: [
        { match: /\b0[xX][0-9A-Fa-f]+\b/ },
        { match: /\b\d+(?:\.\d*)?(?:[eE][+-]?\d+)?L?\b/ }
      ]
    };

    // <int>  <char*>  <string>?  and  ≤ClassName≥
    const SCALAR_TYPE = {
      scope: 'type',
      match: /<[A-Za-z_]\w*\*?>[?!]*/
    };

    const USER_TYPE = {
      scope: 'type',
      match: /≤[A-Za-z_]\w*≥[?!]*/
    };

    const TUPLE_BRACKETS = {
      scope: 'punctuation',
      match: /[«»]/
    };

    const OPERATOR = {
      scope: 'operator',
      relevance: 0,
      match: /&&&=?|=>|->|::|[=!]~|\*\*|\/\/|\.\.\./
    };

    const CONSTANT = {
      scope: 'variable.constant',
      relevance: 0,
      match: /\b[A-Z][A-Z0-9_]{2,}\b/
    };

    // BeginProgram: Name   BeginClass: Name   BeginEnum: Name
    const NAMED_DEFINITION = {
      match: [/\b(?:BeginProgram|BeginClass|BeginEnum):/, /[ \t]+/, /[A-Za-z_]\w*/],
      scope: { 1: 'keyword', 3: 'title.class' }
    };

    // name(   in definitions and calls
    const FUNCTION_CALL = {
      scope: 'title.function.invoke',
      relevance: 0,
      begin: /\b[A-Za-z_]\w*(?=\()/
    };

    return {
      name: 'Codegen',
      aliases: ['cg', 'src'],
      case_insensitive: false,
      keywords: {
        $pattern: /[A-Za-z_]\w*/,
        keyword: [
          'const', 'final', 'Const', 'Final', 'static', 'auto', 'inout', 'new', 'extends',
          'implements', 'async', 'await', 'throws', 'try', 'let', 'in', 'void', 'this',
          'eq', 'ne', 'lt', 'gt', 'le', 'ge', 'List', 'Map', 'language'
        ],
        literal: ['true', 'false'],
        built_in: ['XRANGE', 'IRANGE', 'FRANGE', 'ARGC', 'PROGRAM_NAME', 'EOF', 'STRING_NOT_FOUND']
      },
      contains: [
        BLOCK_COMMENT_STATEMENT,
        COMMENT_STATEMENT,
        NESTED_COMMENT,
        hljs.C_BLOCK_COMMENT_MODE,
        HASH_COMMENT,
        PASSTHROUGH,
        STRING,
        CHAR,
        BACKTICK,
        REGEX,
        NAMED_DEFINITION,
        STRUCTURE_KEYWORD,
        STATEMENT_KEYWORD,
        SCALAR_TYPE,
        USER_TYPE,
        TUPLE_BRACKETS,
        NUMBER,
        OPERATOR,
        FUNCTION_CALL,
        CONSTANT
      ]
    };
  }

  if (typeof hljs !== 'undefined' && hljs.registerLanguage) {
    hljs.registerLanguage('codegen', codegen);
  }
  if (typeof module !== 'undefined' && module.exports) {
    module.exports = codegen;
  }
})();
