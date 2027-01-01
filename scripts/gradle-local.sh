#!/usr/bin/env bash
set -euo pipefail

project_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
workspace_dir="$(cd "$project_dir/.." && pwd)"
local_dir="$workspace_dir/.local"

mkdir -p "$local_dir/tmp" "$local_dir/gradle-user-home"
export GRADLE_USER_HOME="$local_dir/gradle-user-home"
export TMPDIR="$local_dir/tmp"
export JAVA_TOOL_OPTIONS="${JAVA_TOOL_OPTIONS:+$JAVA_TOOL_OPTIONS }-Djava.io.tmpdir=$TMPDIR"

gradle_options=(--project-cache-dir "$local_dir/gradle-project-cache")
if [[ "${PARAGLIDER_JDK26:-0}" == 1 ]]; then
    gradle_options+=(-I "$project_dir/scripts/gradle-jdk26.gradle")
fi

exec "$project_dir/gradlew" -p "$project_dir" "${gradle_options[@]}" "$@"
