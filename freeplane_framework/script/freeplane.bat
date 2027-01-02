java ^
--add-exports=java.desktop/sun.awt.shell=ALL-UNNAMED ^
--add-exports=java.desktop/com.sun.java.swing.plaf.windows=ALL-UNNAMED ^
-XX:+IgnoreUnrecognizedVMOptions ^
--add-opens=java.desktop/sun.font=ALL-UNNAMED ^
-XX:MaxRAM=20g -XX:MaxRAMPercentage=15.0 ^
-Djava.security.manager=allow ^
-Djbr.java.io.use.nio=false ^
-Dorg.freeplane.userfpdir="%APPDATA%\\Freeplane" ^
-jar freeplanelauncher.jar %*
