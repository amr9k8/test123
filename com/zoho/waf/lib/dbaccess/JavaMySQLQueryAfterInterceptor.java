package com.zoho.waf.lib.dbaccess;

import com.zoho.waf.agent.WAFExecutor;
import com.zoho.waf.agent.resource.protection.sqli.SQLError;
import com.zoho.waf.instrumentation.WAFInstrumentClassException;
import com.zoho.waf.lib.error.ResourceAccessException;
import java.sql.SQLException;
import java.util.Map;

public class JavaMySQLQueryAfterInterceptor implements WAFExecutor {
   @Override
   public void call(Map<String, Object> params) {
      String query = (String)params.get(JavaMySQLQueryAfterInterceptor.PARAM_CONST.QUERY.getValue());
      Object sqlExceptionObj = params.get(JavaMySQLQueryAfterInterceptor.PARAM_CONST.EXCEPTION.getValue());
      String errorCode = null;
      String errorMessage = null;
      if (sqlExceptionObj != null) {
         SQLException sqlException = (SQLException)sqlExceptionObj;
         errorCode = String.valueOf(sqlException.getErrorCode());
         errorMessage = sqlException.getMessage();
      }

      try {
         DBAccess dbAccess = new DBAccess(query);
         if (errorMessage != null) {
            dbAccess.error(new SQLError(errorCode, errorMessage));
         } else {
            dbAccess.after();
         }
      } catch (ResourceAccessException var7) {
         throw new WAFInstrumentClassException(var7);
      }
   }

   private static enum PARAM_CONST {
      QUERY("Query"),
      EXCEPTION("Exception");

      String value;

      private PARAM_CONST(String value) {
         this.value = value;
      }

      public String getValue() {
         return this.value;
      }

      // $VF: synthetic method
      private static JavaMySQLQueryAfterInterceptor.PARAM_CONST[] $values() {
         return new JavaMySQLQueryAfterInterceptor.PARAM_CONST[]{QUERY, EXCEPTION};
      }
   }
}
