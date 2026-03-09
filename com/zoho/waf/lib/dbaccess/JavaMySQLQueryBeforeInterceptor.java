package com.zoho.waf.lib.dbaccess;

import com.zoho.waf.agent.WAFExecutor;
import com.zoho.waf.instrumentation.WAFInstrumentClassException;
import com.zoho.waf.lib.error.ResourceAccessException;
import java.util.Map;

public class JavaMySQLQueryBeforeInterceptor implements WAFExecutor {
   public static final String QUERY_PARAM_NAME = "Query";

   @Override
   public void call(Map<String, Object> params) {
      String query = (String)params.get("Query");

      try {
         DBAccess dbAccess = new DBAccess(query);
         dbAccess.before();
      } catch (ResourceAccessException var4) {
         throw new WAFInstrumentClassException(var4);
      }
   }
}
