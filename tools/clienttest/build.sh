#!/bin/bash
set -e
export PATH=/tmp/jdk/jdk-25.0.1+8/bin:$PATH
A=/home/user/ai-speler; V=$(grep -o 'VERSION="[^"]*' $A/Build.java | cut -d'"' -f2)
rm -rf /tmp/ct/classes; mkdir -p /tmp/ct/classes
CP=$(ls $A/.cache/*.jar | tr '\n' ':'):/tmp/mc/fabric/fabric-client-gametest-api-v1-6.0.17+131f8d475d.jar:$A/build/AiSpeler-$V-mc26.3.jar:$(cat /tmp/mc/classpath.txt)
javac -proc:none --release 25 -nowarn -d /tmp/ct/classes -cp "$CP" $(find $A/src/clienttest/java -name '*.java') 2>&1 | grep -v "^Picked\|_JAVA\|^Note" || true
cp $A/src/clienttest/resources/* /tmp/ct/classes/
rm -f /tmp/ct/clienttest.jar; (cd /tmp/ct/classes && zip -qr ../clienttest.jar .)
rm -rf /tmp/mc/run/mods; mkdir -p /tmp/mc/run/mods
cp /tmp/ct/clienttest.jar $A/build/AiSpeler-$V-mc26.3.jar /tmp/mc/fabric/fabric-api-0.170.0+26.3.jar /tmp/mc/fabric/fabric-client-gametest-api-v1-6.0.17+131f8d475d.jar /tmp/mc/run/mods/
echo built $V
