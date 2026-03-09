package com.zoho.waf.agent.instrumentation.datasource;

import com.zoho.waf.util.format.DataFormat;

public class JavaReturnDataSource extends JavaDataSource implements com.zoho.waf.instrumentation.config.datasource.JavaReturnDataSource {
   public JavaReturnDataSource() {
      super((Class<?>)null);
   }

   public JavaReturnDataSource(Class<?> type) {
      super(type);
   }

   public JavaReturnDataSource(DataFormat data) {
      super(data);
   }
}
