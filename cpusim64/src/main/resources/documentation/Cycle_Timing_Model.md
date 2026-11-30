<style>
    @import url("styles.css");
    @import url("styles2.css");
    img {background-color: #ddf;}
</style>

<header>

# CPUSim64 Cycle Timing Model

Instructions on a modern RISC processor each take multiple cycles to pass through the CPU's execution stages (this is the instruction's latency). However, because these stages are pipelined—allowing several instructions to be processed simultaneously at different stages—the processor can often complete roughly one instruction per cycle in terms of throughput.

Some instructions break this ideal. Operations such as division are typically not fully pipelined and take many cycles, while events like interrupts incur additional overhead from flushing the pipeline and saving processor state. This table documents the effective number of cycles attributed to each instruction.

</header>

| Instruction                    | Form                   | Cycles |
| ------------------------------ | ---------------------- | ------ |
| Simple ALU                     |                        |        |
| NOP                            | —                      | 1      |
| CLEAR                          | —                      | 1      |
| MOVE                           | reg-reg                | 1      |
| COMPL                          | —                      | 1      |
| AND, OR, XOR                   | —                      | 1      |
| TEST, CMP                      | —                      | 1      |
| LSHIFT, RSHIFT, ARSHIFT        | —                      | 1      |
| LROTATE, RROTATE               | —                      | 1      |
| PACK, PACK64, UNPACK, UNPACK64 | —                      | 1      |
| ENDIAN                         | —                      | 1      |
| READONLY                       | —                      | 1      |
| LDCR, STCR                     | —                      | 1      |
| Arithmetic                     |                        |        |
| NEGATE                         | integer                | 1      |
| NEGATE                         | FP                     | 1      |
| ADD, SUBTRACT                  | integer                | 1      |
| ADD, SUBTRACT                  | FP                     | 3      |
| MULTIPLY                       | integer                | 3      |
| MULTIPLY                       | FP                     | 3      |
| DIVIDE                         | integer                | 12     |
| DIVIDE, RECIP                  | FP                     | 20     |
| Memory                         |                        |        |
| LOAD                           | —                      | 3      |
| STORE                          | —                      | 2      |
| LDB                            | —                      | 3      |
| STB                            | —                      | 2      |
| PUSH                           | —                      | 2      |
| POP                            | —                      | 2      |
| SAVE                           | N registers            | 1 + N  |
| RESTORE                        | N registers            | 1 + N  |
| CAS                            | heap / stack           | 3      |
| CAS                            | shared memory          | 5      |
| Control Flow                   |                        |        |
| JUMP                           | unconditional          | 1      |
| JUMP                           | conditional, taken     | 2      |
| JUMP                           | conditional, not taken | 1      |
| CALL                           | unconditional          | 3      |
| CALL                           | conditional, taken     | 4      |
| CALL                           | conditional, not taken | 1      |
| RETURN                         | —                      | 3      |
| IRET                           | —                      | 4      |
| STOP                           | —                      | 1      |
| I/O & System                   |                        |        |
| IN                             | —                      | 1      |
| OUT                            | —                      | 1      |
| INTERRUPT                      | unconditional          | 7      |
| INTERRUPT                      | conditional, taken     | 7      |
| INTERRUPT                      | conditional, not taken | 1      |
| DEBUG                          | —                      | 1      |

### Notes

- Each cycle count = a base 1-cycle instruction fetch, plus 1 cycle for every memory word read or written, plus a per-instruction extra-cycle value defined in the `instructions.data` resource. The simulator loads that table at startup, so timings can be retuned by editing it without changing code.
- **Floating point:** ADD, SUBTRACT, MULTIPLY, and DIVIDE use the floating-point cycle value (`fadd`, `fsubtract`, `fmultiply`, `fdivide`) whenever at least one operand is a floating-point value; otherwise the integer value is used. RECIP is timed as an FP divide.
- **SAVE/RESTORE:** N = number of registers in the range (e.g., `SAVE R0, R28` → N = 29). The per-register cost comes from the N stack writes/reads (1 cycle each); the instruction itself adds no extra beyond fetch.
- **CAS:** A compare-and-swap on heap or stack memory uses an atomic primitive with a 2-cycle extra cost (3 total). A CAS on shared memory additionally performs a separate read and write (2 memory cycles), for 5 total.
- **Conditional branches:** JUMP, CALL, and INTERRUPT charge the `xxx0` value when the condition is not taken and the `xxx1` value when taken; unconditional forms use the base key.
- **INTERRUPT:** The 7 cycles are the instruction fetch plus 6 for the interrupt frame (three words pushed on entry and three popped on return); the `interrupt` and `interrupt1` extra cycles are 0 and can be raised in `instructions.data`. A built-in service (`INT -n`, or an empty vector) is charged the same 6 cycles even though its frame is not materialized on the stack. A handler installed in the vector table additionally pays for its own instructions, ending with `IRET` (fetch plus three reads, 4 cycles). Reading the vector table entry is free. Actual built-in service time is tracked separately as wall-clock “System Time.”
- **IN/OUT:** Each port access is charged a fixed 1 cycle for the instruction itself. The real time spent performing the underlying port transfer (e.g. file or device I/O) is measured separately and added to wall-clock “System Time,” the same way interrupt-handler time is tracked, so slow I/O does not distort the deterministic cycle count.

<footer>

<div id="footer-links"></div>

<!--#include virtual="footer_links.html" -->
<!--#include virtual="social_links.html" -->
<!--#include virtual="donate_links.html" -->

©2026 [Richard Lesh](http://www.lesh.cloud/). All rights reserved.

</footer>
