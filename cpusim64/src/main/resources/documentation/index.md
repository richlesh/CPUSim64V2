<style>
    @import url("styles.css");
    @import url("styles2.css");
    img {background-color: #ddf;}
</style>
<header>

# CPUSim64 V2 Overview

<div style="text-align: center;">

**by Richard Lesh**

</div>

</header>
<section>

## Overview

**CPUSim64** is a Java-based emulator of a simple 64-bit CPU, created to make learning assembly language and computer architecture approachable and fun. It abstracts away the quirks of complex modern ISAs like Intel/AMD64 and ARM, allowing you to focus on core programming concepts in a safe, sandboxed environment.

Written in Java, CPUSim64 runs on any system with Java 17 or later installed. It includes command-line scripts to make common tasks—such as assembling source code, disassembling object files, tracing program execution, and running binaries—straightforward and efficient. A good [text or code editor](code_editors.html) is recommended for writing your CPUSim64 programs.

With CPUSim64 you can:

- Write and run assembly programs
- Step through execution to observe register and memory state
- Use provided tools to assemble, disassemble, and trace code

To get started, the CPUSim64 distribution ([CPUSim64V2.zip](CPUSim64V2.zip)) includes comprehensive documentation and sample code that guide you through the architecture, instruction set, and programming model:

</section>
<section>

### Included Documents

- [Architecture Reference](Architecture.html) — Defines the CPU model, registers, memory layout, and execution semantics.
- [Programmer Guide](Programmer_Guide.html) — Teaches you how to write, assemble, and run assembly code on CPUSim64.
- [Directives Reference](Directive_Reference.html) — Reference for the preprocessor and assembler directives.
- [Instruction Set Reference](Instruction_Set_Reference.html) — Lists all supported instructions and their encoding/semantics.
- [Software Interrupt Reference](Interrupt_Reference.html) — Covers system interface conventions and interrupt handling.
- [Library Reference](Library_Reference.html) — Reference to the library of CPUSim64 code that implements useful OS routines and abstract data structures.
- [Compilers](Compilers.html) — Describes the compiler plug-in architecture and the C11, C++14, VB.NET, MMIX and Rust compilers.
- [Cycle Timing Model](Cycle_Timing_Model.html) — Reference to the cycle times of the CPUSim64 instructions.
- [Pure Programmer](http://www.pureprogrammer.org) — Blog with more examples of CPUSim64 code.

You can download the latest [CPUSim64 source](https://github.com/richlesh/CPUSim64V2) or [submit bug reports](https://github.com/richlesh/CPUSim64V2/issues) on GitHub.

</section>
<footer>

<div id="footer-links"></div>

<!--#include virtual="social_links.html" -->
<!--#include virtual="donate_links.html" -->

©2022-2026 [Richard Lesh](http://www.lesh.cloud/). All rights reserved.

</footer>

