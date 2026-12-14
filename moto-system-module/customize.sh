#!/system/bin/sh
ui_print "- Installing Moto Launcher (com.motorola.launcher3)..."

# Detect existing stock Motorola launcher directories to replace cleanly
REPLACE_LIST=""
for dir in   /system/system_ext/priv-app/Launcher3QuickStep   /system/system_ext/priv-app/MotoLauncher3   /system/product/priv-app/Launcher3QuickStep   /system/product/priv-app/MotoLauncher3   /system/priv-app/Launcher3QuickStep   /system/priv-app/MotoLauncher3
do
  if [ -d "$dir" ]; then
    ui_print "- Replacing stock directory: $dir"
    REPLACE_LIST="$REPLACE_LIST $dir"
  fi
done

REPLACE="$REPLACE_LIST"

set_perm_recursive $MODPATH 0 0 0755 0644
ui_print "- Permissions configured."
ui_print "- Note: If your ROM enforces signature verification on com.motorola.launcher3,"
ui_print "  ensure CorePatch / signature verification bypass is enabled before reboot."
