#!/usr/bin/env bash
set -euo pipefail

project_dir="$(cd "$(dirname "$0")/.." && pwd)"
classes_dir="$(mktemp -d "${TMPDIR:-/tmp}/timedtap-tests.XXXXXX")"
trap 'rm -rf "$classes_dir"' EXIT

javac -d "$classes_dir" \
  "$project_dir/app/src/main/java/com/yishuizhe/timedtap/ScheduleCalculator.java" \
  "$project_dir/app/src/main/java/com/yishuizhe/timedtap/NotificationEvent.java" \
  "$project_dir/app/src/main/java/com/yishuizhe/timedtap/HomeForegroundPolicy.java" \
  "$project_dir/tools/ScheduleCalculatorTest.java" \
  "$project_dir/tools/ScheduleCalculatorSelfTest.java" \
  "$project_dir/tools/NotificationEventSelfTest.java" \
  "$project_dir/tools/HomeForegroundPolicySelfTest.java"

java -cp "$classes_dir" com.yishuizhe.timedtap.ScheduleCalculatorTest
java -cp "$classes_dir" com.yishuizhe.timedtap.ScheduleCalculatorSelfTest
java -cp "$classes_dir" com.yishuizhe.timedtap.NotificationEventSelfTest
java -cp "$classes_dir" com.yishuizhe.timedtap.HomeForegroundPolicySelfTest
echo "All self-tests passed"
