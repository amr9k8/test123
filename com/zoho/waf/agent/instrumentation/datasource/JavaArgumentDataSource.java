package com.zoho.waf.agent.instrumentation.datasource;

import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class JavaArgumentDataSource extends JavaDataSource implements com.zoho.waf.instrumentation.config.datasource.JavaArgumentDataSource {
   private int argumentIndex;

   public JavaArgumentDataSource(int argumentIndex) {
      super((Class<?>)null);
      this.argumentIndex = argumentIndex;
   }

   public JavaArgumentDataSource(Class<?> type, int argumentIndex) {
      super(type);
      this.argumentIndex = argumentIndex;
   }

   public JavaArgumentDataSource(DataFormat paramData) {
      super(paramData);
      Object argumentIndex = paramData.get("ARGUMENT_INDEX");
      if (argumentIndex != null) {
         this.argumentIndex = argumentIndex instanceof Integer ? (Integer)argumentIndex : Integer.parseInt((String)argumentIndex);
      } else {
         this.argumentIndex = -1;
      }
   }

   public int getArgumentIndex() {
      return this.argumentIndex;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = super.getData(formatter);
      if (this.getArgumentIndex() != -1) {
         ro.put("ARGUMENT_INDEX", this.getArgumentIndex());
      }

      return ro;
   }
}
