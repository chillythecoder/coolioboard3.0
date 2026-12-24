# Coolio Board release shrinking rules.

# Keep data model classes (read/written via org.json reflection-free manual parsing,
# but kept to be safe for future serialization changes).
-keep class com.coolioboard.app.model.** { *; }

# Keep the root bridge class names stable for log readability in bug reports.
-keepnames class com.coolioboard.app.root.** { *; }

-dontwarn kotlinx.coroutines.**
