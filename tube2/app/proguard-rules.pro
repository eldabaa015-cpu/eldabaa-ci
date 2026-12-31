-keep class org.schabi.newpipe.extractor.** { *; }
-keep class org.mozilla.javascript.** { *; }
-dontwarn org.mozilla.javascript.**
-dontwarn javax.script.**
-dontwarn java.beans.**
-dontwarn org.jsoup.**
-keep class ai.onnxruntime.** { *; }

# Credential Manager (دخول جوجل)
-if class androidx.credentials.CredentialManager
-keep class androidx.credentials.playservices.** { *; }
