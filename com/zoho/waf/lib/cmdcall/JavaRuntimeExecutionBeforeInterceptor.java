package com.zoho.waf.lib.cmdcall;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFExecutor;
import com.zoho.waf.instrumentation.WAFInstrumentClassException;
import com.zoho.waf.lib.error.CallException;
import com.zoho.waf.util.StringUtil;
import java.util.Map;

public class JavaRuntimeExecutionBeforeInterceptor implements WAFExecutor {
   public static final String COMMAND_PARAM_NAME = "Command";

   @Override
   public void call(Map<String, Object> params) {
      if (WAFAgentProxy.isInstanceInitialised()) {
         Object commandObj = params.get("Command");
         String command;
         if (commandObj instanceof String[]) {
            command = StringUtil.combineStrings(" ", (Object[])commandObj);
         } else {
            command = (String)commandObj;
         }

         try {
            OSCommandCall osCommandCall = new OSCommandCall(command);
            osCommandCall.before();
         } catch (CallException var5) {
            throw new WAFInstrumentClassException(var5);
         }
      }
   }
}
