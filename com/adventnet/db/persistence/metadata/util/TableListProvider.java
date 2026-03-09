package com.adventnet.db.persistence.metadata.util;

import com.adventnet.db.persistence.metadata.MetaDataException;
import java.util.Collection;

public interface TableListProvider {
   Collection<Long> getTablesToBeLoaded(String var1) throws MetaDataException;

   default Collection<Long> getTablesToBeLoaded(Collection<Long> tableIDs) throws MetaDataException {
      return tableIDs;
   }
}
