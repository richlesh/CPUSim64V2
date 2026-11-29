#!/usr/bin/env bash
###############################################################################
# runprojects.sh - compile and run the example programs of a compiler plug-in
#
# Usage: compilers/runprojects.sh COMPILER      (e.g. C11, C++14, Rust, VBNET, MMIX)
#
# Runs in compilers/COMPILER/projects.  For each program, RUN compiles the
# source with COMPILER (and with the compiler named by translate_to in its
# config.properties, if any), assembles it with bin/assemble.sh and runs it
# with bin/run.sh.  Compiler and assembler messages go to stderr, so a
# redirection of RUN captures only the program's output.
###############################################################################

COMPILER=$1

ROOT="$(cd "$(dirname "$(realpath "${BASH_SOURCE[0]}")")/.." && pwd)"
BIN="$ROOT/bin"
COMPILERS="$ROOT/compilers"
NATIVE="$BIN/cpusim64_native"

if [[ -z "$COMPILER" || ! -f "$COMPILERS/$COMPILER/config.properties" ]]; then
	echo "Usage: $(basename "$0") COMPILER   (a folder of $COMPILERS with a config.properties)" >&2
	exit 2
fi

# prop DIR KEY [DEFAULT] : value of KEY in DIR/config.properties ("key: value" or "key=value")
prop() {
	local v
	v="$(sed -n -E "s/^[[:space:]]*$2[[:space:]]*[:=][[:space:]]*(.*[^[:space:]])[[:space:]]*\$/\\1/p" \
		"$1/config.properties" | head -1)"
	printf '%s\n' "${v:-$3}"
}

# exts DIR : the plug-in's source file extensions, one per line
exts() {
	prop "$1" file_extensions | tr ', ' '\n\n' | sed -e 's/^\.//' -e '/^$/d'
}

# run_compiler DIR FILE [ARGS...] : compiles FILE with DIR's compiler, assembling the
# compiler first when its object file is missing or older than any .asm or .def file of DIR
run_compiler() {
	local dir="$1" file="$2" src obj f stale=false res
	shift 2
	src="$(prop "$dir" compiler_source)"
	src="${src%.asm}"
	obj="$dir/obj/$src.o64"
	if [[ ! -f "$obj" ]]; then
		stale=true
	else
		for f in "$dir"/*.asm "$dir"/*.def; do
			[[ -e "$f" && "$f" -nt "$obj" ]] && { stale=true; break; }
		done
	fi
	if [[ "$stale" == "true" ]]; then
		echo "Assembling the $(basename "$dir") compiler" >&2
		rm -f "$obj"
		"$BIN/assemble.sh" "$dir/$src" < /dev/null >&2
		[[ -f "$obj" ]] || { echo "Assembly of $dir/$src.asm failed" >&2; return 1; }
	fi
	"$NATIVE" "$obj" --verbose --mem="$(prop "$dir" compiler_mem 16M)" \
		--stack="$(prop "$dir" compiler_stack 256K)" "$file" "$@" < /dev/null > "$TMP/compile.log" 2>&1
	res="$(sed -n -E 's/^Result: (-?[0-9]+)$/\1/p' "$TMP/compile.log" | tail -1)"
	if [[ "$res" != "0" ]]; then
		sed -e '1,/^Read [0-9]* words from /d' -e '/^Result: /,$d' "$TMP/compile.log" >&2
		echo "$(basename "$dir") compilation of $file failed" >&2
		return 1
	fi
}

# compile_prog BASE : compiles BASE.<ext> to BASE.asm with COMPILER and its translate_to
# compiler.  A comment line "Options: ..." near the top of the source (the IDE's
# Options field, e.g. "% Options: lib/std.mms" in the MMIX projects) gives more
# compiler arguments, such as the library files the program needs.
compile_prog() {
	local base="$1" dir="$COMPILERS/$COMPILER" src="" e target text opts
	for e in $(exts "$dir"); do
		[[ -f "$base.$e" ]] && { src="$base.$e"; break; }
	done
	[[ -n "$src" ]] || { echo "$base: no $COMPILER source file" >&2; return 1; }
	opts="$(head -20 "$src" | sed -n -E 's/^[[:space:]]*[^[:alnum:][:space:]]+[[:space:]]*Options:(.*)$/\1/p' | head -1)"
	rm -f "$base.asm" "$base".gen.*        # never run the result of an earlier compile
	run_compiler "$dir" "$src" $opts || return 1
	target="$(prop "$dir" translate_to)"
	if [[ -n "$target" ]]; then
		text="$(exts "$COMPILERS/$target" | head -1)"
		run_compiler "$COMPILERS/$target" "$base.gen.$text" || return 1
		mv -f "$base.gen.asm" "$base.asm"
	fi
	[[ -f "$base.asm" ]] || { echo "$base: the compiler did not write $base.asm" >&2; return 1; }
}

# RUN BASE [ARGS...] : compiles, assembles and runs program BASE with ARGS
RUN() {
	local base="$1"; shift
	compile_prog "$base" || return 1
	"$BIN/assemble.sh" "$base" < /dev/null >&2 || return 1
	"$BIN/run.sh" "$base" "$@"
}

TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT

pushd "$COMPILERS/$COMPILER/projects" > /dev/null || exit 1

echo Base64.asm
RUN Base64 e data/Lincoln.txt Base64.cipher > /dev/null
RUN Base64 d Base64.cipher Base64.out > /dev/null

echo BBP_hex_digits.asm
RUN BBP_hex_digits 100000 > BBP_hex_digits.out

echo BBP_hex_digits_threaded.asm
RUN BBP_hex_digits_threaded 1000 > BBP_hex_digits_threaded.out

echo BubbleSort.asm
RUN BubbleSort > BubbleSort.out

echo BubbleSortFloat.asm
RUN BubbleSortFloat > BubbleSortFloat.out

echo Caesar.asm
RUN Caesar 13 data/Lincoln.txt Caesar.cipher > /dev/null
RUN Caesar -13 Caesar.cipher Caesar.out > /dev/null

echo CAS_printf_stress.asm
RUN CAS_printf_stress > CAS_printf_stress.out

echo Congruent.asm
RUN Congruent 180 > Congruent.out

echo Cubic.asm
RUN Cubic 1 -1 -2 2 > Cubic.out
RUN Cubic 1 -2 2 -1 >> Cubic.out

echo Fibonacci.asm
RUN Fibonacci > Fibonacci.out

echo Hailstone.asm
RUN Hailstone > Hailstone.out

echo Hailstone2.asm
RUN Hailstone2 10000 > Hailstone2.out

echo Hailstone3.asm
RUN Hailstone3 10000 > Hailstone3.out

echo Hailstone4.asm
RUN Hailstone4 10000000 > Hailstone4.out

echo Hailstone5.asm
RUN Hailstone5 10000000 > Hailstone5.out

echo hashcode.asm
RUN hashcode data/Lincoln.txt > hashcode.out

echo hashcode2.asm
RUN hashcode2 data/Lincoln.txt > hashcode2.out

echo holy_grail.asm
echo "Rich\ngrail\n800\n" | RUN holy_grail  > holy_grail.out
echo "Rich\ngrail\nEuropean or African\n" | RUN holy_grail  >> holy_grail.out

echo InsertSorted.asm
RUN InsertSorted > InsertSorted.out

x=-0.748127681290498
y=0.09408613781852182
radius=1e-6
escape_limit=10000
image_size=128

echo mandelbrot.asm
RUN mandelbrot $x $y $radius $escape_limit $image_size mandelbrot > /dev/null

echo mandelbrot_binary.asm
RUN mandelbrot_binary $x $y $radius $escape_limit $image_size mandelbrot_binary > /dev/null

echo mandelbrot_histogram.asm
RUN mandelbrot_histogram $x $y $radius $escape_limit $image_size mandelbrot_histogram > /dev/null

echo mandelbrot_histogram_balanced.asm
RUN mandelbrot_histogram_balanced $x $y $radius $escape_limit $image_size mandelbrot_histogram_balanced > /dev/null

echo md5.asm
RUN md5 data/Lincoln.txt > md5.out

echo Pi.asm
RUN Pi 11 > Pi.out

echo PI_spigot.asm
RUN PI_spigot 1000 > PI_spigot.out

echo progress_bar.asm
RUN progress_bar > progress_bar.out

echo progress_bar2.asm
RUN progress_bar2 > progress_bar2.out

echo Quadratic.asm
RUN Quadratic 1 -1 -2 > Quadratic.out
RUN Quadratic 1 -2 2 >> Quadratic.out

echo QuickSort.asm
RUN QuickSort > QuickSort.out

echo QuickSortFloat.asm
RUN QuickSortFloat > QuickSortFloat.out

echo rainbow.asm
RUN rainbow > rainbow.out

echo Renard.asm
RUN Renard 20 > Renard.out

echo Renard2.asm
RUN Renard2 20 > Renard2.out

echo rot13.asm
RUN rot13 data/Lincoln.txt rot13.cipher > /dev/null
RUN rot13 rot13.cipher rot13.out > /dev/null

echo Spinner.asm
RUN Spinner > Spinner.out

echo Tower_of_Hanoi.asm
RUN Tower_of_Hanoi 10 > Tower_of_Hanoi.out

echo Unicode.asm
RUN Unicode > Unicode.out

echo Vigenere.asm
RUN Vigenere password data/Lincoln.txt Vigenere.cipher > /dev/null
RUN Vigenere -password Vigenere.cipher Vigenere.out > /dev/null

echo working_bar.asm
RUN working_bar > working_bar.out

echo Vigenere.asm
RUN XORCipher password data/Lincoln.txt XORCipher.cipher > /dev/null
RUN XORCipher password XORCipher.cipher XORCipher.out > /dev/null

mkdir output
mv *.out output
mv *.cipher output
mv *.pgm output

popd > /dev/null

exit
