#!/bin/bash
# usage: livemon.sh NAME [WINDOW_S=20] [EVERY_S=10]  -- live readout from a streaming sonar run on the phone
NAME=$1; W=${2:-20}; EVERY=${3:-10}
ADB="$HOME/tools/platform-tools/adb -s ${PHONE:-192.168.1.100:40383}"
D=$(dirname "$0"); TMP=${CLAUDE_JOB_DIR:-/tmp}/tmp; mkdir -p "$TMP"
BYTES=$((W*48000*2))
while true; do
  if $ADB shell "grep -q '^done' /data/local/tmp/$NAME.log" 2>/dev/null; then echo "$(date +%T) run finished"; $ADB shell "cat /data/local/tmp/$NAME.log"; break; fi
  SZ=$($ADB shell "stat -c %s /data/local/tmp/$NAME.pcm 2>/dev/null" | tr -d '\r')
  if [ -n "$SZ" ] && [ "$SZ" -ge "$BYTES" ]; then
    $ADB exec-out "tail -c $BYTES /data/local/tmp/$NAME.pcm" > "$TMP/live.pcm"
    S=$($HOME/tools/jdk/bin/java -Dbmin=${BMIN:-15} -Dbmax=${BMAX:-80} -Dmincm=${MINCM:-30} -cp "$D/host" Range2 "$TMP/live.pcm" 2048 0 $W ${MAXCM:-200} | grep SUMMARY)
    echo "$(date +%T) t=$((SZ/96000))s  $S"
  else echo "$(date +%T) waiting for data (${SZ:-0} bytes)"; fi
  sleep $EVERY
done
