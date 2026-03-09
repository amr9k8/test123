package com.zoho.waf.agent.instrumentation;

import com.zoho.waf.agent.instrumentation.util.WAFInstrumentUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.List;

public class WAFJavaMethod extends WAFJavaExecutableBlock implements com.zoho.waf.instrumentation.config.WAFJavaMethod {
   private String methodName;
   private String signature;
   private List<WAFJavaInterceptor> returnInterceptors;

   public WAFJavaMethod(String methodName, String signature) {
      this.methodName = methodName;
      this.signature = WAFInstrumentUtil.getSignature(signature);
   }

   public WAFJavaMethod(DataFormat methodData) {
      super(methodData);
      this.methodName = methodData.getString("NAME");
      this.signature = WAFInstrumentUtil.getSignature(methodData.getString("SIGNATURE"));
   }

   @Override
   protected void init(List<WAFJavaInstrument> wafInstruments) {
      super.init(wafInstruments);
      this.returnInterceptors = this.getJavaInterceptors(wafInstruments, WAFJavaInstrument.LOCATION.RETURN);
   }

   public String getMethodName() {
      return this.methodName;
   }

   public String getSignature() {
      return this.signature;
   }

   public List<WAFJavaInterceptor> getReturnInterceptors() {
      return this.returnInterceptors;
   }

   @Override
   public int hashCode() {
      int prime = 31;
      int result = 1;
      result = 31 * result + (this.methodName == null ? 0 : this.methodName.hashCode());
      return 31 * result + (this.signature == null ? 0 : this.signature.hashCode());
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (obj == null) {
         return false;
      } else if (this.getClass() != obj.getClass()) {
         return false;
      } else {
         WAFJavaMethod other = (WAFJavaMethod)obj;
         if (this.methodName == null) {
            if (other.methodName != null) {
               return false;
            }
         } else if (!this.methodName.equals(other.methodName)) {
            return false;
         }

         if (this.signature == null) {
            if (other.signature != null) {
               return false;
            }
         } else if (!this.signature.equals(other.signature)) {
            return false;
         }

         return true;
      }
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      if (this.getMethodName() != null) {
         data.put("NAME", this.getMethodName());
      }

      if (this.getSignature() != null) {
         data.put("SIGNATURE", this.getSignature());
      }

      return data;
   }
}
