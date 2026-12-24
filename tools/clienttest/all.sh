#!/bin/bash
export PATH=/tmp/jdk/jdk-25.0.1+8/bin:$PATH
cd /home/user/ai-speler && java Build.java 2>&1 | grep -E "error|controles|Exception" -A3 | head -20
"$(dirname "$0")"/build.sh || exit 1
rm -rf /tmp/mc/run/aispeler /tmp/mc/run/screenshots /tmp/mc/run/saves
timeout ${T:-1500} "$(dirname "$0")"/run.sh > /tmp/ct/run.log 2>&1
echo EXIT $?
grep -E "CLIENTTEST (OK|FOUT)|\[AI\]" /tmp/ct/run.log | sed 's/.*\[CHAT\] //' | tail -${N:-40}
