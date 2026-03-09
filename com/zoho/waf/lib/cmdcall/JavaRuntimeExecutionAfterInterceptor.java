package com.zoho.waf.lib.cmdcall;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFExecutor;
import com.zoho.waf.instrumentation.WAFInstrumentClassException;
import com.zoho.waf.lib.error.CallException;
import com.zoho.waf.util.StringUtil;
import java.io.IOException;
import java.util.Map;

public class JavaRuntimeExecutionAfterInterceptor implements WAFExecutor {
   @Override
   public void call(Map<String, Object> params) {
      if (WAFAgentProxy.isInstanceInitialised()) {
         Object commandObj = params.get(JavaRuntimeExecutionAfterInterceptor.PARAM_CONST.COMMAND.getValue());
         Object exceptionObj = params.get(JavaRuntimeExecutionAfterInterceptor.PARAM_CONST.EXCEPTION.getValue());
         String command = null;
         String errorMessage = null;
         if (commandObj instanceof String[]) {
            command = StringUtil.combineStrings(" ", (Object[])commandObj);
         } else {
            command = (String)commandObj;
         }

         if (exceptionObj != null) {
            IOException exception = (IOException)exceptionObj;
            errorMessage = exception.getMessage();
         }

         try {
            OSCommandCall osCommandCall = new OSCommandCall(command);
            if (errorMessage != null) {
               osCommandCall.error(errorMessage);
            } else {
               osCommandCall.after();
            }
         } catch (CallException var7) {
            throw new WAFInstrumentClassException(var7);
         }
      }
   }

   private static enum PARAM_CONST {
      COMMAND("Command"),
      EXCEPTION("Exception");

      String value;

      private PARAM_CONST(String value) {
         this.value = value;
      }

      public String getValue() {
         return this.value;
      }

      // $VF: synthetic method
      private static JavaRuntimeExecutionAfterInterceptor.PARAM_CONST[] $values() {
         return new JavaRuntimeExecutionAfterInterceptor.PARAM_CONST[]{COMMAND, EXCEPTION};
      }
   }
}
