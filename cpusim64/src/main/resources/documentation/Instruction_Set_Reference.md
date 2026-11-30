<style>
    @import url("styles.css");
    @import url("styles2.css");
    img {background-color: #ddf;}
</style>

<header>

# CPUSim64 Instruction Set

The CPUSim64 instruction set has 32 instructions that operate on the 29 general purpose integer registers, 32 floating point registers, stack frame pointer, stack pointer, program counter and status register. Each instruction can have multiple numbers and types of operands as described in this document.

</header>

In the Operation columns below the description of the operation will use the operands in the same order that they appear in the Operands column. The `<-` or `->` symbols show the direction of data movement. For all but the `STORE` and `STB` instructions the direction is into the first argument. If a register is listed such as `A` it means that the value in the register is used. If a register is listed in square brackets such as `[A]` it means that the value of `A` is taken as an address and the contents in that address are used. This is known as a memory reference. You will only see this in the Register Load/Store Instructions.

Because some instructions operate on integer registers or floating point registers and because some instructions support integer literals of differing sizes, the following table lists the symbols used in the Operands and Operation columns

**Register Reference Symbols**

| Symbol | Description                     |
| ------ | ------------------------------- |
| R      | Integer in r0-r28               |
| A      | Address in r0-r28, SF, SP or PC |
| F      | Float in f0-f31                 |
| X      | R or F                          |
| Y      | A or F                          |
| O      | R or C                          |
| Q      | A, F or C                       |
| SF     | Stack Frame                     |
| SP     | Stack Pointer                   |
| PC     | Program Counter                 |
| SR     | Status Register (PZSO)          |

**Integer Literal Symbols**

| Symbol | Description                                                                       |
| ------ | --------------------------------------------------------------------------------- |
| Z      | 4-bit condition code used for JUMP<br>or CALL or port number 0-255 for IN and OUT |
| B      | 8-bit signed integer                                                              |
| C0     | 12-bit signed integer                                                             |
| C1     | 56-bit signed integer                                                             |
| C2     | 42-bit signed integer                                                             |
| C3     | 28-bit signed integer                                                             |
| K      | 64-bit signed integer                                                             |
| E      | 64-bit IEEE float                                                                 |
| P      | 64-bit Absolute unsigned address                                                  |

**Condition Codes (Status Register)**

| Symbol     | Value | Description   | Other Interpretation     |
| ---------- | ----- | ------------- | ------------------------ |
| u          | 0     | Unconditional | Any result               |
| z or eq    | 1     | Zero          | Compare equivalent       |
| nz or ne   | 2     | Not zero      | Compare not equivalent   |
| n or lt    | 3     | Negative      | Compare less than        |
| p or gt    | 4     | Positive      | Compare greater than     |
| nn or ge   | 5     | Not negative  | Compare greater or equal |
| np or le   | 6     | Not positive  | Compare less or equal    |
| o or inf   | 7     | Overflow      | Infinite                 |
| no or ninf | 8     | No overflow   | Finite                   |
| pe         | 9     | Parity even   | None                     |
| po         | 10    | Parity odd    | None                     |

### No-op/Debug

Does nothing but take up a CPU cycle. If debugging is turn on for the virtual CPU, then debugging information is printed.

| Opcode | Pneumonic | Operands               | Operation                                                                             |
| ------ | --------- | ---------------------- | ------------------------------------------------------------------------------------- |
| 0      | NOP       | N                      | Does nothing                                                                          |
| 0      | DEBUG     | Y<br>YY<br>YYY<br>YYYY | Prints contents of 1-4 registers if debugging is enabled.                             |
| 0      | DEBUG     | SR                     | Prints contents of the status register if debugging is enabled.                       |
| 0      | DEBUG     | AC<br>CC               | Dump memory from starting address for number of words (walk heap if operand 2 is neg) |

## Register Load/Store Instructions

### Clear

Used to move zero into registers.

| Opcode | Pneumonic | Operands                    | Operation                                      |
| ------ | --------- | --------------------------- | ---------------------------------------------- |
| 1      | CLEAR     | N<br>X<br>XX<br>XXX<br>XXXX | Clear all registers or 1-4 specific registers. |

### Move (Register-to-Register)

`MOVE` is used to move data between registers. Conditional version moves the third operand into the destination register if the condition is met otherwise it moves the fourth operand.

| Opcode | Pneumonic | Operands                              | Operation                                                                                                                                                                                                      |
| ------ | --------- | ------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 2      | MOVE      | YY<br>YC<br>AAR<br>AAC<br>ACA<br>ZYQQ | Y<sub>1</sub> <- Y<sub>2</sub><br>Y <- C<br>A<sub>1</sub> <- A<sub>2</sub> + R<br>A<sub>1</sub> <- A<sub>2</sub> + C<br>A<sub>1</sub> <- C + A<sub>2</sub><br>if Z, Y <- Q<sub>1</sub> else Y <- Q<sub>2</sub> |

### Load (Memory-to-Register)

`LOAD` is used to move data from memory into registers.

| Opcode | Pneumonic | Operands                             | Operation                                                                                        |
| ------ | --------- | ------------------------------------ | ------------------------------------------------------------------------------------------------ |
| 3      | LOAD      | YC<br>YA<br>YAC<br>YCA<br>YCC<br>YAR | Y <- [C]<br>Y <- [A]<br>Y <- [A + C]<br>Y <- [C + A]<br>Y <- [C + C]<br>Y <- [A + R] |

### Store (Register-to-Memory)

`STORE` is used to move data from registers into memory.

| Opcode | Pneumonic | Operands                             | Operation                                                                                        |
| ------ | --------- | ------------------------------------ | ------------------------------------------------------------------------------------------------ |
| 4      | STORE     | QC<br>QA<br>QAC<br>QCA<br>QCC<br>QAR | Q -> [C]<br>Q -> [A]<br>Q -> [A + C]<br>Q -> [C + A]<br>Q -> [C + C]<br>Q -> [A + R] |

### Load Byte (Memory-to-Register)

`LDB` loads a single byte from memory into a register. It takes the same operands as `LOAD`, but the effective address is a *byte* address. The word address is the effective address shifted right (arithmetic) by 3 and the byte index is the low 3 bits of the effective address. Byte index 0 is the most significant byte of the word (big-endian packing, the same as `.DCS` and `.DCB`). The byte is zero-extended into the destination register. The first byte of a string's data is at byte address (*string address* + 1) \* 8.

| Opcode | Pneumonic | Operands                             | Operation                                                                                                                                                                                |
| ------ | --------- | ------------------------------------ | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 39     | LDB       | YC<br>YA<br>YAC<br>YCA<br>YCC<br>YAR | Y <- byte at EA<br>EA = C<br>EA = A<br>EA = A + C<br>EA = C + A<br>EA = C + C<br>EA = A + R<br>where the byte is bits (56 - 8 \* (EA & 7)) through +7 of word [EA >> 3], zero-extended |

### Store Byte (Register-to-Memory)

`STB` stores the low 8 bits of a register into a single byte of memory. It takes the same operands as `STORE` and uses the same byte addressing as `LDB`. The other seven bytes of the word are left untouched. The read-modify-write of the word is atomic so threads may safely store to adjacent bytes. Like `STORE`, it fails if the word is in read-only memory or out of bounds.

| Opcode | Pneumonic | Operands                             | Operation                                                                                                 |
| ------ | --------- | ------------------------------------ | --------------------------------------------------------------------------------------------------------- |
| 40     | STB       | QC<br>QA<br>QAC<br>QCA<br>QCC<br>QAR | Low 8 bits of Q -> byte at EA<br>EA = C<br>EA = A<br>EA = A + C<br>EA = C + A<br>EA = C + C<br>EA = A + R |

### Load Control Register

`LDCR` copies a control register into a general register and sets the status flags from the value, as `MOVE` does. Control register 0 holds the base address of the interrupt vector table (0 means there is no table). Reading an undefined control register is an error. See [Vectored Interrupts](Architecture.html#interrupts).

| Opcode | Pneumonic | Operands | Operation               |
| ------ | --------- | -------- | ----------------------- |
| 41     | LDCR      | RC       | R <- control register C |

### Store Control Register

`STCR` writes a general register to a control register. Writing control register 0 installs the interrupt vector table: the value must be 0 (no table) or a word address in heap-range memory with room for all 256 entries (`0 <= base <= heap limit - 256`). Writing an undefined control register is an error. There are no privilege checks.

| Opcode | Pneumonic | Operands | Operation               |
| ------ | --------- | -------- | ----------------------- |
| 42     | STCR      | CR       | control register C <- R |

### Interrupt Return

`IRET` returns from an interrupt handler entered through the vector table. It restores the stack pointer from `SF`, then pops `SF`, `SR` and `PC`, so the program resumes after the `INTERRUPT` with the flags it had before it.

| Opcode | Pneumonic | Operands | Operation                                                                                |
| ------ | --------- | -------- | ---------------------------------------------------------------------------------------- |
| 43     | IRET      | N        | SP = SF; SP = SP + 1; SF <- [SP]; SP = SP + 1; SR <- [SP]; SP = SP + 1; PC <- [SP] |

### Pop

This instruction moves the `SP` register up by one and then pulls the value now pointed to by the `SP`.

| Opcode | Pneumonic | Operands | Operation                                                  |
| ------ | --------- | -------- | ---------------------------------------------------------- |
| 5      | POP       | N<br>Y   | SP = SP + 1; discard <- [SP]<br>SP = SP + 1; Y <- [SP] |

### Push

This instruction pushes the operand onto the stack at the current value of the `SP`. It then moves the `SP` down by one.

| Opcode | Pneumonic | Operands | Operation                                            |
| ------ | --------- | -------- | ---------------------------------------------------- |
| 6      | PUSH      | Y<br>C   | Y -> [SP]; SP = SP - 1<br>C -> [SP]; SP = SP - 1 |

## Control Instructions

### Jump

The `JUMP` instruction branches control to the address specified by the operands. The conditional forms only branch if the `SR` condition specified is true.

| Opcode | Pneumonic | Operands                                                   | Operation                                                                                                                                                              |
| ------ | --------- | ---------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 7      | JUMP      | A<br>C<br>AC<br>AR<br>ZA<br>ZC<br>ZAC<br>ZCA<br>ZCC<br>ZAR | PC <- A<br>PC <- C<br>PC <- A + C<br>PC <- A + R<br>if Z, PC <- A<br>if Z, PC <- C<br>if Z, PC <- A + C<br>if Z, PC <- C + A<br>if Z, PC <- C + C<br>if Z, PC <- A + R |

### Call

Before the operation listed in the table, all `CALL` instructions first perform the following actions: Push SP + 1 (Return Address), Push SF (Old Stack Frame) then set SF to SP.

```
PC + 1 -> [SP]; SP = SP - 1
SF -> [SP]; SP = SP - 1
SF <- SP
```

| Opcode | Pneumonic | Operands                                                   | Operation                                                                                                                                                              |
| ------ | --------- | ---------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 8      | CALL      | A<br>C<br>AC<br>AR<br>ZA<br>ZC<br>ZAC<br>ZCA<br>ZCC<br>ZAR | PC <- A<br>PC <- C<br>PC <- A + C<br>PC <- A + R<br>if Z, PC <- A<br>if Z, PC <- C<br>if Z, PC <- A + C<br>if Z, PC <- C + A<br>if Z, PC <- C + C<br>if Z, PC <- A + R |

### Return

Returns from a `CALL`. `RETURN` resets the SP back to the SF which is where the SP was when the `CALL` started. Then pops the `SF` off the stack. Then pops the return address off the stack.

| Opcode | Pneumonic | Operands | Operation                                                          |
| ------ | --------- | -------- | ------------------------------------------------------------------ |
| 9      | RETURN    | N        | SP <- SF<br>SP = SP + 1; SF <- [SP]<br>SP = SP + 1; PC <- [SP] |

### Interrupt

The `INTERRUPT` instruction (`INT`) invokes the software interrupt specified by its integer argument and then continues with the next instruction. A negative argument `-n` always runs built-in service `n`. A positive argument `n` in the range 1 to 255 calls the handler installed in entry `n` of the interrupt vector table, or runs built-in service `n` when that entry is empty or no table is installed. Positive numbers above 255 run the built-in service of the same number. `INT 0` does nothing. Every `INT` that is not skipped by its condition leaves `PC` at the next instruction and `SP`, `SF` and `SR` as they were. See [Vectored Interrupts](Architecture.html#interrupts).

| Opcode | Pneumonic | Operands           | Operation                                                   |
| ------ | --------- | ------------------ | ----------------------------------------------------------- |
| 10     | INTERRUPT | R<br>C<br>ZR<br>ZC | See [List of Software Interrupts](Interrupt_Reference.html) |

### Stop

`STOP` halts execution of the virtual CPU.

| Opcode | Pneumonic | Operands | Operation |
| ------ | --------- | -------- | --------- |
| 11     | STOP      | N        |           |

## Arithmetic Instructions

### Negate

| Opcode | Pneumonic | Operands | Operation |
| ------ | --------- | -------- | --------- |
| 12     | NEG       | X        | X <- -X   |

### Addition

| Opcode | Pneumonic | Operands                                                 | Operation                                                                                                                                                                                                                                                                                                                                          |
| ------ | --------- | -------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 13     | ADD       | AR<br>FX<br>YC<br>AAR<br>FFX<br>AAC<br>FFC<br>ACA<br>FCF | A<sub>1</sub> <- A<sub>1</sub> + R<br>F<sub>1</sub> <- F<sub>1</sub> + X<br>Y<sub>1</sub> <- Y<sub>1</sub> + C<br>A<sub>1</sub> <- A<sub>2</sub> + R<br>F<sub>1</sub> <- F<sub>2</sub> + X<br>A<sub>1</sub> <- A<sub>2</sub> + C<br>F<sub>1</sub> <- F<sub>2</sub> + C<br>A<sub>1</sub> <- C + A<sub>2</sub><br>F<sub>1</sub> <- C + F<sub>2</sub> |

### Subtraction

| Opcode | Pneumonic | Operands                                                 | Operation                                                                                                                                                                                                                                                                                                                                          |
| ------ | --------- | -------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 14     | SUB       | AR<br>FX<br>YC<br>AAR<br>FFX<br>AAC<br>FFC<br>ACA<br>FCF | A<sub>1</sub> <- A<sub>1</sub> - R<br>F<sub>1</sub> <- F<sub>1</sub> - X<br>Y<sub>1</sub> <- Y<sub>1</sub> - C<br>A<sub>1</sub> <- A<sub>2</sub> - R<br>F<sub>1</sub> <- F<sub>2</sub> - X<br>A<sub>1</sub> <- A<sub>2</sub> - C<br>F<sub>1</sub> <- F<sub>2</sub> - C<br>A<sub>1</sub> <- C - A<sub>2</sub><br>F<sub>1</sub> <- C - F<sub>2</sub> |

### Multiplication

| Opcode | Pneumonic | Operands                                                 | Operation                                                                                                                                                                                                                                                                                                                                                                           |
| ------ | --------- | -------------------------------------------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 15     | MULT      | RR<br>FX<br>XC<br>RRR<br>FFX<br>RRC<br>FFC<br>RCR<br>FCF | R<sub>1</sub> <- R<sub>1</sub> \* R<sub>2</sub><br>F<sub>1</sub> <- F<sub>1</sub> \* X<br>X<sub>1</sub> <- X<sub>1</sub> \* C<br>R<sub>1</sub> <- R<sub>2</sub> \* R<sub>3</sub><br>F<sub>1</sub> <- F<sub>2</sub> \* X<br>R<sub>1</sub> <- R<sub>2</sub> \* C<br>F<sub>1</sub> <- F<sub>2</sub> \* C<br>R<sub>1</sub> <- C \* R<sub>2</sub><br>F<sub>1</sub> <- C \* F<sub>2</sub> |

### Division

| Opcode | Pneumonic | Operands                                                                 | Operation                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                      |
| ------ | --------- | ------------------------------------------------------------------------ | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| 16     | DIV       | RR<br>FX<br>XC<br>RRR<br>FFX<br>RRC<br>FFC<br>RCR<br>FCF<br>RRRR<br>RRRC | R<sub>1</sub> <- R<sub>1</sub> / R<br>F<sub>1</sub> <- F<sub>1</sub> / X<br>X<sub>1</sub> <- X<sub>1</sub> / C<br>R<sub>1</sub> <- R<sub>2</sub> / R<br>F<sub>1</sub> <- F<sub>2</sub> / X<br>R<sub>1</sub> <- R<sub>2</sub> / C<br>F<sub>1</sub> <- F<sub>2</sub> / C<br>R<sub>1</sub> <- C / R<sub>2</sub><br>F<sub>1</sub> <- C / F<sub>2</sub><br>R<sub>1</sub> <- R<sub>3</sub> / R<sub>4</sub>; R<sub>2</sub> <- R<sub>3</sub> % R<sub>4</sub><br>R<sub>1</sub> <- R<sub>3</sub> / C; R<sub>2</sub> <- R<sub>3</sub> % C |
| 16     | RECIP     | F                                                                        | F <- 1 / F                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                     |

## Logical and Conditional Instructions

### Complement

| Opcode | Pneumonic | Operands | Operation |
| ------ | --------- | -------- | --------- |
| 17     | COMPL     | R        | R <- \~R  |

### Bitwise AND

| Opcode | Pneumonic | Operands               | Operation                                                                                                                                                                    |
| ------ | --------- | ---------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 18     | AND       | RR<br>RC<br>RRR<br>RRC | R<sub>1</sub> <- R<sub>1</sub> & R<sub>2</sub><br>R<sub>1</sub> <- R<sub>1</sub> & C<br>R<sub>1</sub> <- R<sub>2</sub> & R<sub>3</sub><br>R<sub>1</sub> <- R<sub>2</sub> & C |

### Bitwise OR

| Opcode | Pneumonic | Operands               | Operation                                                                                                                                                                        |
| ------ | --------- | ---------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 19     | OR        | RR<br>RC<br>RRR<br>RRC | R<sub>1</sub> <- R<sub>1</sub> \| R<sub>2</sub><br>R<sub>1</sub> <- R<sub>1</sub> \| C<br>R<sub>1</sub> <- R<sub>2</sub> \| R<sub>3</sub><br>R<sub>1</sub> <- R<sub>2</sub> \| C |

### Bitwise XOR

| Opcode | Pneumonic | Operands               | Operation                                                                                                                                                                    |
| ------ | --------- | ---------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 20     | XOR       | RR<br>RC<br>RRR<br>RRC | R<sub>1</sub> <- R<sub>1</sub> ^ R<sub>2</sub><br>R<sub>1</sub> <- R<sub>1</sub> ^ C<br>R<sub>1</sub> <- R<sub>2</sub> ^ R<sub>3</sub><br>R<sub>1</sub> <- R<sub>2</sub> ^ C |

### Test

| Opcode | Pneumonic | Operands | Operation          |
| ------ | --------- | -------- | ------------------ |
| 21     | TEST      | X        | Sets SR based on X |

### Compare

| Opcode | Pneumonic | Operands       | Operation                                                                                                                  |
| ------ | --------- | -------------- | -------------------------------------------------------------------------------------------------------------------------- |
| 22     | CMP       | AA<br>AC<br>FF | Sets SR based on A<sub>1</sub> - A<sub>2</sub><br>Sets SR based on A - C<br>Sets SR based on F<sub>1</sub> - F<sub>2</sub> |

## Shift Instructions

### Logical & Arithmetic Left Shift

Shifts the bits in the integer register to the left. Zero bit(s) is always shifted in on the right. These can be used for either logical or arithmetic left shift. Arithmetic left shift is equivalent to multiplying by powers of 2, i.e x << 1 is equivalent to x \* 2, x << 2 is equivalent to x \* 4, x << 3 is equivalent to x \* 8, etc.

| Opcode | Pneumonic | Operands               | Operation                                                                                                                                                                        |
| ------ | --------- | ---------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 23     | LSHIFT    | RR<br>RC<br>RRR<br>RRC | R<sub>1</sub> <- R<sub>1</sub> << R<sub>2</sub><br>R<sub>1</sub> <- R<sub>1</sub> << C<br>R<sub>1</sub> <- R<sub>2</sub> << R<sub>3</sub><br>R<sub>1</sub> <- R<sub>2</sub> << C |

### Logical Right Shift

Shifts the bits in the integer register to the right. Zero bit(s) is always shifted in on the left.

| Opcode | Pneumonic | Operands               | Operation                                                                                                                                                                        |
| ------ | --------- | ---------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 24     | RSHIFT    | RR<br>RC<br>RRR<br>RRC | R<sub>1</sub> <- R<sub>1</sub> >> R<sub>2</sub><br>R<sub>1</sub> <- R<sub>1</sub> >> C<br>R<sub>1</sub> <- R<sub>2</sub> >> R<sub>3</sub><br>R<sub>1</sub> <- R<sub>2</sub> >> C |

### Arithmetic Right Shift

Shifts the bits in the integer register to the right. Sign bit(s) is always shifted in on the right. This results in the equivalent of dividing a signed integer by powers of 2.

| Opcode | Pneumonic | Operands               | Operation                                                                                                                                                                        |
| ------ | --------- | ---------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 25     | ARSHIFT   | RR<br>RC<br>RRR<br>RRC | R<sub>1</sub> <- R<sub>1</sub> >> R<sub>2</sub><br>R<sub>1</sub> <- R<sub>1</sub> >> C<br>R<sub>1</sub> <- R<sub>2</sub> >> R<sub>3</sub><br>R<sub>1</sub> <- R<sub>2</sub> >> C |

### Left Rotate

Shifts the bits in the integer register to the left. The high bit that is shifted off is shifted in on the right.

| Opcode | Pneumonic | Operands               | Operation                                                                                                                                                                        |
| ------ | --------- | ---------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 26     | LROTATE   | RR<br>RC<br>RRR<br>RRC | R<sub>1</sub> <- R<sub>1</sub> << R<sub>2</sub><br>R<sub>1</sub> <- R<sub>1</sub> << C<br>R<sub>1</sub> <- R<sub>2</sub> << R<sub>3</sub><br>R<sub>1</sub> <- R<sub>2</sub> << C |

### Right Rotate

Shifts the bits in the integer register to the right. The low bit that is shifted off is shifted in on the left.

| Opcode | Pneumonic | Operands               | Operation                                                                                                                                                                        |
| ------ | --------- | ---------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 27     | RROTATE   | RR<br>RC<br>RRR<br>RRC | R<sub>1</sub> <- R<sub>1</sub> >> R<sub>2</sub><br>R<sub>1</sub> <- R<sub>1</sub> >> C<br>R<sub>1</sub> <- R<sub>2</sub> >> R<sub>3</sub><br>R<sub>1</sub> <- R<sub>2</sub> >> C |

## I/O Instructions

Input and output instructions read/write a specified number of bytes to a port which can be a stream to the console if `STDIN`, `STDOUT` or `STDERR` are used for the port or to a file that has been opened.

I/O sizes are specified in `<system/io.def>` using the following symbols. The `CHAR` size is unique in that it refers to a UTF-8 sequence that encodes a single codepoint and is therefore a variable number of bytes.

| Symbol | Size |
| ------ | ---- |
| CHAR   | 0    |
| BYTE   | 1    |
| SHORT  | 2    |
| WORD   | 4    |
| SINGLE | 4    |
| DWORD  | 8    |
| LONG   | 8    |
| DOUBLE | 8    |

### Input

If the number of bytes requested can not be read, then status register bit for Overflow will be set.

| Opcode | Pneumonic | Operands                 | Operation                                                                                                                                                                        |
| ------ | --------- | ------------------------ | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 28     | IN        | XZZ<br>XRR<br>XRZ<br>XZR | X <- Read Z<sub>1</sub> bytes from port Z<sub>2</sub><br>X <- Read R<sub>1</sub> bytes from port R<sub>2</sub><br>X <- Read R bytes from port Z<br>X <- Read Z bytes from port R |

### Output

| Opcode | Pneumonic | Operands                 | Operation                                                                                                                                                                    |
| ------ | --------- | ------------------------ | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 29     | OUT       | QZZ<br>QRR<br>QRZ<br>QZR | Write Z<sub>1</sub> bytes to port Z<sub>2</sub> <- Q<br>Write R<sub>1</sub> bytes to port R<sub>2</sub> <- Q<br>Write R bytes to port Z <- Q<br>Write Z bytes to port R <- Q |

### Pack

| Opcode | Pneumonic | Operands   | Operation                                                                                                                                                                                                                                                                                                                                                                                  |
| ------ | --------- | ---------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| 30     | PACK      | RR<br>RRRR | Combines two 16-bit values and stores the resulting low 32-bits into R<sub>1</sub>. Most significant bits are in R<sub>1</sub>.<br>R<sub>1</sub> <- R<sub>1</sub>R<sub>2</sub><br>Combines four 8-bit values and stores the resulting low 32-bits into R<sub>1</sub>. Most significant bits are in R<sub>1</sub>.<br>R<sub>1</sub> <- R<sub>1</sub>R<sub>2</sub>R<sub>3</sub>R<sub>4</sub> |

### Pack64

| Opcode | Pneumonic | Operands   | Operation                                                                                                                                                                                                                                                                                                                                                                           |
| ------ | --------- | ---------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 31     | PACK64    | RR<br>RRRR | Combines two 32-bit values and stores the resulting 64-bits into R<sub>1</sub>. Most significant bits are in R<sub>1</sub>.<br>R<sub>1</sub> <- R<sub>1</sub>R<sub>2</sub><br>Combines four 16-bit values and stores the resulting 64-bits into R<sub>1</sub>. Most significant bits are in R<sub>1</sub>.<br>R<sub>1</sub> <- R<sub>1</sub>R<sub>2</sub>R<sub>3</sub>R<sub>4</sub> |

### Unpack

| Opcode | Pneumonic | Operands   | Operation                                                                                                                                                                                                                                                                                                                                                                                                                                |
| ------ | --------- | ---------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 32     | UNPACK    | RR<br>RRRR | Breaks low 32-bits of R<sub>1</sub> into two 16-bit values and stores the results across both registers. Most significant bits are in R<sub>1</sub>.<br>R<sub>1</sub> -> R<sub>1</sub>R<sub>2</sub><br>Breaks low 32-bits of R<sub>1</sub> into four 8-bit values and stores the results across all four registers. Most significant bits are in R<sub>1</sub>.<br>R<sub>1</sub> -> R<sub>1</sub>R<sub>2</sub>R<sub>3</sub>R<sub>4</sub> |

### Unpack64

| Opcode | Pneumonic | Operands   | Operation                                                                                                                                                                                                                                                                                                                                                                                                   |
| ------ | --------- | ---------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 33     | UNPACK64  | RR<br>RRRR | Breaks R<sub>1</sub> into two 32-bit values and stores the results across both registers. Most significant bits are in R<sub>1</sub>.<br>R<sub>1</sub> -> R<sub>1</sub>R<sub>2</sub><br>Breaks R<sub>1</sub> into four 16-bit values and stores the results across all four registers. Most significant bits are in R<sub>1</sub>.<br>R<sub>1</sub> -> R<sub>1</sub>R<sub>2</sub>R<sub>3</sub>R<sub>4</sub> |

### Compare and Set

Performs atomic set of a memory location. Only if the current value of the memory location matches the old value does it then set it to the new value. Sets status register bit Overflow if successful.

| Opcode | Pneumonic | Operands                     | Operation                                                                                                                                                             |
| ------ | --------- | ---------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 34     | CAS       | RRAO<br>CCAO<br>RCAO<br>CRAO | Atomic compare and set<br>First operand is old value<br>Second operand is new value<br>Remaining arguments are address + offset.<br>Sets overflow flag if successful. |

### Endian Mode

| Opcode | Pneumonic | Operands             | Operation                                                                                                                                                            |
| ------ | --------- | -------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 35     | ENDIAN    | RR<br>RZ<br>ZR<br>ZZ | Sets I/O Port endian mode to big-endian or little-endian<br>First operand is port [0-255]<br>Second operand is mode (TRUE for little-endian, FALSE for big-endian) |

## Protect Registers/Memory

### Save Registers

| Opcode | Pneumonic | Operands | Operation                                                                                                                              |
| ------ | --------- | -------- | -------------------------------------------------------------------------------------------------------------------------------------- |
| 36     | Save      | RR<br>FF | Saves registers R<sub>1</sub> through R<sub>2</sub> to the stack.<br>Saves registers F<sub>1</sub> through F<sub>2</sub> to the stack. |

### Restore Registers

| Opcode | Pneumonic | Operands | Operation                                                                                                                                        |
| ------ | --------- | -------- | ------------------------------------------------------------------------------------------------------------------------------------------------ |
| 37     | Restore   | RR<br>FF | Restores registers R<sub>1</sub> through R<sub>2</sub> from the stack.<br>Restores registers F<sub>1</sub> through F<sub>2</sub> from the stack. |

### Protect Read-Only Memory

| Opcode | Pneumonic | Operands | Operation                                                                                                                                                                                                                                                                     |
| ------ | --------- | -------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 38     | ReadOnly  | C1       | Protects memory addressed from SP through C1 as read-only memory. The Assembler will add a ReadOnly instruction at the beginning of your program that protects memory from 0 through `__DATA__`. Define label `__DATA__` at the beginning of your read-write data directives. |

<footer>

<div id="footer-links"></div>

<!--#include virtual="footer_links.html" -->
<!--#include virtual="social_links.html" -->
<!--#include virtual="donate_links.html" -->

©2022-2026 [Richard Lesh](http://www.lesh.cloud/). All rights reserved.

</footer>

