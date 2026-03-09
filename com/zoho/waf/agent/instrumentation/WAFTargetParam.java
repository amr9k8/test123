package com.zoho.waf.agent.instrumentation;

import com.zoho.waf.agent.instrumentation.datasource.JavaDataSource;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class WAFTargetParam implements Cloneable {
   private String name;
   private JavaDataSource dataSource;

   public WAFTargetParam(String name, JavaDataSource dataSource) {
      this.name = name;
      this.dataSource = dataSource;
   }

   public WAFTargetParam(DataFormat data) {
      this.name = data.getString("NAME");
      this.dataSource = JavaDataSource.getInstance(data.getFirstChildAsFormat("DATA_SOURCE"));
   }

   public String getName() {
      return this.name;
   }

   public JavaDataSource getDataSource() {
      return this.dataSource;
   }

   protected WAFTargetParam clone() throws CloneNotSupportedException {
      return (WAFTargetParam)super.clone();
   }

   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      if (this.getName() != null) {
         data.put("NAME", this.getName());
      }

      if (this.getDataSource() != null) {
         data.putChildViaFormat("DATA_SOURCE", this.getDataSource().getData(formatter));
      }

      return data;
   }

   // $VF: synthetic method
   // $VF: bridge method
   @Override
   protected Object clone() throws CloneNotSupportedException {
      return this.clone();
   }
}
