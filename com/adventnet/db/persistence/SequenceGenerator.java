package com.adventnet.db.persistence;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.PersistenceException;

public interface SequenceGenerator {
   void init(String var1) throws PersistenceException;

   Object nextValue();

   Object setValue(Object var1) throws DataAccessException;

   void cleanup() throws PersistenceException;

   void remove() throws PersistenceException;

   Object getCurrentValue();

   default int getBatchSize() {
      throw new UnsupportedOperationException("This method has to be implemented by the implemention class.");
   }

   default Object getStartValue() {
      throw new UnsupportedOperationException("This method has to be implemented by the implemention class.");
   }

   default Object getMaxValue() {
      throw new UnsupportedOperationException("This method has to be implemented by the implemention class.");
   }

   default String getName() {
      throw new UnsupportedOperationException("This method has to be implemented by the implemention class.");
   }

   default void renameTo(String newName) throws PersistenceException {
      throw new UnsupportedOperationException("This method has to be implemented by the implemention class.");
   }
}
