#!/bin/bash
# usage: dashloop.sh NAME  -- incrementally mirrors /data/local/tmp/NAME.pcm and updates dash/live.json
NAME=$1; D=$(cd "$(dirname "$0")" && pwd); ADB="$HOME/tools/platform-tools/adb -s ${PHONE:-192.168.1.100:40383}"
LOCAL="$D/${NAME}_mirror.pcm"; : > "$LOCAL"; BS=96000; OFF=0; FIN=0
while true; do
  SZ=$($ADB shell "stat -c %s /data/local/tmp/$NAME.pcm 2>/dev/null" | tr -d '\r'); SZ=${SZ:-0}
  N=$(( (SZ - OFF) / BS ))
  if [ "$N" -gt 0 ]; then $ADB exec-out "dd if=/data/local/tmp/$NAME.pcm bs=$BS skip=$((OFF/BS)) count=$N 2>/dev/null" >> "$LOCAL"; OFF=$(stat -c %s "$LOCAL"); OFF=$((OFF/BS*BS)); truncate -s $OFF "$LOCAL"; fi
  ST=running; $ADB shell "grep -q '^done' /data/local/tmp/$NAME.log" 2>/dev/null && ST=finished
  $HOME/tools/jdk/bin/java -cp "$D/host" LiveBreath "$LOCAL" "$D/dash/live.json" 30 $ST 2>>"$D/dash/err.log"
  [ "$ST" = finished ] && { FIN=$((FIN+1)); [ $FIN -ge 2 ] && break; }
  sleep 2
done
