package com.zoho.waf.lib.ognl;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFExecutor;
import com.zoho.waf.instrumentation.WAFInstrumentClassException;
import com.zoho.waf.lib.error.CallException;
import java.util.Map;

public class OgnlExpressionParseBeforeInterceptor implements WAFExecutor {
   public static final String OGNL_EXPRESSION_PARAM_NAME = "Expression";

   @Override
   public void call(Map<String, Object> params) {
      if (WAFAgentProxy.isInstanceInitialised()) {
         String expression = (String)params.get("Expression");

         try {
            OgnlCall ognlCall = new OgnlCall(expression);
            ognlCall.before();
         } catch (CallException var4) {
            throw new WAFInstrumentClassException(var4);
         }
      }
   }
}
