#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
out=$(mktemp -d)
trap 'rm -rf "$out"' EXIT
base=../Android/app/src
for board in s3 wroom; do
    dest="$out/$board"
    mkdir -p "$dest"
    java -m jdk.compiler/com.sun.tools.javac.Main -d "$dest" "$base/$board/java/in/techgium/drive/Board.java" "$base"/main/java/in/techgium/drive/{BoardLink,V2V,Protocol,DriveSession,SteeringGesture,Reading,SamplePage,Trend}.java java/*.java
    java -ea -cp "$dest" in.techgium.drive.ControlTest "$dest/commands"
    java -ea -cp "$dest" in.techgium.drive.SteeringTest
    java -ea -cp "$dest" in.techgium.drive.PairTest
    java -ea -cp "$dest" in.techgium.drive.ReadingTest
    opts=()
    if [ "$board" = wroom ];then opts=(-DTEST_WROOM); fi
    for test in vehicle line_tests; do
        g++ "${opts[@]}" -std=c++17 -Wall -Wextra -Werror -Istubs/uno -Istubs/s3 "$test.cpp" -lcrypto -o "$dest/$test"
    done
    "$dest/vehicle" "$dest/commands" "$dest/report"
    "$dest/line_tests"
    java -ea -Dwroom="$([ "$board" = wroom ] && echo true || echo false)" -cp "$dest" in.techgium.drive.ControlTest "$dest/commands" "$dest/report"
done
java -ea -cp "$out/s3" in.techgium.drive.ProfileTest s3 "$out/s3/report" "$out/wroom/report"
java -ea -cp "$out/wroom" in.techgium.drive.ProfileTest wroom "$out/wroom/report" "$out/s3/report"
python3 queue_test.py
