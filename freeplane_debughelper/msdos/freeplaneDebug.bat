@echo off
cd ..\..\freeplane_framework\build
set freeplanedir=%cd%\
set xargs=init.xargs
set defines= "-Dorg.freeplane.param1=%~1" "-Dorg.freeplane.param2=%~2" "-Dorg.freeplane.param3=%~3" "-Dorg.freeplane.param4=%~4" "-Dorg.freeplane.param4=%~5" "-Dorg.freeplane.param4=%~6" "-Dorg.freeplane.param4=%~7" "-Dorg.freeplane.param4=%~8" "-Dorg.freeplane.userfpdir=%appdata%\Freeplane"
set resdir="-Dorg.freeplane.globalresourcedir=%freeplanedir%resources/"
setlocal
set "fontAccess="
for /f "tokens=1,3" %%A in ('java -XshowSettings:properties -version 2^>^&1') do (
    if "%%A"=="java.specification.version" if not "%%B"=="1.8" set "fontAccess=--add-opens=java.desktop/sun.font=ALL-UNNAMED"
)
@echo on
java %fontAccess% -Xdebug -Xrunjdwp:transport=dt_socket,address=1044,server=y,suspend=y -XX:MaxRAM=20g -XX:MaxRAMPercentage=15.0 "-Dorg.knopflerfish.framework.bundlestorage=memory" "-Dorg.knopflerfish.gosg.jars=reference:file:%freeplanedir%core/" %resdir% %defines% -jar "%freeplanedir%framework.jar" -xargs "%freeplanedir%props.xargs" -xargs "%freeplanedir%%xargs%"
