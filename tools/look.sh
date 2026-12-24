#!/bin/sh
# look.sh : pictures of a real player climbing, swinging and sliding on ropes, with the pack's Create Aeronautics. Out: build/look-client/screenshots.
cd "$(dirname "$0")/.." || exit 1
G="${GRADLE:-./gw} -Paero"
rm -rf build/look-server/world build/look-client/screenshots
mkdir -p build/look-server build/look-client
echo eula=true > build/look-server/eula.txt
printf 'online-mode=false\nserver-port=25596\nlevel-type=minecraft\\:flat\nspawn-protection=0\nview-distance=6\nspawn-monsters=false\nspawn-animals=false\ngenerate-structures=false\n' > build/look-server/server.properties
printf 'onboardAccessibility:false\nskipMultiplayerWarning:true\ntutorialStep:none\nmaxFps:30\nsoundCategory_master:0.0\n' > build/look-client/options.txt
mkdir -p build/look-client/config; printf 'backend = "flywheel:off"\n' > build/look-client/config/flywheel-client.toml   # software graphics leave out cranks and axles
$G gametestClasses prepareLookServerRun prepareLookClientRun --console=plain -q || exit 1
$G runLookServer --console=plain > build/look-server.log 2>&1 &
S=$!
i=0; until grep -q 'Done (' build/look-server.log; do sleep 1; i=$((i+1)); [ $i -gt 90 ] && { echo "server did not start"; kill $S; exit 1; }; done
X=""; [ -z "$DISPLAY" ] && [ "$(uname)" = Linux ] && X="xvfb-run -a -s '-screen 0 1280x720x24'"
eval "$X timeout ${LOOK_TIMEOUT:-240} $G runLookClient --console=plain" > build/look-client.log 2>&1 &
C=$!
while kill -0 $S 2>/dev/null; do   # a client that never came up would leave the server waiting
  grep -q 'Crash Report UUID\|crash report has been saved' build/look-client.log build/look-server.log && { echo "crashed: build/look-client.log, build/look-server.log"; pkill -P $C; kill $S $C; exit 1; }
  sleep 1
done; sleep 2; kill $C 2>/dev/null
grep -h '\[hang\]' build/look-server.log; ls build/look-client/screenshots
