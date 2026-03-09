package com.manageengine.ads.fw.common.threat.data;

import com.manageengine.ads.fw.common.threat.Configuration;

interface Store {
   boolean exists(String var1);

   String getStats();

   boolean isOpen();

   boolean isLocked();

   void removeTree(String var1);

   void removeOldVersionTrees(Configuration.MapDBMapName var1, long var2, long var4);

   void onOpen(boolean var1);

   void onRemoveTree();

   void onCommit();

   void onPersist();

   void onClose();
}
