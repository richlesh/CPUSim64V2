///////////////////////////////////////////////////////////////////////////////
// Palindrome.asm
//
// Computes a palindromic number using the "reverse and add" process.
//
// Starting from a non-negative integer supplied on the command line, the
// program repeatedly adds the number to its digit-reversal until the result
// reads the same forwards and backwards (a numeric palindrome).
//
// For example, starting from 57:
//     57 + 75 = 132
//     132 + 231 = 363      <- a palindrome
//
// Usage:
//   run.sh Palindrome <number>
//
// Example:
//   > run.sh Palindrome 57
//   Palindrome: 363 in 2 steps
//
// Note: This uses 64-bit integer arithmetic. Very large starting values, or
// slow-converging sequences (e.g. the suspected Lychrel number 196), may
// overflow or exceed the step limit.
//
// Author:   Richard Lesh
// Original: 2026/12/04
///////////////////////////////////////////////////////////////////////////////

#include <system/io.asm>
#include <system/string.def>
#include <system/system.def>

    #global gSteps: .dci 0       // Iteration count, shared with main().

    #call   main()
    #call   exit(r0)                 // Exit to OS, returning main's result code

///////////////////////////////////////////////////////////////////////////////
// main()
//
// Parses the command-line number, verifies it is non-negative, computes the
// palindrome, and prints the result together with the step count.
//
// Returns: 0 on success, 1 on a usage or validation error.
///////////////////////////////////////////////////////////////////////////////
#def_func   main()
    #var    argc, number
    int     iARGC
    #if_cond    r0 != 2
        #call   putline("Usage: Palindrome <number>")
        #return 1
    #end_cond
    #call   args(1)             // Address of the first command-line argument
    #macro  PARSE_INT(r0)       // r0 <- integer value of that argument
    move    number, r0
    #if_cond    number < 0
        #call   putline("Number must be non-negative")
        #return 1
    #end_cond
    #call   reverse_and_add(number)     // r0 <- the resulting palindrome
    load    r1, gSteps                  // r1 <- iteration count
    #call   printf("Palindrome: %d in %d steps\n", r0, r1)
    #return 0
#end_func

///////////////////////////////////////////////////////////////////////////////
// reverse_and_add(number)
//
// Repeatedly adds a number to its digit-reversal until the result is a
// palindrome, recording the iteration count in the global gSteps.
//
// Arguments:
//   number  The starting non-negative integer.
//
// Returns: the resulting palindrome in r0, or -1 if the step limit is hit.
///////////////////////////////////////////////////////////////////////////////
#def_func   reverse_and_add(number)
    #var    n, rev, steps, maxSteps
    load    n, number
    move    maxSteps, 1000      // Safety limit against non-terminating inputs.
    clear   steps
    store   steps, gSteps

    #while  steps < maxSteps
        #call   reverse_digits(n)       // r0 <- digit-reversal of n
        move    rev, r0
        #if_cond    n, eq, rev          // Palindrome when n == reverse(n).
            #return n
        #end_cond
        #call   printf("n: %d  rev: %d\n", n, rev)
        add     n, n, rev               // n <- n + reverse(n)
        #if_cond_sr  o
            #call   putline("Integer overflow!")
            #return -1
        #end_cond
        add     steps, 1
        store   steps, gSteps
    #end_while

    #call   putline("Too many steps; possible Lychrel number")
    #return -1
#end_func

///////////////////////////////////////////////////////////////////////////////
// reverse_digits(n)
//
// Computes the digit-reversal of a non-negative integer (e.g. 123 -> 321)
// by repeatedly extracting the low decimal digit with div/mod by 10.
//
// Arguments:
//   n  The integer to reverse.
//
// Returns: the reversed integer in r0.
///////////////////////////////////////////////////////////////////////////////
#def_func   reverse_digits(n)
    #var    temp, rev, quotient, digit, ten
    load    temp, n
    move    ten, 10
    clear   rev
    #while  temp > 0
        div     quotient, digit, temp, ten   // quotient <- temp/10; digit <- temp%10
        mult    rev, rev, ten                // rev    <- rev * 10
        add     rev, rev, digit              // rev    <- rev + digit
        move    temp, quotient
    #end_while
    #return rev
#end_func

    stop
    stop