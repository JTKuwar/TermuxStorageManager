# Copyright (C) 2026 Termux Storage Manager contributors
# SPDX-License-Identifier: GPL-3.0-only

# Termux Storage Manager release rules.
# Keep SQLite helper subclasses reachable.
-keep class com.termuxmanager.database.** { *; }
-keepclassmembers class * extends android.database.sqlite.SQLiteOpenHelper {
    <init>(...);
}
