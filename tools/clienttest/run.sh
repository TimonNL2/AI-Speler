#!/bin/bash
export PATH=/tmp/jdk/jdk-25.0.1+8/bin:$PATH
R=/tmp/mc
CP=$(ls $R/fabric/fabric-loader-*.jar $R/fabric/asm*.jar $R/fabric/sponge-mixin*.jar | tr '\n' ':')$(cat $R/classpath.txt)
cd $R/${RUN:-run}
echo "eula=true" > $R/${RUN:-run}/eula.txt
export LIBGL_ALWAYS_SOFTWARE=1 GALLIUM_DRIVER=llvmpipe MESA_GL_VERSION_OVERRIDE=4.5 MESA_GLSL_VERSION_OVERRIDE=450
exec xvfb-run -a -s "-screen 0 1280x720x24 +extension GLX +render -noreset" java -Xmx3G -Daispeler.minuten=${MIN:-25} -Daispeler.smeltertest=${SMT:-false} -Daispeler.shots=${SHOTS:-0} -Daispeler.server=${SERVER:-false} -Daispeler.lag=${LAG:-0} -Daispeler.test=${TESTS:-} -Dfabric.client.gametest -Dfabric.client.gametest.disableJoinScreen=true \
  -Djava.library.path=$R/natives -Dorg.lwjgl.system.SharedLibraryExtractPath=$R/natives \
  -cp "$CP" net.fabricmc.loader.impl.launch.knot.KnotClient \
  --gameDir $R/${RUN:-run} --assetsDir $R/assets --assetIndex 34 --version 26.3 --accessToken 0 --username Tester --uuid 00000000-0000-0000-0000-000000000001 --userType legacy
