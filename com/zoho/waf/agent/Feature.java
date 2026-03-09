package com.zoho.waf.agent;

import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class Feature {
   private static final String NAME = "NAME";
   private static final String DESCRIPTION = "DESCRIPTION";
   private String name;
   private String desc;

   public Feature(DataFormat ro) {
      this.name = ro.getString("NAME");
      this.desc = ro.getString("DESCRIPTION");
   }

   public Feature(String name, String description) {
      this.name = name;
      this.desc = description;
   }

   public DataFormat updateData(DataFormat object) {
      return null;
   }

   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = formatter.newInstance();
      ro.put("NAME", this.name);
      ro.put("DESCRIPTION", this.desc);
      return ro;
   }

   public String getName() {
      return this.name;
   }
}
