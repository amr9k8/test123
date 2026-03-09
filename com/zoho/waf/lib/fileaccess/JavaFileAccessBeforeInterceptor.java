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

public class JavaFileAccessBeforeInterceptor implements WAFExecutor {
   @Override
   public void call(Map<String, Object> params) {
      if (WAFAgentProxy.isInstanceInitialised()) {
         try {
            Object pathObj = params.get(JavaFileAccessBeforeInterceptor.PARAM_CONST.PATH.getValue());
            String accessTypeAsString = (String)params.get(JavaFileAccessBeforeInterceptor.PARAM_CONST.ACCESS_TYPE.getValue());
            DiskFileDefinition.ACCESS_TYPE accessType = DiskFileDefinition.ACCESS_TYPE.valueOf(StringUtil.toUpperCase(accessTypeAsString));
            DiskFileAccess diskFileAccess;
            if (pathObj instanceof File) {
               diskFileAccess = new DiskFileAccess((File)pathObj, accessType);
            } else {
               diskFileAccess = new DiskFileAccess((String)pathObj, accessType);
            }

            diskFileAccess.before();
         } catch (IOException | ResourceAccessException var6) {
            throw new WAFInstrumentClassException(var6);
         }
      }
   }

   private static enum PARAM_CONST {
      PATH("Path"),
      ACCESS_TYPE("AccessType");

      String value;

      private PARAM_CONST(String value) {
         this.value = value;
      }

      public String getValue() {
         return this.value;
      }

      // $VF: synthetic method
      private static JavaFileAccessBeforeInterceptor.PARAM_CONST[] $values() {
         return new JavaFileAccessBeforeInterceptor.PARAM_CONST[]{PATH, ACCESS_TYPE};
      }
   }
}
