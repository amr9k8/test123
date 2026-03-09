package com.zoho.waf.internal.interceptor;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.interceptor.BasePersistenceInterceptor;
import com.adventnet.persistence.interceptor.PersistenceRequest;
import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.lib.error.ResourceAccessException;

public class WAFMickeyPersistentInterceptor extends BasePersistenceInterceptor {
   public String getInterceptorName() {
      return WAFMickeyPersistentInterceptor.class.getName();
   }

   public Object process(PersistenceRequest prequest) throws DataAccessException {
      if (prequest.getOperationType() != 604) {
         try {
            if (WAFAgentProxy.isInstanceInitialised()) {
               MickeyDBAccess mickeyDBAccess = new MickeyDBAccess(prequest);
               mickeyDBAccess.before();
            }
         } catch (ResourceAccessException var3) {
            throw new DataAccessException(var3.getMessage());
         }
      }

      return super.process(prequest);
   }
}
