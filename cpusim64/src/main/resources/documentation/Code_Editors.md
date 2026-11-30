<style>
    @import url("styles.css");
    @import url("styles2.css");
    img {
        height: 24px;
        vertical-align: middle;
    }
    img[alt="macOS Logo"],
    img[alt="Free"],
    img[alt="Paid"],
    img[alt="Proprietary"]
    {
        filter: invert(1);
    }
</style>

<header>

# Use a Code Editor<br>(Not a Word Processor)<br>for CPUSim64

CPUSim64 programs are plain-text source files. A code editor helps you write clean, correct assembly code, while a word processor can silently change your text in ways that break assembly.

</header>

<section>

## Why a word processor is the wrong tool

Word processors (like LibreOffice Writer, Apple Pages or Microsoft Word) are designed for *formatted documents*, not source code. They may automatically “help” by converting straight quotes to smart quotes, replacing hyphens with em dashes, changing indentation, or inserting hidden formatting characters. In assembly language, those tiny changes matter: a single unexpected character can turn a correct instruction into a syntax error.

CPUSim64 assembly relies on exact spelling, exact punctuation, predictable whitespace, and reliable line endings. A code editor preserves your file as plain text and gives you tools that make programming easier—syntax highlighting, line numbers, indentation control, search/replace, and often optional features like bracket matching and integrated terminals.

> [!IMPORTANT]
> CPUSim64 source files must be saved as plain text (ASCII or UTF-8) and avoid “smart quotes” and auto-correction features that can alter punctuation.

</section>
<section>

## What to look for in a CPUSim64-friendly editor

- **Plain-text editing** (no hidden formatting)
- **Monospace fonts** and consistent indentation
- **Line numbers** (very helpful when debugging assembly errors)
- **Syntax highlighting** (optional, but makes code easier to read)
- **Good search/replace** (quickly refactor labels and constants)

</section>
<section>

## Recommended editors by platform

<div class="grid">
<div>

### Cross-platform ![Linux Logo](images/Logos/linux_color.svg)![macOS Logo](images/Logos/apple.svg)![Windows Logo](images/Logos/windows_color.svg)![Raspberry Pi Logo](images/Logos/raspberry_pi_48.png)

- [Visual Studio Code](https://code.visualstudio.com/) ![Free](images/Icons/free.svg) — A popular, free editor for Windows, macOS, and Linux with excellent search, extensions, and an integrated terminal. It’s a great “all-around” choice if you want a modern UI and lots of customization.
- [Sublime Text](https://www.sublimetext.com/) ![Paid](images/Icons/paid.svg)![Proprietary](images/Icons/proprietary.svg) — Fast, lightweight, and polished across all major platforms. It’s especially nice if you want speed and a clean, distraction-free editor that still has powerful editing features.
- [Kate](https://kate-editor.org/) ![Free](images/Icons/free.svg) — A solid graphical editor commonly found on Linux desktops, offering features like split views, sessions, and convenient project/file browsing.
- [UltraEdit](https://www.ultraedit.com/) ![Paid](images/Icons/paid.svg)![Proprietary](images/Icons/proprietary.svg) — A mature, feature-rich editor often used for large files and serious text work. It’s a solid choice if you want lots of built-in capabilities without moving to a full IDE.
- [Zed](https://zed.dev/) ![Free](images/Icons/free.svg) — A newer, performance-focused editor with a modern feel. If you like a clean UI and quick navigation, it’s worth a look (availability may vary by platform and release).

</div>
<div>

### Linux favorites ![Linux Logo](images/Logos/linux_color.svg)![Raspberry Pi Logo](images/Logos/raspberry_pi_48.png)

- [Vim](https://www.vim.org/) ![Free](images/Icons/free.svg) — A legendary modal editor available on Linux (and also other platforms). Vim is powerful for keyboard-driven editing, macros, and rapid navigation once you learn the basics.
- [GNU Emacs](https://www.gnu.org/software/emacs/) ![Free](images/Icons/free.svg) — Another classic editor with a deep ecosystem. Emacs can be configured into a full programming environment, and many developers love its extensibility and workflows.
- [Gedit](https://gedit-text-editor.org/) ![Free](images/Icons/free.svg) — Gedit is the default text editor for the GNOME desktop and emphasizes simplicity and reliability. It is ideal for CPUSim64 beginners who want a clean, distraction-free editor that safely edits plain text while still providing essentials like line numbering and search/replace.

</div>
<div>

### macOS standouts ![macOS Logo](images/Logos/apple.svg)

- [BBEdit](https://www.barebones.com/products/bbedit/) ![Paid](images/Icons/paid.svg)![Proprietary](images/Icons/proprietary.svg) — A long-time favorite on macOS for working with plain text. It’s reliable, fast, and has excellent tools for search/replace, file management, and working with source code without “helpful” formatting surprises.
- [Notepad++ Mac](https://notepad-plus-plus-mac.org/) ![Free](images/Icons/free.svg) — A classic Windows editor but in a macOS native application. It’s lightweight and practical, with tabs, plugins, and helpful tooling for plain-text code editing.
- [TextMate](https://macromates.com/) ![Free](images/Icons/free.svg) — A macOS-native editor known for its simplicity and speed. It’s a great option if you want something lighter than a full IDE.

</div>
<div>

### Windows essentials ![Windows Logo](images/Logos/windows_color.svg)

- [Notepad++](https://notepad-plus-plus.org/) ![Free](images/Icons/free.svg) — A classic Windows editor that’s lightweight and practical, with tabs, plugins, and helpful tooling for plain-text code editing.
- [PSPad](https://www.pspad.com/) ![Free](images/Icons/free.svg) — PSPad is a free Windows-only editor aimed at developers. It includes syntax highlighting, macro support, a built-in hex editor, and project management features, all while remaining lightweight.

</div>
</div>

**Legend:** \
 ![Free](images/Icons/free.svg) Free & Open Source \
 ![Free](images/Icons/free.svg)![Proprietary](images/Icons/proprietary.svg) Free but Proprietary \
 ![Paid](images/Icons/paid.svg)![Proprietary](images/Icons/proprietary.svg) Paid Proprietary \
 ![Free](images/Icons/free.svg)![Paid](images/Icons/paid.svg)![Proprietary](images/Icons/proprietary.svg) Free/Paid Proprietary

> [!IMPORTANT]
> Pick an editor you’re comfortable with — just make sure it edits *plain text*. That single choice will prevent a lot of mysterious assembly errors.

</section>
<section>

## A quick “word processor damage” example

If a word processor silently converts quotes or hyphens, your code may look normal on screen but fail to assemble. For example, smart quotes (`“ ”`) are different characters than plain quotes (`" "`).

```
; Good (plain ASCII quotes)
PRINT "Hello, CPUSim64!"

; Bad (smart quotes inserted by a word processor)
PRINT “Hello, CPUSim64!”
```

Want a CPUSim64 syntax highlighting file for your favorite editor (VS Code, Sublime, Vim, etc.)? That’s doable—and it makes assembly even easier to read.

</section>
<footer>

<div id="footer-links"></div>

<!--#include virtual="footer_links.html" -->
<!--#include virtual="social_links.html" -->
<!--#include virtual="donate_links.html" -->

©2025-2026 [Richard Lesh](http://www.lesh.cloud/). All rights reserved.

</footer>
