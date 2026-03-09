package com.adventnet.db.persistence.internal;

import com.adventnet.persistence.DataAccessException;

public interface SequenceGeneratorRemote {
   Long[] getNextBatch(String var1, String var2) throws DataAccessException, IllegalStateException;

   long getBatchSize();

   void setBatchEnd(String var1, Long var2) throws DataAccessException;

   void removeSequence(String var1, String var2) throws DataAccessException, IllegalStateException;
}
