package com.zoho.waf.agent.instrumentation.datasource;

import com.zoho.waf.util.format.DataFormat;

public class JavaCurrentInstanceDataSource extends JavaDataSource implements com.zoho.waf.instrumentation.config.datasource.JavaCurrentInstanceDataSource {
   public JavaCurrentInstanceDataSource() {
      super((Class<?>)null);
   }

   public JavaCurrentInstanceDataSource(DataFormat data) {
      super(data);
   }
}
