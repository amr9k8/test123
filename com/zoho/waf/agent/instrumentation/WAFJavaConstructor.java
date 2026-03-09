package com.zoho.waf.agent.instrumentation;

import com.zoho.waf.agent.instrumentation.util.WAFInstrumentUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class WAFJavaConstructor extends WAFJavaExecutableBlock implements com.zoho.waf.instrumentation.config.WAFJavaConstructor {
   private String signature;

   public WAFJavaConstructor(String signature) {
      this.signature = WAFInstrumentUtil.getSignature(signature);
   }

   public WAFJavaConstructor(DataFormat data) {
      super(data);
      this.signature = WAFInstrumentUtil.getSignature(data.getString("SIGNATURE"));
   }

   public String getSignature() {
      return this.signature;
   }

   @Override
   public int hashCode() {
      int prime = 31;
      int result = 1;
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
         WAFJavaConstructor other = (WAFJavaConstructor)obj;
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
      if (this.getSignature() != null) {
         data.put("SIGNATURE", this.getSignature());
      }

      return data;
   }
}
