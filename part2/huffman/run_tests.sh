#!/usr/bin/env bash
set -e

if [ -z "$1" ]; then
    echo "Usage: ./run_tests.sh <path_to_file>"
    exit 1
fi

INPUT="$1"
DIR="$(dirname "$INPUT")"
NAME="$(basename "$INPUT")"

for n in 1 2 3 4 5; do
    echo "=== n=$n ($NAME) ==="
    java -cp ./src -Xmx4g Huffman c "$INPUT" "$n"
    java -cp ./src -Xmx4g Huffman d "$DIR/23011929.$n.$NAME.hc"
    cmp "$INPUT" "$DIR/extracted.23011929.$n.$NAME" && echo "n=$n: EXACT MATCH"
done