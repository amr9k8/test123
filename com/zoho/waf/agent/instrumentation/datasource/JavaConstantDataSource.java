package com.zoho.waf.agent.instrumentation.datasource;

import com.zoho.waf.instrumentation.util.WAFInstrumentUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class JavaConstantDataSource extends JavaDataSource implements com.zoho.waf.instrumentation.config.datasource.JavaConstantDataSource {
   private Object data;

   public JavaConstantDataSource(Object data, Class<?> type) {
      super(WAFInstrumentUtil.wrapperToPrimitive(type));
      this.data = data;
   }

   public JavaConstantDataSource(Object data) {
      super((Class<?>)null);
      this.data = data;
   }

   public JavaConstantDataSource(DataFormat data) {
      super(data);
      this.data = data.get("DATA");
   }

   public Object getData() {
      return this.data;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = super.getData(formatter);
      if (this.getData() != null) {
         ro.put("DATA", this.getData());
      }

      return ro;
   }
}
