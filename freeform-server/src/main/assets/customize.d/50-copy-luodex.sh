ui_print "- Copy LuoWindow service dex to /data/system/luo_xiaochuang"

mkdir -p "/data/system/luo_xiaochuang"
chmod 777 "/data/system/luo_xiaochuang"
cp "$MODPATH/classes.dex" "/data/system/luo_xiaochuang/freeform.dex"
