# Status
Done: session builder, minute map, schedule evaluation + validation (49 unit tests), settings & privacy screen (delete all data with confirm, retention 30/90/365, CSV/JSON export via file picker, link to usage-access settings), gentle nudges (limit exceeded + idle-hours use; off by default, permission asked on enable, once per schedule per day), history charts (day hourly, week, month, tap day, per-app drill-down), schedule editor (add/edit/delete, days, time pickers, limit), Room, UsageStats source, ingest+checkpoint, 15-min worker, onboarding, dashboard with Active/Idle timeline bar + schedule toggles, AR/EN.
Missing: presets (Workday/Weekend), vs-yesterday comparison on dashboard, exclusions UI, Hilt, ProGuard release check. DB still version 1 (add migrations once any build is released).
Never run on a real device yet.
Build: JAVA_HOME=Android Studio jbr, GRADLE_USER_HOME=D:\GradleHome\home, D:\GradleHome\gradle-9.6.0\bin\gradle.bat --no-daemon assembleDebug
