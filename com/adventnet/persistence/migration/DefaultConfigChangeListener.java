package com.adventnet.persistence.migration;

import java.util.logging.Level;
import java.util.logging.Logger;

public class DefaultConfigChangeListener implements ConfigChangeListener {
   private static Logger logger = Logger.getLogger(DefaultConfigChangeListener.class.getName());

   @Override
   public boolean handleDBPropChanges(DBParamsChanges object) {
      logger.log(Level.INFO, "ConfigChangeListener for DB properties change is not implemented hence no handling is done here");
      return true;
   }

   @Override
   public boolean handlePersConfChanges(PersistenceConfigChanges object) {
      logger.log(Level.INFO, "ConfigChangeListener for persistence configuration is not implemented hence no handling is done here");
      return true;
   }
}
