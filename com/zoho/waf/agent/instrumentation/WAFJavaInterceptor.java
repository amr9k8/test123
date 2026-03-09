package com.zoho.waf.agent.instrumentation;

import com.zoho.waf.agent.instrumentation.datasource.JavaDataSource;
import com.zoho.waf.agent.instrumentation.util.WAFInstrumentUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class WAFJavaInterceptor implements com.zoho.waf.instrumentation.config.WAFJavaInterceptor {
   private String name;
   private String description;
   private Class<?> interceptorClass;
   private List<WAFTargetParam> params;
   private Map<String, JavaDataSource> paramMap;

   public WAFJavaInterceptor(String name, Class<?> interceptorClass) {
      this.name = name;
      this.interceptorClass = interceptorClass;
   }

   public WAFJavaInterceptor(DataFormat data) {
      this.name = data.getString("INTERCEPTOR");
      this.description = data.getString("DESCRIPTION");
      this.interceptorClass = WAFInstrumentUtil.classForName(data.getString("CLASS"), this.getClass().getClassLoader());
      Collection<DataFormat> paramDataList = data.getAllChildAsFormat("TARGET_PARAM");
      if (paramDataList != null) {
         this.params = new ArrayList<>();
         this.paramMap = new HashMap<>();

         for (DataFormat paramData : paramDataList) {
            WAFTargetParam param = new WAFTargetParam(paramData);
            this.params.add(param);
            this.paramMap.put(param.getName(), param.getDataSource());
         }
      }
   }

   public String getName() {
      return this.name;
   }

   public String getDescription() {
      return this.description;
   }

   public Class<?> getInterceptorClass() {
      return this.interceptorClass;
   }

   public void addParameter(String name, JavaDataSource dataField) {
      this.paramMap.put(name, dataField);
   }

   public Map<String, JavaDataSource> getParameters() {
      return this.paramMap;
   }

   public WAFJavaInterceptor clone() throws CloneNotSupportedException {
      return (WAFJavaInterceptor)super.clone();
   }

   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      if (this.getName() != null) {
         data.put("INTERCEPTOR", this.getName());
      }

      if (this.getDescription() != null) {
         data.put("DESCRIPTION", this.getDescription());
      }

      if (this.getInterceptorClass() != null) {
         data.put("CLASS", this.getInterceptorClass().getName());
      }

      if (this.params != null) {
         Collection<DataFormat> paramDataList = new ArrayList<>();

         for (WAFTargetParam param : this.params) {
            paramDataList.add(param.getData(formatter));
         }

         data.putChildViaFormat("TARGET_PARAM", paramDataList);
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
   public com.zoho.waf.instrumentation.config.WAFJavaInterceptor clone() throws CloneNotSupportedException {
      return this.clone();
   }
}
