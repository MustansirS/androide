# Names of saved choices must never change between versions.
-keepclassmembers enum com.frenchgate.** { *; }
# Vosk's own code looks these up by name.
-keep class com.sun.jna.** { *; }
-keep class org.vosk.** { *; }
-dontwarn java.awt.**
