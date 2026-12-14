#!/system/bin/sh
ui_print "- Instalando Moto Launcher (com.motorola.launcher3)..."

REPLACE="
/system/system_ext/priv-app/Launcher3QuickStep
/system/system_ext/priv-app/MotoLauncher3
/system/product/priv-app/Launcher3QuickStep
/system/product/priv-app/MotoLauncher3
"

rm -rf /data/system/package_cache/*
rm -rf /data/dalvik-cache/arm64/*Launcher3QuickStep*
rm -rf /data/dalvik-cache/arm/*Launcher3QuickStep*

set_perm_recursive $MODPATH 0 0 0755 0644
ui_print "- Cache limpo e permissoes configuradas."
