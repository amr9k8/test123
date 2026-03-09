package com.adventnet.persistence.migration;

public interface ConfigChangeListener {
   int OVER_WRITE = 1;
   int IGNORE = 2;

   boolean handleDBPropChanges(DBParamsChanges var1);

   boolean handlePersConfChanges(PersistenceConfigChanges var1);
}
