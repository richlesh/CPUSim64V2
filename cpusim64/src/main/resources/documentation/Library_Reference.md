<style>
    @import url("styles.css");
    @import url("styles2.css");
    img {background-color: #ddf;}
</style>

<header>

# CPUSim64 Library Reference

The CPUSim64 comes with many library functions to make programming in CPU64 assembly easier. These functions are defined in `.asm` files and included using the `#include` preprocessor directive. Functions use stack-based calling conventions for arguments and return a value in `R0` or `F0`.

Libraries also contain macros that use register-based calling conventions. Macros are defined in `.def` files along with the definitions for interrupts used by that library. When invoking macros, there is no guarantee that the registers `R0`, `R1`, `R2`, `F0`, `F1` or `F2` will be preserved. Most macros return a value in `R0` or `F0`.

</header>

### \<system/ansi_color.asm>

This file defines control sequences for controlling an ANSI 16-Color Terminal. These symbols are labels for strings that you can send to the console using `iPUTS` or `puts()`.

| Label                          | Description                                                                            |
| ------------------------------ | -------------------------------------------------------------------------------------- |
| ANSI_COLOR$RESET               | Resets all styles and colors                                                           |
| ANSI_COLOR$BOLD                | Sets bold style                                                                        |
| ANSI_COLOR$DIM                 | Sets dim/faint style                                                                   |
| ANSI_COLOR$ITALIC              | Sets italic style                                                                      |
| ANSI_COLOR$UNDERLINE           | Sets underline style                                                                   |
| ANSI_COLOR$BLINK               | Sets blinking style                                                                    |
| ANSI_COLOR$REVERSE             | Sets reversed style                                                                    |
| ANSI_COLOR$HIDDEN              | Sets hidden style                                                                      |
| ANSI_COLOR$STRIKETHROUGH       | Sets strikethrough style                                                               |
| ANSI_COLOR$RESET_BOLD_DIM      | Resets only the bold or dim style                                                      |
| ANSI_COLOR$RESET_ITALIC        | Resets the italic style                                                                |
| ANSI_COLOR$RESET_UNDERLINE     | Resets only the underline style                                                        |
| ANSI_COLOR$RESET_BLINK         | Resets the blink style                                                                 |
| ANSI_COLOR$RESET_REVERSE       | Resets only the reversed style                                                         |
| ANSI_COLOR$RESET_HIDDEN        | Resets the hidden style                                                                |
| ANSI_COLOR$RESET_STRIKETHROUGH | Resets the strikethrough style                                                         |
| ANSI_COLOR$RESET_COLOR         | Resets only the foreground color                                                       |
| ANSI_COLOR$RESET_BG            | Resets only the background color                                                       |
| ANSI_COLOR$BLACK               | Set foreground color to black                                                          |
| ANSI_COLOR$RED                 | Set foreground color to red                                                            |
| ANSI_COLOR$GREEN               | Set foreground color to green                                                          |
| ANSI_COLOR$YELLOW              | Set foreground color to yellow                                                         |
| ANSI_COLOR$BLUE                | Set foreground color to blue                                                           |
| ANSI_COLOR$MAGENTA             | Set foreground color to magenta                                                        |
| ANSI_COLOR$CYAN                | Set foreground color to cyan                                                           |
| ANSI_COLOR$WHITE               | Set foreground color to white                                                          |
| ANSI_COLOR$BRIGHT_BLACK        | Set foreground color to bright black                                                   |
| ANSI_COLOR$BRIGHT_RED          | Set foreground color to bright red                                                     |
| ANSI_COLOR$BRIGHT_GREEN        | Set foreground color to bright green                                                   |
| ANSI_COLOR$BRIGHT_YELLOW       | Set foreground color to bright yellow                                                  |
| ANSI_COLOR$BRIGHT_BLUE         | Set foreground color to bright blue                                                    |
| ANSI_COLOR$BRIGHT_MAGENTA      | Set foreground color to bright magenta                                                 |
| ANSI_COLOR$BRIGHT_CYAN         | Set foreground color to bright cyan                                                    |
| ANSI_COLOR$BRIGHT_WHITE        | Set foreground color to bright white                                                   |
| ANSI_COLOR$BG_BLACK            | Set background color to black                                                          |
| ANSI_COLOR$BG_RED              | Set background color to red                                                            |
| ANSI_COLOR$BG_GREEN            | Set background color to green                                                          |
| ANSI_COLOR$BG_YELLOW           | Set background color to yellow                                                         |
| ANSI_COLOR$BG_BLUE             | Set background color to blue                                                           |
| ANSI_COLOR$BG_MAGENTA          | Set background color to magenta                                                        |
| ANSI_COLOR$BG_CYAN             | Set background color to cyan                                                           |
| ANSI_COLOR$BG_WHITE            | Set background color to white                                                          |
| ANSI_COLOR$BG_BRIGHT_BLACK     | Set background color to bright black                                                   |
| ANSI_COLOR$BG_BRIGHT_RED       | Set background color to bright red                                                     |
| ANSI_COLOR$BG_BRIGHT_GREEN     | Set background color to bright green                                                   |
| ANSI_COLOR$BG_BRIGHT_YELLOW    | Set background color to bright yellow                                                  |
| ANSI_COLOR$BG_BRIGHT_BLUE      | Set background color to bright blue                                                    |
| ANSI_COLOR$BG_BRIGHT_MAGENTA   | Set background color to bright magenta                                                 |
| ANSI_COLOR$BG_BRIGHT_CYAN      | Set background color to bright cyan                                                    |
| ANSI_COLOR$BG_BRIGHT_WHITE     | Set background color to bright white                                                   |
| ANSI_COLOR$CLEAR_TO_EOL        | Clear from cursor to end of line                                                       |
| ANSI_COLOR$CLEAR_LINE          | Clear the entire line                                                                  |
| ANSI_COLOR$CLEAR_SCREEN        | Clear the entire screen using the current background color and move cursor to top-left |
| ANSI_COLOR$HIDE_CURSOR         | Hide the cursor                                                                        |
| ANSI_COLOR$SHOW_CURSOR         | Show the cursor                                                                        |

| Function  | Description                                                                                                              |
| --------- | ------------------------------------------------------------------------------------------------------------------------ |
| setcursor | `setcursor(row, col)`<br>Moves the cursor to the specified `row` (0-based) and `col` (0-based) position on the terminal. |

### \<system/console.asm>

This file provides functions for drawing animated console widgets to STDOUT using ANSI colors and Unicode block characters. Each function renders a single frame; call it repeatedly (redrawing on the same line with a carriage return) to animate. Colors are specified using the labels from `<system/ansi_color.asm>` (for example `ANSI_COLOR$BRIGHT_MAGENTA`).

| Function             | Description                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                                               |
| -------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| progress_bar_percent | `progress_bar_percent(num, pct, ANSI_color)`<br>Renders one frame of a percentage progress bar `num` characters wide. `pct` is a floating-point fill fraction, clamped to the range `[0.0, 1.0]`. The filled portion is drawn with full-block characters in `ANSI_color` and the remainder with light-shade characters. While below 100% the integral percentage is appended, right-aligned to 3 columns; at exactly 100% the percentage is omitted and the color is reset to the terminal default. Returns `0` in `R0`.                                                                                                                                                                                                                                                  |
| progress_bar         | `progress_bar(num, cnt, ANSI_color)`<br>Renders one frame of an indeterminate "Cylon-eye" scanner `num` characters wide. `cnt` is a frame counter that advances the eye; the eye bounces back and forth across the bar as `cnt` increases, leaving a fading trail. `ANSI_color` is the color of the eye and its trail; passing `0` hides the eye. Returns `0` in `R0`.                                                                                                                                                                                                                                                                                                                                                                                                    |
| working_bar          | `working_bar(size, percent_done, ANSI_color) Renders one frame of a bouncing "Cylon-eye" activity indicator drawn as [ ● ] with a single dot (U+25CF BLACK CIRCLE) sweeping back and forth inside brackets. size is the interior width in characters. percent_done is a floating-point value driving the animation (0.0–1.0 is one full sweep cycle, and the value can exceed 1.0 to continue looping). The dot's position is computed from a cosine curve so it eases smoothly at each end before reversing direction. ANSI_color sets the dot's color while animating; pass 0 to hide the dot (renders a blank space instead). Prefix output with '\r' on repeated calls to redraw the bar in place and produce an animation effect. Returns nothing meaningful in R0.` |

### \<system/debug.def>

These debug macros only compile into your code if the assembler is passed the `--DEBUG` option. This allows you to retain debugging instructions and still create "non-debug" code that doesn't have the debugging instructions present just by omitting the `--DEBUG` option.

| Macro                      | Description                                                                                                                                                                                                                                                  |
| -------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| DEBUG_MSG                  | `DEBUG_MSG(fmt, ...)`<br>Formats a printf-style format string using the variable number of arguments supplied and prints it as a debug message.                                                                                                              |
| COND_DEBUG_MSG             | `COND_DEBUG_MSG(cond, fmt, ...)`<br>Formats a prinf-style format string using the variable number of arguments supplied and prints it as a debug message if the argument `cond` is true, otherwise it prints nothing.                                        |
| printCPU                   | `printCPU()`<br>Prints the current state of the CPU.                                                                                                                                                                                                         |
| SET_EXIT_ON_ASSERT_FAILURE | `SET_EXIT_ON_ASSERT_FAILURE(b)`<br>Sets the mode for asserts. If the argument `b` is true, assert macros will print message and then exit the program if they fail. Otherwise assert macros will print a message if they fail but not exit. Default is true. |
| ASSERT_IS_TRUE             | `ASSERT_IS_TRUE(isTrue, message)`<br>Asserts that a condition is true. Prints the message if the assertion fails.                                                                                                                                            |
| ASSERT_IS_FALSE            | `ASSERT_IS_FALSE(isFalse, message)`<br>Asserts that a condition is false. Prints the message if the assertion fails.                                                                                                                                         |
| ASSERT_EQ                  | `ASSERT_EQ(expected, actual, message)`<br>Asserts that integer values `expected` and `actual` are equal. Prints the message if the assertion fails.                                                                                                          |
| ASSERT_NE                  | `ASSERT_NE(expected, actual, message)`<br>Asserts that integer values `expected` and `actual` are not equal. Prints the message if the assertion fails.                                                                                                      |
| ASSERT_GT                  | `ASSERT_GT(expected, actual, message)`<br>Asserts that integer value `expected` is greater than `actual`. Prints the message if the assertion fails.                                                                                                         |
| ASSERT_LT                  | `ASSERT_LT(expected, actual, message)`<br>Asserts that integer value `expected` is less than `actual`. Prints the message if the assertion fails.                                                                                                            |
| ASSERT_GE                  | `ASSERT_GE(expected, actual, message)`<br>Asserts that integer value `expected` is greater than or equal to `actual`. Prints the message if the assertion fails.                                                                                             |
| ASSERT_LE                  | `ASSERT_LE(expected, actual, message)`<br>Asserts that integer value `expected` is less than or equal to `actual`. Prints the message if the assertion fails.                                                                                                |
| ASSERT_EQ_FP               | `ASSERT_EQ_FP(expected, actual, message)`<br>Asserts that floating point values `expected` and `actual` are equal. Prints the message if the assertion fails.                                                                                                |
| ASSERT_NE_FP               | `ASSERT_NE_FP(expected, actual, message)`<br>Asserts that floating point values `expected` and `actual` are not equal. Prints the message if the assertion fails.                                                                                            |
| ASSERT_GT_FP               | `ASSERT_GT_FP(expected, actual, message)`<br>Asserts that floating point value `expected` is greater than `actual`. Prints the message if the assertion fails.                                                                                               |
| ASSERT_LT_FP               | `ASSERT_LT_FP(expected, actual, message)`<br>Asserts that floating point value `expected` is less than `actual`. Prints the message if the assertion fails.                                                                                                  |
| ASSERT_GE_FP               | `ASSERT_GE_FP(expected, actual, message)`<br>Asserts that floating point value `expected` is greater than or equal to `actual`. Prints the message if the assertion fails.                                                                                   |
| ASSERT_LE_FP               | `ASSERT_LE_FP(expected, actual, message)`<br>Asserts that floating point value `expected` is less than or equal to `actual`. Prints the message if the assertion fails.                                                                                      |

The floating point assertion macros require that both float values be registers. The integer assertion macros can use a register or a literal for the values.

### \<system/io.def>

These are the I/O macros defined for CPUSim64.

| Macro     | Description                                                                                                                                                                                                                                                                                        |
| --------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| IN0       | `IN0(register,port)`<br>Reads one Unicode codepoint from the port.                                                                                                                                                                                                                                 |
| IN1       | `IN1(register,port)`<br>Reads one byte from the port.                                                                                                                                                                                                                                              |
| IN2       | `IN2(register,port)`<br>Reads one 2 byte short word from the port.                                                                                                                                                                                                                                 |
| IN4       | `IN4(register,port)`<br>Reads one 4 byte word from the port.                                                                                                                                                                                                                                       |
| IN8       | `IN8(register,port)`<br>Reads one 8 byte long word from the port.                                                                                                                                                                                                                                  |
| OUT0      | `OUT0(register, port)`<br>Writes one Unicode codepoint to the port.                                                                                                                                                                                                                                |
| OUT1      | `OUT1(register, port)`<br>Writes one byte to the port.                                                                                                                                                                                                                                             |
| OUT2      | `OUT2(register, port)`<br>Writes one 2 byte short word to the port.                                                                                                                                                                                                                                |
| OUT4      | `OUT4(register, port)`<br>Writes one 4 byte word to the port.                                                                                                                                                                                                                                      |
| OUT8      | `OUT8(register, port)`<br>Writes one 8 byte long to the port.                                                                                                                                                                                                                                      |
| FEOF      | `FEOF(port)`<br>Sets `r0` to TRUE (-1) if the port has reached end-of-file, else FALSE (0). Use after an `IN` read returns -1 to distinguish a genuine 8-byte value of -1 (0xFFFFFFFFFFFFFFFF) from end-of-file. For 1, 2 and 4-byte reads a -1 result always means end-of-file.                   |
| FERROR    | `FERROR(port)`<br>Sets `r0` to TRUE (-1) if the port is in an error state, else FALSE (0).                                                                                                                                                                                                         |
| SEEK_PORT | `SEEK_PORT(port, position)`<br>Moves the position of a random-access port (see `iSEEK`). Sets `r0` to the new byte position, or -1 on error. `SEEK_BEGIN` (0) and `SEEK_END` (the largest `MOVE` immediate, 2<sup>41</sup>-1; any position at or past the end works) are defined for the position. |
| TELL_PORT | `TELL_PORT(port)`<br>Sets `r0` to the current byte position of a random-access port, or -1 if the port cannot seek.                                                                                                                                                                                |

### \<system/io.asm>

These are the I/O functions defined for CPUSim64.

| Function                   | Description                                                                                                                                                                                                                                                                                                                                       |
| -------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| fgetline                   | `fgetline(port, buffer)`<br>Read an entire line of text input from the `port`. The `buffer` argument points to a heap allocated buffer. Returns `0` on EOF or error. Returns `buffer` or perhaps a reallocated heap block. Must free when done with `buffer`.                                                                                     |
| put_nl                     | `put_nl()`<br>Thread safe output of the newline character(s) to STDOUT.                                                                                                                                                                                                                                                                           |
| fput_nl                    | `fput_nl(port)`<br>Non-thread safe output of the newline character(s) to the port.                                                                                                                                                                                                                                                                |
| putc                       | `putc(cp)`<br>Thread safe output of the Unicode codepoint to STDOUT.                                                                                                                                                                                                                                                                              |
| fputc                      | `fputc(port, cp)`<br>Non-thread safe output of the Unicode codepoint to the port.                                                                                                                                                                                                                                                                 |
| puts                       | `puts(str)`<br>Thread safe output of the UTF-8 string pointed to by `str` to STDOUT.                                                                                                                                                                                                                                                              |
| fputs                      | `fputs(port, str)`<br>Non-thread safe output of the UTF-8 string pointed to by `str` to the port.                                                                                                                                                                                                                                                 |
| putline                    | `putline(str)`<br>Thread safe output of the UTF-8 string pointed to by `str` to STDOUT with a newline appended.                                                                                                                                                                                                                                   |
| fputline                   | `fputline(port, str)`<br>Non-thread safe output of the UTF-8 string pointed to by `str` to the port with a newline appended.                                                                                                                                                                                                                      |
| put_int                    | `put_int(value, base)`<br>Thread safe output of the integer `value` to STDOUT using the specified base.                                                                                                                                                                                                                                           |
| fput_int                   | `fput_int(port, value, base)`<br>Non-thread safe output of the integer `value` to the port using the specified base.                                                                                                                                                                                                                              |
| put_dec                    | `put_dec(value)`<br>Thread safe output of the integer `value` to STDOUT using base 10.                                                                                                                                                                                                                                                            |
| fput_dec                   | `fput_dec(port, value)`<br>Non-thread safe output of the integer `value` to the port using base 10.                                                                                                                                                                                                                                               |
| put_hex                    | `put_hex(value)`<br>Thread safe output of the integer `value` to STDOUT using base 16.                                                                                                                                                                                                                                                            |
| fput_hex                   | `fput_hex(port, value)`<br>Non-thread safe output of the integer `value` to the port using base 16.                                                                                                                                                                                                                                               |
| put_hex_size               | `put_hex_size(value, size)`<br>Thread safe output of the integer `value` to STDOUT using base 16. Outputs at least `size` digits by padding with 0.                                                                                                                                                                                               |
| fput_hex_size              | `fput_hex_size(port, value, size)`<br>Non-thread safe output of the integer `value` to the port using base 16. Outputs at least `size` digits by padding with 0.                                                                                                                                                                                  |
| put_fp                     | `put_fp(value, prec)`<br>Thread safe output of the float `value` to STDOUT. Output is rounded to `prec` significant digits.                                                                                                                                                                                                                       |
| fput_fp                    | `fput_fp(port, value, prec)`<br>Non-thread safe output of the float `value` to the port. Output is rounded to `prec` significant digits.                                                                                                                                                                                                          |
| printf                     | `printf(fmt, values...)`<br>Thread safe output of the format string pointed to by `fmt` using `values` to STDOUT. Format specifiers include: %s, %c, %d, %x and %f.                                                                                                                                                                               |
| fprintf                    | `fprintf(port, fmt, values...)`<br>Non-thread safe output of the format string pointed to by `fmt` using `values` to `port`. Format specifiers include: %s, %c, %d, %x and %f.                                                                                                                                                                    |
| cond_printf                | `cond_printf(cond, fmt, values...)`<br>Thread safe output of the format string pointed to by `fmt` using `values` to STDOUT only if `cond` is true. Format specifiers include: %s, %c, %d, %x and %f. (Note: this is a macro, not a function.)                                                                                                    |
| cond_fprintf               | `cond_fprintf(cond, port, fmt, values...)`<br>Non-thread safe output of the format string pointed to by `fmt` using `values` to `port` only if `cond` is true. Format specifiers include: %s, %c, %d, %x and %f.                                                                                                                                  |
| fatal                      | `fatal(fmt, values...)`<br>Thread safe output of the format string pointed to by `fmt` using `values` to STDERR. Format specifiers include: %s, %c, %d, %x and %f. After output the program is terminated.                                                                                                                                        |
| cond_fatal                 | `printf(cond, fmt, values...)`<br>Thread safe output of the format string pointed to by `fmt` using `values` to STDERR only if `cond` is true. Format specifiers include: %s, %c, %d, %x and %f. If `cond` is true the program is terminated.                                                                                                     |
| openTextFile               | `openTextFile(filename, mode)`<br>Opens the text file specified by `filename` using `mode` (`READ_MODE`, `WRITE_MODE` or `APPEND_MODE`). A non-negative port number is returned if successful whereas `-1` on error. Reading or writing to text files will convert between operating system specific newlines and the newline (`'\n'`) character. |
| openRawFile                | `openRawFile(filename, mode)`<br>Opens the raw file specified by `filename` using `mode` (`READ_MODE`, `WRITE_MODE` or `APPEND_MODE`). A non-negative port number is returned if successful whereas `-1` on error. Reading or writing to raw files will not perform any newline conversions.                                                      |
| openRandomAccessFile       | `openRandomAccessFile(filename)`<br>Opens the file specified by `filename` for reading and writing at any position (see `iOPEN_RANDOM_ACCESS_FILE`). The file is created if it does not exist and is never truncated. A non-negative port number is returned if successful whereas `-1` on error.                                                 |
| seek                       | `seek(port, position)`<br>Moves the position of a random-access port: `position` ≥ 0 counts from the beginning, a negative `position` from the end, and `SEEK_END` moves to the end. Returns the new byte position, or `-1` on error.                                                                                                             |
| tell                       | `tell(port)`<br>Returns the current byte position of a random-access port, or `-1` if the port cannot seek.                                                                                                                                                                                                                                       |
| closeFile                  | `closeFile(port)`<br>Closes the port specified and makes it available for reuse.                                                                                                                                                                                                                                                                  |
| flush                      | `flush(port)`<br>Flushes buffered writes to the port.                                                                                                                                                                                                                                                                                             |
| deleteFile                 | `deleteFile(filespec)`<br>Deletes the file specified by the pointer to UTF-8 string `filespec`.                                                                                                                                                                                                                                                   |
| makeDirectory              | `makeDirectory(path)`<br>Creates the directory specified by the pointer to UTF-8 string `path`.                                                                                                                                                                                                                                                   |
| deleteDirectory            | `deleteDirectory(path)`<br>Deletes the directory (if empty) specified by the pointer to UTF-8 string `path`.                                                                                                                                                                                                                                      |
| isDirectory                | `isDirectory(path)`<br>Returns true if the path specified by the pointer to UTF-8 string `path` is a directory.                                                                                                                                                                                                                                   |
| deleteFiles                | `deleteFiles(strList)`<br>Deletes the files specified in the list of pointers to UTF-8 strings.                                                                                                                                                                                                                                                   |
| listFiles                  | `listFiles(path)`<br>Returns a heap allocated list of UTF-8 strings for the files in directory specified by the pointer to UTF-8 string `path`.                                                                                                                                                                                                   |
| isFile                     | `isFile(path)`<br>Returns true if the path specified by the pointer to UTF-8 string `path` is a regular file.                                                                                                                                                                                                                                     |
| fileExists                 | `fileExists(path)`<br>Returns true if the file specified by the pointer to UTF-8 string `path` exists.                                                                                                                                                                                                                                            |
| tempDirectory              | `tempDirectory(prefix)`<br>Returns a heap allocated UTF-8 string with a valid temporary directory location using `prefix` at the beginning of the directory name.                                                                                                                                                                                 |
| tempFile                   | `tempFile(prefix, suffix)`<br>Returns a heap allocated UTF-8 string with a valid temporary file location using `prefix` at the beginning of the file name and `suffix` at the end.                                                                                                                                                                |
| copy_text_file             | `copy_text_file(fromPort, toPort)`<br>Copies the text file from the open port `fromPort` to the open port `toPort`.                                                                                                                                                                                                                               |
| copy_raw_file              | `copy_raw_file(fromPort, toPort)`<br>Copies the raw file from the open port `fromPort` to the open port `toPort`.                                                                                                                                                                                                                                 |
| printIntArray              | `printIntArray(addrArg)`<br>Prints the array of integers to STDOUT as a comma separated list.                                                                                                                                                                                                                                                     |
| printFloatArray            | `printFloatArray(addrArg, precision)`<br>Prints the array of floats to STDOUT as a comma separated list using the specified precision.                                                                                                                                                                                                            |
| printStringArray           | `printStringArray(addrArg)`<br>Prints the array of UTF-8 strings to STDOUT as a comma separated list.                                                                                                                                                                                                                                             |
| printIntegerArrayWithIndex | `printIntegerArrayWithIndex(a)`<br>Prints an array of integers with the index and value.                                                                                                                                                                                                                                                          |
| printFloatArrayWithIndex   | `printFloatArrayWithIndex(a)`<br>Prints an array of floats with the index and value.                                                                                                                                                                                                                                                              |
| printStringArrayWithIndex  | `printStringArrayWithIndex(a)`<br>Prints an array of strings with the index and value.                                                                                                                                                                                                                                                            |

### \<system/math.def>

| Macro | Description                                                  |
| ----- | ------------------------------------------------------------ |
| MIN   | `MIN(a, b)`<br>Returns in R0 the smaller of integers a or b. |
| MAX   | `MAX(a, b)`<br>Returns in R0 the larger of integers a or b.  |
| FMIN  | `FMIN(a, b)`<br>Returns in F0 the smaller of float a or b.   |
| FMAX  | `FMAX(a, b)`<br>Returns in F0 the larger of float a or b.    |

### \<system/math.asm>

These are the math functions defined for CPUSim64. Integer arguments can be general purpose registers or integer constants. They are indicated by arguments named i, j, k, etc. Floating point arguments must be floating point registers. Floating point arguments are indicated using names x, y, z, a, b, c, etc.

| Function   | Description                                                                                                                                            |
| ---------- | ------------------------------------------------------------------------------------------------------------------------------------------------------ |
| abs        | `abs(i)`<br>Returns in R0 the absolute value of the integer i.                                                                                         |
| acos       | `acos(x)`<br>Returns inverse cosine of x as radians.                                                                                                   |
| asin       | `asin(x)`<br>Returns inverse sine of x as radians.                                                                                                     |
| atan       | `atan(x)`<br>Returns inverse tangent of x as radians.                                                                                                  |
| atan2      | `atan2(x, y)`<br>Returns inverse tangent of x/y as radians even if denom is 0.                                                                         |
| sinh       | `sinh(x)`<br>Returns in F0 the hyperbolic sine of x.                                                                                                   |
| cosh       | `cosh(x)`<br>Returns in F0 the hyperbolic cosine of x.                                                                                                 |
| tanh       | `tanh(x)`<br>Returns in F0 the hyperbolic tangent of x.                                                                                                |
| asinh      | `asinh(x)`<br>Returns in F0 the inverse hyperbolic sine of x.                                                                                          |
| acosh      | `acosh(x)`<br>Returns in F0 the inverse hyperbolic cosine of x.                                                                                        |
| atanh      | `atanh(x)`<br>Returns in F0 the inverse hyperbolic tangent of x.                                                                                       |
| ceil       | `ceil(x)`<br>Returns in F0 the smallest integer greater than float x.                                                                                  |
| cos        | `cos(x)`<br>Returns cosine of x (in radians).                                                                                                          |
| exp        | `exp(x)`<br>Returns in F0 the value e^x.                                                                                                               |
| exp10      | `exp10(x)`<br>Returns in F0 the value 10.^x.                                                                                                           |
| exp2       | `exp2(x)`<br>Returns in F0 the value 2.^x.                                                                                                             |
| fabs       | `fabs(x)`<br>Returns in F0 the absolute value of the float x.                                                                                          |
| fastpow    | `fastpow(x, j)`<br>Returns in F0 the value x^j using fast exponentiation algorithm.                                                                    |
| floor      | `floor(x)`<br>Returns in F0 the largest integer less than float x.                                                                                     |
| fmax       | `fmax(a, b)`<br>Returns in F0 the larger of float a or b.                                                                                              |
| fmin       | `fmin(a, b)`<br>Returns in F0 the smaller of float a or b.                                                                                             |
| fsum       | `fsum(array)`<br>Returns in F0 the sum of the floats at address array. First element of array is the array size.                                       |
| idiv       | `idiv(i, j)`<br>Returns in R0 the integer result of i/j.                                                                                               |
| ifastpow   | `ifastpow(i, j)`<br>Returns in R0 the value i^j using fast exponentiation algorithm.                                                                   |
| ln_base    | `ln_base()`<br>Returns in F0 the base of the natural logarithm *e*.                                                                                    |
| log        | `log(x)`<br>Returns in F0 the natural logarithm of x.                                                                                                  |
| log10      | `log10(x)`<br>Returns in F0 the common logarithm of x.                                                                                                 |
| log2       | `log2(x)`<br>Returns in F0 the binary logarithm of x.                                                                                                  |
| max        | `max(i, j)`<br>Returns in R0 the larger of integers a or b.                                                                                            |
| min        | `min(i, j)`<br>Returns in R0 the smaller of integers a or b.                                                                                           |
| mod        | `mod(i, j)`<br>Returns in R0 the remainder after division of i/j.                                                                                      |
| pi         | `pi()`<br>Returns in F0 the mathematics constant π.                                                                                                    |
| pow        | `pow(x, y)`<br>Returns in F0 the value x^y.                                                                                                            |
| rand       | `rand(i, j)`<br>Returns in R0 a random value in the range [i,j].                                                                                     |
| random     | `random()`<br>Returns in F0 a random value in the range [0.0, 1.0).                                                                                   |
| remainder  | `remainder(num, denom)`<br>Returns in F0 the IEEE 754 remainder of num / denom.                                                                        |
| round      | `round(x)`<br>Returns in F0 the nearest integer to float x. It rounds down if the decimal part is less than 0.5 and rounds up if it is 0.5 or greater. |
| sin        | `sin(x)`<br>Returns sine of x (in radians).                                                                                                            |
| sqrt       | `sqrt(x)`<br>Returns in F0 the square root of float x.                                                                                                 |
| sum        | `sum(array)`<br>Returns in R0 the sum of the integers at address array. First element of array is the array size.                                      |
| tan        | `tan(x)`<br>Returns tangent of x (in radians).                                                                                                         |
| to_degrees | `to_degrees(x)`<br>Returns float converted from radians to degrees.                                                                                    |
| to_radians | `to_radians(x)`<br>Returns float converted from degrees to radians.                                                                                    |

### \<system/string.def>

These are the string macros defined for CPUSim64.

| Macro                 | Description                                                                                                                                                                               |
| --------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| FMT_DEC               | `FMT_DEC(x)`<br>Formats the value `x` as a base-10 (decimal) string.                                                                                                                      |
| FMT_HEX               | `FMT_HEX(x)`<br>Formats the value `x` as a hexadecimal string.                                                                                                                            |
| FMT_FLOAT             | `FMT_FLOAT(x)`<br>Formats the value `x` as a floating-point string.                                                                                                                       |
| PARSE_INT             | `PARSE_INT(x)`<br>Parses string `x` and converts it to an integer using automatic base detection.                                                                                         |
| PARSE_DEC             | `PARSE_DEC(x)`<br>Parses decimal string `x` and converts it to an integer.                                                                                                                |
| PARSE_HEX             | `PARSE_HEX(x)`<br>Parses hexadecimal string `x` and converts it to an integer.                                                                                                            |
| PARSE_FLOAT           | `PARSE_FLOAT(x)`<br>Parses string `x` and converts it to a floating-point value.                                                                                                          |
| TO_LOWER              | `TO_LOWER(x)`<br>Converts a single codepoint `x` to lowercase.                                                                                                                            |
| TO_UPPER              | `TO_UPPER(x)`<br>Converts a single codepoint `x` to uppercase.                                                                                                                            |
| TO_LOWER_STR          | `TO_LOWER_STR(x)`<br>Returns a lowercase version of string `x` as a heap allocated string.                                                                                                |
| TO_UPPER_STR          | `TO_UPPER_STR(x)`<br>Returns an uppercase version of string `x` as a heap allocated string.                                                                                               |
| STRLEN                | `STRLEN(s1)`<br>Returns the number of characters in string `s1`.                                                                                                                          |
| STRCOPY               | `STRCOPY(s1)`<br>Creates and returns a heap allocated copy of string `s1`.                                                                                                                |
| STRCMP                | `STRCMP(s1, s2)`<br>Compares strings `s1` and `s2` lexicographically. Returns negative integer if s1 < s2, `0` if equal, and a positive integer if s1 > s2.                               |
| STRICMP               | `STRICMP(s1, s2)`<br>Compares strings `s1` and `s2` lexicographically in a case-insensitive manner. Returns negative integer if s1 < s2, `0` if equal, and a positive integer if s1 > s2. |
| SUBSTRING             | `SUBSTRING(s, start, length)`<br>Extracts a substring from `s` starting at `start` with the specified `length`.                                                                           |
| PREFIX                | `PREFIX(s, length)`<br>Returns the first `length` characters of string `s`.                                                                                                               |
| SUFFIX                | `SUFFIX(s, length)`<br>Returns the last `length` characters of string `s`.                                                                                                                |
| CHAR_SEARCH           | `CHAR_SEARCH(s, char, startpos)`<br>Finds the first occurrence of codepoint `char` in `s` starting at `startpos` or -1 if not found.                                                      |
| LAST_CHAR_SEARCH      | `LAST_CHAR_SEARCH(s, char, startpos)`<br>Finds the last occurrence of codepoint `char` in `s` starting at `startpos` and searching backward or -1 if not found.                           |
| SUBSTRING_SEARCH      | `SUBSTRING_SEARCH(s, substr, startpos)`<br>Finds the first occurrence of `substr` in `s` starting at `startpos` or -1 if not found.                                                       |
| LAST_SUBSTRING_SEARCH | `LAST_SUBSTRING_SEARCH(s, substr, startpos)`<br>Finds the last occurrence of `substr` in `s` starting at `startpos` and searching backward or -1 if not found.                            |
| STARTS_WITH           | `STARTS_WITH(str, prefix)`<br>Checks to see if the string begins with `prefix`.                                                                                                           |
| ENDS_WITH             | `ENDS_WITH(str, suffix)`<br>Checks to see if the string ends with `suffix`.                                                                                                               |
| GET_CODEPOINTS        | `GET_CODEPOINTS(str)`<br>Returns an array of Unicode codepoints from string `str`.                                                                                                        |
| FROM_CODEPOINTS       | `FROM_CODEPOINTS(arr)`<br>Creates a heap allocated string from an array of Unicode codepoints.                                                                                            |
| COUNT_GLPYHS          | `COUNT_GLPYHS(str)`<br>Returns the number of user-visible glyphs in string `str`.                                                                                                         |
| HASH_CODE             | `HASH_CODE(str)`<br>Computes and returns a hash value for string `str`.                                                                                                                   |
| TRIM                  | `TRIM(str)`<br>Removes leading and trailing whitespace from string `str`.                                                                                                                 |
| MATCHES               | `MATCHES(str, pattern)`<br>Checks whether `str` matches the given regex pattern.                                                                                                          |
| REPLACE_FIRST         | `REPLACE_FIRST(str, pattern, replacement)`<br>Replaces the first occurrence of regex `pattern` in `str` with `replacement`.                                                               |
| REPLACE_ALL           | `REPLACE_ALL(str, pattern, replacement)`<br>Replaces all occurrences of regex `pattern` in `str` with `replacement`.                                                                      |
| SPLIT                 | `SPLIT(str, delimiter)`<br>Splits `str` into an heap allocated array using `delimiter`.                                                                                                   |
| JOIN                  | `JOIN(arr, delimiter)`<br>Joins array `arr` into a heap allocated string using `delimiter`.                                                                                               |
| STRCAT                | `STRCAT(s1, s2)`<br>Concatenates strings `s1` and `s2` and returns the heap allocated result.                                                                                             |

### \<system/string.asm>

These are the string functions defined for CPUSim64.

| Function     | Description                                                                                                                                                          |
| ------------ | -------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| freeStrArray | `freeStrArray(addArg)`<br>Frees the heap allocated array containing heap allocated strings.                                                                          |
| sprintf      | `sprintf(fmt, values...)`<br>Returns a heap allocated string with the `values` applied to the format string `fmt`. Format specifiers include: %s, %c, %d, %x and %f. |
| format       | `format(fmt, values...)`<br>Returns a heap allocated string with the `values` applied to the format string `fmt`. Format specifiers include: {}, {0}, {1}, etc. A field can have a spec, as in `{1:>8.2f}`: `[<>^][+ ][0][,][width][.precision][dfxXs]`. `<` aligns left, `>` right and `^` centers; `d`, `x` and `X` show an integer, `f` a floating point value and `s` a string. The precision is the number of decimals for `f` and the most characters shown for `s`.      |

### \<system/system.def>

These are the system macros defined for CPUSim64.

| Macro          | Description                                                                                                                                  |
| -------------- | -------------------------------------------------------------------------------------------------------------------------------------------- |
| TO_BOOLEAN     | `TO_BOOLEAN(x)`<br>Returns `TRUE` or `FALSE` depending on the truthiness of `x`. Truthiness is false for zero and true for non-zero.         |
| TO_NOT_BOOLEAN | `TO_NOT_BOOLEAN(x)`<br>Returns `TRUE` or `FALSE` depending on the not-truthiness of `x`. Truthiness is false for zero and true for non-zero. |
| COMPARE        | `COMPARE(x, op, y)`<br>Compares `x` to `y` using operator `op`. Returns TRUE or FALSE in r0.                                                 |
| COMPARE_RANGE  | `COMPARE_RANGE(low, op1, x, op2, high)`<br>Compares `x` to `low` and `high` using operators `op1` and `op2`. Returns TRUE or FALSE in r0.    |

### \<system/system.asm>

These are the system functions defined for CPUSim64.

| Function           | Description                                                                                                                                                                                                                             |
| ------------------ | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| memmove            | `memmove(dest, src, count)`<br>Moves `count` long words from `src` to `dest`. Handles overlapping memory.                                                                                                                               |
| memclear           | `memclear(dest, count)`<br>Sets the memory to `0` starting at address `dest` for `count` long words.                                                                                                                                    |
| sleep              | `sleep(ms)`<br>Puts the current thread to sleep for `ms` milliseconds.                                                                                                                                                                  |
| exit               | `exit(code)`<br>Terminates the program returning the `code` value to the operating system.                                                                                                                                              |
| system             | `system(cmd)`<br>Executes the shell command specified in the UTF-8 string `cmd`.                                                                                                                                                        |
| alloc              | `alloc(size)`<br>Allocates a heap block of `size` long words. Returns 0 on failure. Returned address must eventually be freed.                                                                                                          |
| realloc            | `realloc(addr, size)`<br>Reallocates heap block at `addr` to `size` long words. May return `addr` or a new address of a larger heap block. Returns 0 on failure.                                                                        |
| free               | `free(addr)`<br>Releases the heap allocated memory at the address `addr`.                                                                                                                                                               |
| freeElement        | `freeElement(addr, offset)`<br>Releases the heap allocated memory using the address in array element `a[offset]`.                                                                                                                       |
| args               | `args(index)`<br>Returns the command line argument specified by index. Name of the program is in index 0. Command line arguments start at index 1.                                                                                      |
| mutexLock          | `mutexLock(addr, timeout)`<br>Pauses the current thread until the mutex at `addr` can be acquired or until `timeout` is reached. Timeout is in milliseconds. Use -1 for no timeout. Returns `TRUE` if successful.                       |
| mutexLockElement   | `mutexLockElement(addr, offset, timeout)`<br>auses the current thread until the mutex at `addr[offset]` can be acquired or until `timeout` is reached. Timeout is in milliseconds. Use -1 for no timeout. Returns `TRUE` if successful. |
| mutexUnlock        | `mutexUnlock(addr)`<br>Unlocks the mutex at `addr`. Returns `TRUE` if successful.                                                                                                                                                       |
| mutexUnlockElement | `mutexUnlockElement(addr, offset)`<br>Unlocks the mutex at `addr[offset]`. Returns `TRUE` if successful.                                                                                                                                |
| miniumAllocSize    | `miniumAllocSize(size)`<br>Computes the minimum size of a heap allocated block that will be returned by `alloc` for the given `size`.                                                                                                   |

### \<system/thread.def>

These are the thread macros defined for CPUSim64.

| Macro                            | Description                                                                                                                                                                                                         |
| -------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| DEFINE_SPINLOCK                  | `DEFINE_SPINLOCK(name)`<br>Allocates a spinlock with the specified name in the global data area.                                                                                                                    |
| DEFINE_SHARED_SPINLOCK           | `DEFINE_SHARED_SPINLOCK(name)`<br>Allocates a spinlock in the shared memory area. Stores the address of the spinlock in the variable with the specified name in the global data area.                               |
| DEFINE_RECURSIVE_SPINLOCK        | `DEFINE_RECURSIVE_SPINLOCK(name)`<br>Allocates a recursive spinlock with the specified name in the global data area.                                                                                                |
| DEFINE_SHARED_RECURSIVE_SPINLOCK | `DEFINE_SHARED_RECURSIVE_SPINLOCK(name)`<br>Allocates a recursive spinlock in the shared memory area. Stores the address of the recursive spinlock in the variable with the specified name in the global data area. |
| DEFINE_MUTEX                     | `DEFINE_MUTEX(name)`<br>Allocates a mutex with the specified name in the global data area.                                                                                                                          |
| DEFINE_SHARED_MUTEX              | `DEFINE_SHARED_MUTEX(name)`<br>Allocates a mutex in the shared memory area. Stores the address of the mutex in the variable with the specified name in the global data area.                                        |
| CREATE_THREAD                    | `CREATE_THREAD(entryPoint, data)`<br>Creates a thread that runs the code at `entryPoint` and passed the address of a data block at `data`. Returns thread PID of the new thread in R0 or -1 on error.               |
| JOIN_THREAD                      | `JOIN_THREAD(threadPID)`<br>Pauses the execution of the current thread until the thread with PID `threadPID` terminates.                                                                                            |
| WAKE_THREAD                      | `WAKE_THREAD(threadPID)`<br>Wakes the thread with PID `threadPID`.                                                                                                                                                  |

### \<system/thread.asm>

These are the thread functions defined for CPUSim64.

| Function                    | Description                                                                                                                  |
| --------------------------- | ---------------------------------------------------------------------------------------------------------------------------- |
| initializeSpinLock          | `initializeSpinLock(addr)`<br>Initializes the spinlock at address `addr`.                                                    |
| acquireSpinLock             | `acquireSpinLock(addr)`<br>Pauses the current thread until it can acquire the spinlock at address `addr`.                    |
| releaseSpinLock             | `releaseSpinLock(addr)`<br>Release the spinlock at address `addr`.                                                           |
| initializeRecursiveSpinLock | `initializeRecursiveSpinLock(addr)`<br>Initializes the recursive spinlock at address `addr`.                                 |
| acquireRecursiveSpinLock    | `acquireRecursiveSpinLock(addr)`<br>Pauses the current thread until it can acquire the recursive spinlock at address `addr`. |
| releaseRecursiveSpinLock    | `releaseRecursiveSpinLock(addr)`<br>Release the recursive spinlock at address `addr`.                                        |
| initializeMutex             | `initializeMutex(addr)`                                                                                                      |
| acquireMutex                | `acquireMutex(addr)`<br>Pauses the current thread until it can acquire the mutex at address `addr`.                          |
| releaseMutex                | `releaseMutex(addr)`<br>Release the mutex at address `addr`.                                                                 |
| freeMutex                   | `freeMutex(addr)`                                                                                                            |
| get_and_increment           | `get_and_increment(addr)`<br>Atomically increments the value at `addr`. Returns the new value.                               |
| get_and_decrement           | `get_and_decrement(addr)`<br>Atomically decrements the value at `addr`. Returns the new value.                               |

<footer>

<div id="footer-links"></div>

<!--#include virtual="footer_links.html" -->
<!--#include virtual="social_links.html" -->
<!--#include virtual="donate_links.html" -->

©2022-2026 [Richard Lesh](http://www.lesh.cloud/). All rights reserved.

</footer>