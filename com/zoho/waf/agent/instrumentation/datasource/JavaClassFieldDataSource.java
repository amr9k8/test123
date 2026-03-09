package com.zoho.waf.agent.instrumentation.datasource;

import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class JavaClassFieldDataSource extends JavaClassDataSource implements com.zoho.waf.instrumentation.config.datasource.JavaClassFieldDataSource {
   private String fieldName;
   private boolean isStatic;

   public JavaClassFieldDataSource(Class<?> ownerClass, String fieldName) {
      this(ownerClass, fieldName, false);
   }

   public JavaClassFieldDataSource(Class<?> ownerClass, String fieldName, Class<?> type) {
      this(ownerClass, fieldName, false, type);
   }

   public JavaClassFieldDataSource(Class<?> ownerClass, String fieldName, boolean isStatic) {
      super(ownerClass);
      this.fieldName = fieldName;
      this.isStatic = isStatic;
   }

   public JavaClassFieldDataSource(Class<?> ownerClass, String fieldName, boolean isStatic, Class<?> type) {
      super(ownerClass, type);
      this.fieldName = fieldName;
      this.isStatic = isStatic;
   }

   public JavaClassFieldDataSource(DataFormat data) {
      super(data);
      this.fieldName = data.getString("FIELD_NAME");
      this.isStatic = Boolean.parseBoolean(data.getString("IS_STATIC"));
   }

   public String getFieldName() {
      return this.fieldName;
   }

   public boolean isStatic() {
      return this.isStatic;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = super.getData(formatter);
      if (this.getFieldName() != null) {
         ro.put("FIELD_NAME", this.getFieldName());
      }

      if (this.isStatic()) {
         ro.put("IS_STATIC", this.isStatic());
      }

      return ro;
   }
}
