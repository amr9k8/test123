package com.adventnet.persistence.xml;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;

public interface ConfigurationPopulationHandler {
   void populate(ConfUrlInfo var1, DataObject var2) throws DataAccessException, ConfigurationPopulationException;
}
