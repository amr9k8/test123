package com.adventnet.persistence.xml;

import com.adventnet.persistence.DataObject;

public interface ConfigurationPopulator {
   void populate(DataObject var1) throws ConfigurationPopulationException;

   default void update(DataObject data) throws ConfigurationPopulationException {
      throw new ConfigurationPopulationException("Needs to be handled in the ConfigurationPopulator implementation");
   }
}
