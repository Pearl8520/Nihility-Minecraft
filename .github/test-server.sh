#!/usr/bin/env bash
# Starts a Paper server with the plugin and a fake Nihility, and checks that they can talk to each other.
#   test-server.sh find        prints the newest Minecraft version, the Java version it needs and the download link
#   test-server.sh run <url>   runs the test with that Paper download
set -euo pipefail

API=https://fill.papermc.io/v3/projects/paper

fetch() {
  curl -fsSL --retry 3 -A 'compatibility-test/1.0' "$@"
}

find_newest() {
  local version
  version=$(fetch "$API" | jq -r '[.versions[][] | select(test("^[0-9.]+$"))] | max_by(split(".") | map(tonumber))')
  echo "version=$version"
  echo "java=$(fetch "$API/versions/$version" | jq -r .version.java.version.minimum)"
  echo "url=$(fetch "$API/versions/$version/builds/latest" | jq -r '.downloads["server:default"].url')"
}

wait_for() {
  for _ in $(seq "$3"); do
    if grep -qF "$1" "$2"; then
      echo "OK: $1"
      return
    fi
    sleep 1
  done
  echo "MISSING: $1"
  cat server.log
  exit 1
}

run_test() {
  local root work
  root=$(cd "$(dirname "$0")/.." && pwd)
  work=$(mktemp -d)
  cd "$work"

  mkdir -p plugins/Nihility
  cp "$root"/target/Nihility-*.jar plugins/
  echo "code: 'test'" > plugins/Nihility/config.yml
  echo 'eula=true' > eula.txt
  printf 'server-ip=127.0.0.1\nserver-port=25599\nlevel-type=minecraft\\:flat\n' > server.properties
  fetch -o paper.jar "$1"
  touch events.log server.log

  python3 "$root/.github/fake-nihility.py" events.log &
  fake=$!
  mkfifo console
  java -Xmx2G -Dnihility.url=http://127.0.0.1:18080 -jar paper.jar --nogui < console > server.log 2>&1 &
  server=$!
  trap 'kill $fake $server 2> /dev/null || true' EXIT
  exec 3> console

  wait_for 'Done (' server.log 300
  wait_for 'Connected to Nihility.' server.log 30
  wait_for '[Discord] Tester: hello' server.log 30
  wait_for '"type":"start"' events.log 30
  echo stop >&3
  wait_for '"type":"stop"' events.log 60
  wait "$server"

  if grep -E 'at app\.nihility|Could not (load|pass event).*Nihility|Error occurred.*Nihility' server.log; then
    cat server.log
    exit 1
  fi

  # Methods that were removed from Minecraft's API only fail once they're used, so check all of them by compiling.
  javac -nowarn -proc:none -d classes -cp "$(find libraries versions -name '*.jar' | paste -sd:)" "$root"/src/main/java/app/nihility/minecraft/*.java
  echo 'The plugin works on this version.'
}

case "${1:-}" in
  find) find_newest ;;
  run) run_test "$2" ;;
  *) sed -n '2,4p' "$0"; exit 1 ;;
esac
