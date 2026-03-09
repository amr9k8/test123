package com.zoho.waf.agent;

import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.DataFormattable;
import com.zoho.waf.util.format.FormatFactory;

public class WAFConfiguration implements DataFormattable {
   public static final String NAME = "NAME";
   public static final String VALUE = "VALUE";
   private static final String DESCRIPTION = "DESCRIPTION";
   private String name;
   private String value;
   private String description;

   public WAFConfiguration(String name, String value, String description) {
      this.name = name;
      this.value = value;
      this.description = description;
   }

   public WAFConfiguration(DataFormat object) {
      this.name = object.getString("NAME");
      this.value = object.getString("VALUE");
      this.description = object.getString("DESCRIPTION");
   }

   public String getValue() {
      return this.value;
   }

   public String getName() {
      return this.name;
   }

   public String getDescription() {
      return this.description;
   }

   @Override
   public DataFormat getData(FormatFactory format) {
      DataFormat data = format.newInstance();
      data.put("NAME", this.getName());
      data.put("DESCRIPTION", this.getDescription());
      data.put("VALUE", this.getValue());
      return data;
   }
}
