package com.zoho.waf.internal.interceptor;

import com.adventnet.persistence.DataAccessException;
import com.adventnet.persistence.interceptor.PersistenceRequest;
import com.zoho.waf.api.WAFAppAPI;
import com.zoho.waf.lib.dbaccess.DBAccess;
import com.zoho.waf.lib.error.ResourceAccessErrorCode;
import com.zoho.waf.lib.error.ResourceAccessException;
import java.util.Set;

public class MickeyDBAccess extends DBAccess {
   private PersistenceRequest prequest;

   public MickeyDBAccess(PersistenceRequest prequest) throws ResourceAccessException {
      this.prequest = prequest;
   }

   @Override
   protected void trackAPIResourceAccess(WAFAppAPI appAPI) throws ResourceAccessException {
      try {
         Set<String> tableList = this.prequest.getTableList();
         if (tableList != null) {
            for (String tableName : tableList) {
               MickeyDBResourceAccess dbAccess = new MickeyDBResourceAccess(tableName, this.prequest.getOperationType());
               appAPI.addDBResourceAccess(dbAccess);
            }
         }
      } catch (DataAccessException var6) {
         throw new ResourceAccessException(ResourceAccessErrorCode.RESOURCE_ACCESS_DISCOVERY_FAILED);
      }
   }
}
