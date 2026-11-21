#!/bin/sh
set -eu
cd "$(dirname "$0")"
mkdir -p out
find src -name '*.java' -print > out/sources.list
javac -d out @out/sources.list
exec java -cp out com.example.property.Main "$@"
