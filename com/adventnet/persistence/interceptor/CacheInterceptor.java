package com.adventnet.persistence.interceptor;

import com.adventnet.ds.query.SelectQuery;
import com.adventnet.ds.query.util.QueryUtil;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.cache.CacheManager;
import java.util.Arrays;
import java.util.logging.Level;
import java.util.logging.Logger;

public class CacheInterceptor implements PersistenceInterceptor {
   private static Logger logger = Logger.getLogger(CacheInterceptor.class.getName());
   PersistenceInterceptor nextPI = null;

   public CacheInterceptor() {
      logger.log(Level.FINER, " Inside CacheInterceptor");
   }

   @Override
   public String getInterceptorName() {
      return "CacheInterceptor";
   }

   @Override
   public void setBeanConfiguration(DataObject beanDO) {
   }

   @Override
   public Object process(PersistenceRequest pRequest) throws DataAccessException {
      logger.log(Level.FINER, " Processing {0}", pRequest);
      logger.log(Level.FINER, " Processing {0}", pRequest);
      if (pRequest instanceof RetrievePersistenceRequest) {
         Object data = null;
         Object[] values = ((RetrievePersistenceRequest)pRequest).getValues();

         try {
            if (values == null) {
               data = CacheManager.getCacheRepository().getFromCache(((RetrievePersistenceRequest)pRequest).getQuery(), null, true);
            } else {
               CacheInterceptor.SelectQueryPstmtAndValues key = new CacheInterceptor.SelectQueryPstmtAndValues();
               key.setSelectQuery(((RetrievePersistenceRequest)pRequest).getQuery());
               key.setValues(values);
               data = CacheManager.getCacheRepository().getFromCache(key, null, true);
            }
         } catch (Exception var6) {
            logger.log(Level.SEVERE, "Exception occured while trying to get cache from the cache repository for {0}", pRequest);
         }

         logger.log(Level.FINER, " The data is cached {0}", new Boolean(data != null));
         if (data != null) {
            return data;
         } else {
            data = this.nextPI.process(pRequest);
            if (data != null) {
               try {
                  if (values == null) {
                     data = CacheManager.getCacheRepository().addToCache(((RetrievePersistenceRequest)pRequest).getQuery(), data, null);
                  } else {
                     CacheInterceptor.SelectQueryPstmtAndValues key = new CacheInterceptor.SelectQueryPstmtAndValues();
                     key.setSelectQuery(((RetrievePersistenceRequest)pRequest).getQuery());
                     key.setValues(values);
                     data = CacheManager.getCacheRepository().addToCache(key, data, null);
                  }
               } catch (Exception var5) {
                  var5.printStackTrace();
               }
            }

            return data;
         }
      } else {
         return this.nextPI.process(pRequest);
      }
   }

   @Override
   public void setNextInterceptor(PersistenceInterceptor nextPI) {
      this.nextPI = nextPI;
   }

   @Override
   public void cleanup() {
   }

   private class SelectQueryPstmtAndValues {
      SelectQuery sq;
      Object[] values;
      int hashCode = -1;

      private SelectQueryPstmtAndValues() {
      }

      public void setSelectQuery(SelectQuery sq) {
         this.sq = sq;
      }

      public void setValues(Object[] values) {
         this.values = values;
      }

      public SelectQuery getSelectQuery() {
         return this.sq;
      }

      public Object[] getValues() {
         return this.values;
      }

      @Override
      public int hashCode() {
         if (this.hashCode == -1) {
            this.hashCode = this.sq.hashCode();

            for (int i = 0; i < this.values.length; i++) {
               this.hashCode = this.hashCode + QueryUtil.hashCode(this.values[i]);
            }
         }

         return this.hashCode;
      }

      @Override
      public boolean equals(Object obj) {
         CacheInterceptor.logger.log(Level.INFO, "inside equals");
         if (this == obj) {
            return true;
         } else if (!(obj instanceof CacheInterceptor.SelectQueryPstmtAndValues)) {
            return false;
         } else if (this.sq.equals(((CacheInterceptor.SelectQueryPstmtAndValues)obj).getSelectQuery())) {
            Object[] passedVals = ((CacheInterceptor.SelectQueryPstmtAndValues)obj).getValues();
            int length = this.values.length;
            if (length == passedVals.length) {
               for (int i = 0; i < length; i++) {
                  CacheInterceptor.logger.log(Level.INFO, "val: " + this.values[i]);
                  if (this.values[i] instanceof Object[]) {
                     if (!Arrays.equals((Object[])this.values[i], (Object[])passedVals[i])) {
                        return false;
                     }
                  } else if (this.values[i] instanceof int[]) {
                     if (!Arrays.equals((int[])this.values[i], (int[])passedVals[i])) {
                        return false;
                     }
                  } else if (this.values[i] instanceof float[]) {
                     if (!Arrays.equals((float[])this.values[i], (float[])passedVals[i])) {
                        return false;
                     }
                  } else if (this.values[i] instanceof long[]) {
                     if (!Arrays.equals((long[])this.values[i], (long[])passedVals[i])) {
                        return false;
                     }
                  } else if (this.values[i] instanceof boolean[]) {
                     if (!Arrays.equals((boolean[])this.values[i], (boolean[])passedVals[i])) {
                        return false;
                     }
                  } else if (this.values[i] instanceof double[]) {
                     if (!Arrays.equals((double[])this.values[i], (double[])passedVals[i])) {
                        return false;
                     }
                  } else if (!this.values[i].equals(passedVals[i])) {
                     return false;
                  }
               }

               return true;
            } else {
               return false;
            }
         } else {
            return false;
         }
      }
   }
}
