package com.zoho.waf.lib.fileaccess;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFExecutor;
import com.zoho.waf.core.type.def.DiskFileDefinition;
import com.zoho.waf.instrumentation.WAFInstrumentClassException;
import com.zoho.waf.lib.error.ResourceAccessException;
import com.zoho.waf.util.StringUtil;
import java.io.File;
import java.io.IOException;
import java.util.Map;

public class JavaFileAccessAfterInterceptor implements WAFExecutor {
   @Override
   public void call(Map<String, Object> params) {
      if (WAFAgentProxy.isInstanceInitialised()) {
         try {
            Object pathObj = params.get(JavaFileAccessAfterInterceptor.PARAM_CONST.PATH.getValue());
            String accessTypeAsString = (String)params.get(JavaFileAccessAfterInterceptor.PARAM_CONST.ACCESS_TYPE.getValue());
            DiskFileDefinition.ACCESS_TYPE accessType = DiskFileDefinition.ACCESS_TYPE.valueOf(StringUtil.toUpperCase(accessTypeAsString));
            DiskFileAccess diskFileAccess;
            if (pathObj instanceof File) {
               diskFileAccess = new DiskFileAccess((File)pathObj, accessType);
            } else {
               diskFileAccess = new DiskFileAccess((String)pathObj, accessType);
            }

            IOException fileAccessException = (IOException)params.get(JavaFileAccessAfterInterceptor.PARAM_CONST.EXCEPTION.getValue());
            if (fileAccessException != null) {
               diskFileAccess.error(fileAccessException.getMessage());
            } else {
               diskFileAccess.after();
            }
         } catch (IOException | ResourceAccessException var7) {
            throw new WAFInstrumentClassException(var7);
         }
      }
   }

   private static enum PARAM_CONST {
      PATH("Path"),
      ACCESS_TYPE("AccessType"),
      EXCEPTION("Exception");

      String value;

      private PARAM_CONST(String value) {
         this.value = value;
      }

      public String getValue() {
         return this.value;
      }

      // $VF: synthetic method
      private static JavaFileAccessAfterInterceptor.PARAM_CONST[] $values() {
         return new JavaFileAccessAfterInterceptor.PARAM_CONST[]{PATH, ACCESS_TYPE, EXCEPTION};
      }
   }
}
