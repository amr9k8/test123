package com.zoho.waf.agent.instrumentation.datasource;

import com.zoho.waf.util.format.DataFormat;

public class JavaThrowDataSource extends JavaDataSource implements com.zoho.waf.instrumentation.config.datasource.JavaThrowDataSource {
   public JavaThrowDataSource(Class<? extends Throwable> type) {
      super(type);
   }

   public JavaThrowDataSource(DataFormat data) {
      super(data);
   }
}
