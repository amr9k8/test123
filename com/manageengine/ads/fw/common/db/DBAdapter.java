package com.manageengine.ads.fw.common.db;

import com.adventnet.customview.CustomViewManager;
import com.adventnet.db.api.RelationalAPI;
import com.adventnet.persistence.Persistence;
import com.adventnet.persistence.ReadOnlyPersistence;

public interface DBAdapter {
   Persistence getPersistenceObject(boolean... var1);

   Persistence getPersistence(String... var1);

   Persistence getPersistenceLiteObject(String... var1);

   CustomViewManager getCustomViewManager(String... var1);

   ReadOnlyPersistence getCachedReadPersistence(String... var1);

   Persistence getCachedWritePersistence(String... var1);

   RelationalAPI getRelationalApi(String... var1);
}
