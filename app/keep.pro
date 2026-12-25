# The speech runtime calls back into these classes by name from native code.
-keep class com.k2fsa.sherpa.onnx.** { *; }
# Names of enum constants are written into entries, settings and backups.
-keepclassmembers enum shop.realitaetcheck.still.** { <fields>; public static **[] values(); public static ** valueOf(java.lang.String); }
# WorkManager starts these by their stored name.
-keep class shop.realitaetcheck.still.ReminderWorker { <init>(...); }
