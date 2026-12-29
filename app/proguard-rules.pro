# Keep DeviceAdminReceiver and Cross-Profile entry points
-keep class com.dualwork.app.admin.DualWorkAdminReceiver { *; }
-keep class com.dualwork.app.shuttle.DualWorkDocumentsProvider { *; }
-keep class com.dualwork.app.tile.WorkProfileTileService { *; }
-keep class com.dualwork.app.widget.WorkProfileWidgetProvider { *; }
