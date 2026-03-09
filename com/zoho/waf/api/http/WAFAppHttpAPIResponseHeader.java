package com.zoho.waf.api.http;

import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class WAFAppHttpAPIResponseHeader {
   public static final String TAG = "TAG";
   public static final String NAME = "NAME";
   public static final String VALUE = "VALUE";
   private String tag;
   private String name;
   private String value;

   public WAFAppHttpAPIResponseHeader(DataFormat data) {
      this.tag = data.getString("TAG");
      this.name = data.getString("NAME");
      this.value = data.getString("VALUE");
   }

   public String getTag() {
      return this.tag;
   }

   public String getName() {
      return this.name;
   }

   public String getValue() {
      return this.value;
   }

   public DataFormat getData(FormatFactory formatter) {
      DataFormat ro = formatter.newInstance();
      if (this.getTag() != null) {
         ro.put("TAG", this.getTag());
      }

      if (this.getName() != null) {
         ro.put("NAME", this.getName());
      }

      if (this.getValue() != null) {
         ro.put("VALUE", this.getValue());
      }

      return ro;
   }
}
