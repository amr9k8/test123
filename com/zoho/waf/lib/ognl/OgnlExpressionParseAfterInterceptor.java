package com.zoho.waf.lib.ognl;

import com.zoho.waf.agent.WAFAgentProxy;
import com.zoho.waf.agent.WAFExecutor;
import com.zoho.waf.instrumentation.WAFInstrumentClassException;
import com.zoho.waf.lib.error.CallException;
import java.io.IOException;
import java.util.Map;

public class OgnlExpressionParseAfterInterceptor implements WAFExecutor {
   @Override
   public void call(Map<String, Object> params) {
      if (WAFAgentProxy.isInstanceInitialised()) {
         String expression = (String)params.get(OgnlExpressionParseAfterInterceptor.PARAM_CONST.EXPRESSION.getValue());
         Object exceptionObj = params.get(OgnlExpressionParseAfterInterceptor.PARAM_CONST.EXCEPTION.getValue());
         String errorMessage = null;
         if (exceptionObj != null) {
            IOException exception = (IOException)exceptionObj;
            errorMessage = exception.getMessage();
         }

         try {
            OgnlCall ognlCall = new OgnlCall(expression);
            if (errorMessage != null) {
               ognlCall.error(errorMessage);
            } else {
               ognlCall.after();
            }
         } catch (CallException var6) {
            throw new WAFInstrumentClassException(var6);
         }
      }
   }

   private static enum PARAM_CONST {
      EXPRESSION("Expression"),
      EXCEPTION("Exception");

      String value;

      private PARAM_CONST(String value) {
         this.value = value;
      }

      public String getValue() {
         return this.value;
      }

      // $VF: synthetic method
      private static OgnlExpressionParseAfterInterceptor.PARAM_CONST[] $values() {
         return new OgnlExpressionParseAfterInterceptor.PARAM_CONST[]{EXPRESSION, EXCEPTION};
      }
   }
}
