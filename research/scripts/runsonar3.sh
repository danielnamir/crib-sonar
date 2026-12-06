#!/system/bin/sh
# usage: runsonar3.sh NAME SECS DELAY [VOLUME] [AMP]  -> /data/local/tmp/NAME.pcm (streamed), /data/local/tmp/NAME.log
NAME=$1; SECS=$2; DELAY=$3; VOL=${4:-12}; AMP=${5:-0.7}
LOG=/data/local/tmp/$NAME.log; rm -f /data/local/tmp/sonar.stop
{
  echo "launch $(date +%T) secs=$SECS delay=$DELAY vol=$VOL amp=$AMP"
  OLD=$(cmd audio get-stream-volume 3 | sed 's/.*-> //'); echo "previous volume $OLD"
  cmd audio set-volume 3 $VOL >/dev/null; echo "volume: $(cmd audio get-stream-volume 3)"
  CLASSPATH=/data/local/tmp/sonarrec3.dex app_process / SonarRec3 $SECS $AMP 6 2048 $DELAY /data/local/tmp/$NAME.pcm 2>&1 | tail -4
  cmd audio set-volume 3 $OLD >/dev/null; echo "restored: $(cmd audio get-stream-volume 3)"
  echo "done $(date +%T)"
} > $LOG 2>&1
