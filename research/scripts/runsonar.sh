#!/system/bin/sh
# usage: runsonar.sh NAME SECS DELAY   -> /data/local/tmp/NAME.pcm and /data/local/tmp/NAME.log
NAME=$1; SECS=$2; DELAY=$3
LOG=/data/local/tmp/$NAME.log
{
  echo "launch $(date +%T) secs=$SECS delay=$DELAY"
  cmd audio set-volume 3 12 >/dev/null; echo "volume: $(cmd audio get-stream-volume 3)"
  CLASSPATH=/data/local/tmp/sonarrec2.dex app_process / SonarRec2 $SECS 0.7 6 2048 $DELAY /data/local/tmp/$NAME.pcm 2>&1 | tail -3
  cmd audio set-volume 3 4 >/dev/null; echo "restored: $(cmd audio get-stream-volume 3)"
  echo "done $(date +%T)"
} > $LOG 2>&1
