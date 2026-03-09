package com.adventnet.persistence.interceptor;

import com.adventnet.persistence.DataAccess;
import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.transaction.SystemException;

public class DAEInterceptor implements PersistenceInterceptor {
   private static final Logger LOGGER = Logger.getLogger(DAEInterceptor.class.getName());
   PersistenceInterceptor nextPI = null;

   public DAEInterceptor() {
      LOGGER.log(Level.FINEST, "initializing DAEInterceptor...");
   }

   @Override
   public String getInterceptorName() {
      return "DAEInterceptor";
   }

   @Override
   public void setBeanConfiguration(DataObject beanDO) {
   }

   @Override
   public void setNextInterceptor(PersistenceInterceptor pi) {
      this.nextPI = pi;
   }

   @Override
   public void cleanup() {
   }

   @Override
   public Object process(PersistenceRequest request) throws DataAccessException {
      Object toreturn = null;

      try {
         return this.nextPI.process(request);
      } catch (DataAccessException var6) {
         LOGGER.log(Level.FINEST, "DataAccessException caught in DAEInterceptor, enable roleback flag", (Throwable)var6);

         try {
            DataAccess.getTransactionManager().setRollbackOnly();
         } catch (SystemException var5) {
            throw new DataAccessException("SystemException occured while trying to set rollback", var5);
         }

         throw var6;
      }
   }
}
