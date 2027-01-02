@echo off
cd ..\..\BIN
@echo on
java -Xdebug -Xrunjdwp:transport=dt_socket,address=1044,server=y,suspend=y -XX:MaxRAM=20g -XX:MaxRAMPercentage=15.0 -Djava.security.manager=allow "-Dorg.freeplane.userfpdir=%appdata%\Freeplane" -jar freeplanelauncher.jar %*
