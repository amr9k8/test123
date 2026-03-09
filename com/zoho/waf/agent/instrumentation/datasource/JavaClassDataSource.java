package com.zoho.waf.agent.instrumentation.datasource;

import com.zoho.waf.agent.instrumentation.util.WAFInstrumentUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public abstract class JavaClassDataSource extends JavaDataSource implements com.zoho.waf.instrumentation.config.datasource.JavaClassDataSource {
   protected Class<?> ownerClass;

   protected JavaClassDataSource(Class<?> ownerClass) {
      super((Class<?>)null);
      this.ownerClass = ownerClass;
   }

   protected JavaClassDataSource(Class<?> ownerClass, Class<?> type) {
      super(type);
      this.ownerClass = ownerClass;
   }

   public JavaClassDataSource(DataFormat data) {
      super(data);
      this.ownerClass = WAFInstrumentUtil.classForName(data.getString("CLASS"), this.getClass().getClassLoader());
   }

   public final Class<?> getOwnerClass() {
      return this.ownerClass;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = super.getData(formatter);
      if (this.getOwnerClass() != null) {
         ro.put("CLASS", this.getOwnerClass().getName());
      }

      return ro;
   }
}
