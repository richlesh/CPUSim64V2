<style href="styles.css">
    <link rel="stylesheet" type="text/css" href="styles.css">
    <link rel="stylesheet" type="text/css" href="styles2.css">
</style>

# CPUSim64 Architecture

## Overview

CPUSim64 is an emulation of a simple 64-bit microprocessor. All instructions are 64-bit as are all CPU registers. Memory access is done using 64-bit at a time. It is a Load/Store architecture which means that only the load, store, load byte, store byte, push and pop instructions interact with memory. All other instructions operate on registers.

## CPU Model

The CPUSim64 CPU has 32 64-bit integer registers that can be used for signed integers or addresses in memory. It also has 32 64-bit floating point registers that can only be used for IEEE 754 floating point values. It also has a special status register used to indicate attributes of the last value loaded or computed.

All of the floating point registers can be used in user programs. None are reserved but the first four `F0`, `F1`, `F2` and `F3` are used as working registers that are not assumed to be preserved by function calls or interrupts. Three of the integer registers are reserved for CPU operation leaving 29 integer registers for use in user programs. The three reserved integer registers are for the Stack Frame (`SF`), Stack Pointer (`SP`) and Program Counter (`PC`):

- SF = R29
- SP = R30
- PC = R31

Like the floating point registers, the first four integer registers `R0`, `R1`, `R2` and `R3` are used as working registers and not assumed to be preserved by function calls or interrupts. The `R0` is typically used for function/interrupt return values and the other three are used as inputs to function calls or interrupts.

*CPU Model Diagram*

![CPU Model Diagram](images/CPU_Model.png)

### Program Counter (`PC`)

The program counter register is used by the CPU to keep track of the next instruction to execute. Each CPU cycle, the instruction in the memory address stored in the `PC` is loaded, decoded and executed. Then the `PC` is incremented to point to the next instruction. Control instructions like the `JUMP`, `CALL`, `RETURN` and `INTERRUPT` instructions can modify the `SP` to an arbitrary value.

### Stack Pointer (`SP`)

The stack is a region of memory used by the CPU for temporary values. The stack pointer register is used to keep track of where the top of the stack is located in memory. The stack pointer will be modified by the `PUSH`, `POP`, `CALL` and `RETURN` instructions.

### Stack Frame (`SF`)

When making function calls, arguments and local variables are created on the stack. The stack frame keeps track of where the stack pointer was when the function started so that all local variables can be easily removed from the stack before the function returns. Function call arguments are referenced relative to the stack frame.

### Status Register (`SR`)

The status register is modified when ever we use a test/compare instruction, move/load instruction, an arithmetic instruction or a logical instruction based on the result if the instruction. Individual bits set in the status register include: overflow, sign, zero and parity. The overflow bit is set if the result overflows integer or floating point arithmetic. The sign bit is set for negative results. The zero bit is set if the result is zero. Finally the parity bit is set if the parity is odd and not set if it is even. Parity is a count of the 1 bits found in a number. You can not access the status register directly only indirectly indirectly using conditional instructions like `JUMP`, `CALL`, `INT` or the conditional `MOVE`.

### Vectored Interrupts and Control Registers

The `INTERRUPT` instruction can call code written for CPUSim64 as well as the built-in services, so an operating system written in CPUSim64 code can install its own handlers.

- **Numbers.** `INT -n` always runs built-in service `n` (the “ROM” routines) and never looks at the vector table. `INT n` with `1 <= n <= 255` calls the handler in entry `n` of the vector table. If the entry is 0, or no table is installed, it runs built-in service `n`, so existing programs are unchanged. Positive numbers above 255 run the built-in service of the same number. `INT 0` does nothing.
- **Vector table.** 256 words of ordinary memory. Entry `n` holds the word address of the handler, 0 meaning not installed. The table is read in place at every `INT`, so an operating system installs, replaces or chains a vector with a plain `STORE`.
- **Control registers.** `LDCR` and `STCR` read and write control registers. Control register 0 is the table base (0 = no table). Other numbers are reserved and cause an error.
- **Entry and exit.** A vectored `INT` pushes the return `PC`, then `SR`, then `SF`, sets `SF = SP` and jumps to the handler. `IRET` undoes this. Registers `R0` to `R28` are not saved; a handler preserves whatever it uses beyond its documented outputs. The frame uses three words of the interrupted code’s stack, and has the same layout as a `CALL` frame with `SR` added.
- **Replacing a service.** After an `INT`, `PC` is the next instruction and `SP`, `SF` and `SR` are as before, whether the target was a built-in service or a handler. A handler installed at vector `n` can therefore replace or wrap `INT -n` transparently, and may itself execute `INT -n`.
- **Exit hook.** When the main program would end (the `iEXIT` service, or a `RETURN` to a negative address), the simulator reads entry 0 of the table. If it is nonzero, the program does not end: the exit code is placed in `R0` and control jumps to that handler. The handler can clear entry 0 and exit again to terminate for real. Threads and forked processes are not affected.
- **Threads and fork.** New threads and forked processes inherit the table base at the moment they are created.

## Memory Model

There are three regions of memory used by programs run by the CPU. They are Code/Data, Heap and Stack.

### Code/Data Region

Your assembled machine code for your user program is loaded into memory for the CPU to execute. This code/data region typically starts at address 0x1 and ends at the beginning of the heap. Not only are machine instructions stored in the code region, but also any floating point or string literals defined in your program. It is condsidered bad practice to modifiy code in the code region which is why it is marked as read-only. The data portion of the code/data region is where read-write static variables can be created using the `#global` preprocessor directive.

### Heap

The heap is the region of memory where blocks of memory can be dynamically allocated for use by your program. Typically arrays or other complex data structures would be allocated in the heap. The heap begins at the end of the code/data region and ends at the maximum size allocated for the stack.

### Stack

The stack is a region of memory used by the CPU and user programs for temporary storage. It is a last-in/first-out (LIFO) data structure. The stack resembles a stack of plates where the last plate put on the stack is the first one taken off. The stack starts at the top of available memory 0xFFFFFFFFFFFF and grows down toward the heap. It is considered an error if you allow the stack to grow so much that it overwrites some of the heap. This is known as a stack/heap collision.

The SP register always points to the next free location on the stack. The SP should always point to a memory location between the stack base at the top of memory and the stack limit. The SF points to the location of the SP when the latest function call was invoked. It points to the beginning of function local variables and should always be between the stack base and the SP.

The diagram below illustrates an example of the layout of memory assuming that 0x10000 (or 65,536) 64-bit words are available to your application. Unlike many CPUs that address memory byte-by-byte, CPUSim64 can only access memory as 64-bit words. This simplifies memory addressing removing the limits other processors have that they can only load on word boundaries every eight bytes, i.e. eight addresses. In CPUSim64 there is no need to multiply all our address locations by eight to get a valid address.

*Memory Model Diagram*

![Memory Model Diagram](images/Memory_Model.png)

> [!NOTE]
> Each 64-byte value in memory has an unique integer address. Usually addresses are written in [hexadecimal](https://en.wikipedia.org/wiki/Hexadecimal) form to differentiate them from other ordinary integers.

[Overview](index.html) | [Architecture Reference](Architecture.html) | [Programmer Guide](Programmer_Guide.html) | [Directives Reference](Directive_Reference.html) | [Instruction Set Reference](Instruction_Set_Reference.html) | [Software Interrupt Reference](Interrupt_Reference.html) | [Library Reference](Library_Reference.html) | [Cycle Timing Model](Cycle_Timing_Model.html) | [Pure Programmer](http://www.pureprogrammer.org) | [Contact](https://form.jotform.com/261268744916164)

[Tweet](https://twitter.com/share)  [Follow @richlesh](https://twitter.com/richlesh)

![](https://www.paypalobjects.com/en_US/i/scr/pixel.gif)

©2022-2026 [Richard Lesh](http://www.lesh.cloud/). All rights reserved.
