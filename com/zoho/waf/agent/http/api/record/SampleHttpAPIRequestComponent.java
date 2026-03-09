package com.zoho.waf.agent.http.api.record;

import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class SampleHttpAPIRequestComponent {
   private static final String COMPONENT_NAME = "COMPONENT_NAME";
   private static final String COMPONENT_TYPE = "COMPONENT_TYPE";
   private static final String COMPONENT_VALUE = "COMPONENT_VALUE";
   private String componentName;
   private String componentValue;
   private String componetType;

   public SampleHttpAPIRequestComponent(String componentName, String componentValue, String componentType) {
      this.componentName = componentName;
      this.componentValue = componentValue;
      this.componetType = componentType;
   }

   public String getComponentName() {
      return this.componentName;
   }

   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      data.put("COMPONENT_NAME", this.componentName);
      data.put("COMPONENT_TYPE", this.componetType);
      data.put("COMPONENT_VALUE", this.componentValue);
      return data;
   }
}
