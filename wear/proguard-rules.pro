# Room and Compose ship their own consumer rules. Keep enum names: they are stored in the database.
-keepclassmembers enum app.moneytap.core.model.** { *; }
