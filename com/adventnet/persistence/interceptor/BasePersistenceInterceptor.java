package com.adventnet.persistence.interceptor;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.DataObject;
import java.util.logging.Level;
import java.util.logging.Logger;

public class BasePersistenceInterceptor implements PersistenceInterceptor {
   PersistenceInterceptor nextPI = null;
   private static final String CLASS_NAME = BasePersistenceInterceptor.class.getName();
   private static final Logger IOUT = Logger.getLogger(CLASS_NAME);

   @Override
   public void setBeanConfiguration(DataObject beanDO) {
   }

   @Override
   public String getInterceptorName() {
      return "BasePersistenceInterceptor";
   }

   @Override
   public Object process(PersistenceRequest prequest) throws DataAccessException {
      IOUT.log(Level.FINER, "delegating to next interceptor in basepersistenceinterceptor ... ");
      return this.nextPI.process(prequest);
   }

   @Override
   public void setNextInterceptor(PersistenceInterceptor pi) {
      this.nextPI = pi;
   }

   @Override
   public void cleanup() {
      IOUT.log(Level.FINER, "Clean up not implemented in BasePersistenceInterceptor");
   }
}
