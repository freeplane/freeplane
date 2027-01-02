@echo off
cd ..\..\BIN
@echo on
"%JAVA_HOME%\bin\java" -Djava.security.manager=allow -Xdebug -Xrunjdwp:transport=dt_socket,address=1044,server=y,suspend=y -XX:MaxRAM=20g -XX:MaxRAMPercentage=15.0 "-Dorg.freeplane.userfpdir=%appdata%\Freeplane" -jar freeplanelauncher.jar %*
