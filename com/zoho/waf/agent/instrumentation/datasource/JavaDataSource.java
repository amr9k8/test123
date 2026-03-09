package com.zoho.waf.agent.instrumentation.datasource;

import com.zoho.waf.agent.instrumentation.util.WAFInstrumentUtil;
import com.zoho.waf.instrumentation.config.datasource.JavaDataSource.SOURCE_TYPE;
import com.zoho.waf.util.StringUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public abstract class JavaDataSource implements com.zoho.waf.instrumentation.config.datasource.JavaDataSource {
   private String name;
   private String description;
   private Class<?> type;

   protected JavaDataSource(Class<?> type) {
      this.type = type;
   }

   public JavaDataSource(DataFormat data) {
      this.name = data.getString("NAME");
      this.description = data.getString("DESCRIPTION");
      this.type = WAFInstrumentUtil.classForName(data.getString("DATA_TYPE"), this.getClass().getClassLoader());
   }

   public String getName() {
      return this.name;
   }

   public String getDescription() {
      return this.description;
   }

   public Class<?> getDataType() {
      return this.type;
   }

   public void setResolvedType(Class<?> resolvedType) {
      this.type = resolvedType;
   }

   public JavaDataSource clone() throws CloneNotSupportedException {
      return (JavaDataSource)super.clone();
   }

   public static final JavaDataSource getInstance(DataFormat data) {
      if (data == null) {
         return null;
      } else {
         String sourceTypeAsString = data.getString("TYPE");
         if (sourceTypeAsString == null) {
            return null;
         } else {
            sourceTypeAsString = StringUtil.toUpperCase(sourceTypeAsString.replace('-', '_'));
            SOURCE_TYPE sourceType = SOURCE_TYPE.valueOf(sourceTypeAsString);
            switch (sourceType) {
               case CURRENT_INSTANCE:
                  return new JavaCurrentInstanceDataSource(data);
               case ARGUMENT:
                  return new JavaArgumentDataSource(data);
               case THROW:
                  return new JavaThrowDataSource(data);
               case RETURN:
                  return new JavaReturnDataSource(data);
               case METHOD_CALL:
                  return new JavaMethodCallDataSource(data);
               case FIELD:
                  return new JavaClassFieldDataSource(data);
               case CONSTANT:
                  return new JavaConstantDataSource(data);
               default:
                  return null;
            }
         }
      }
   }

   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      if (this.getName() != null) {
         data.put("NAME", this.getName());
      }

      if (this.getDescription() != null) {
         data.put("DESCRIPTION", this.getDescription());
      }

      if (this.getSourceType() != null) {
         data.put("TYPE", this.getSourceType());
      }

      if (this.getDataType() != null) {
         data.put("DATA_TYPE", this.getDataType().getName());
      }

      return data;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   public Object clone() throws CloneNotSupportedException {
      return this.clone();
   }

   // $VF: synthetic method
   // $VF: bridge method
   public com.zoho.waf.instrumentation.config.datasource.JavaDataSource clone() throws CloneNotSupportedException {
      return this.clone();
   }
}
