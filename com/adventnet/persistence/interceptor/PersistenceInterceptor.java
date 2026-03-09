package com.adventnet.persistence.interceptor;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;

public interface PersistenceInterceptor {
   String getInterceptorName();

   Object process(PersistenceRequest var1) throws DataAccessException;

   void setNextInterceptor(PersistenceInterceptor var1);

   void cleanup();

   void setBeanConfiguration(DataObject var1) throws DataAccessException;
}
