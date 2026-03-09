package com.zoho.waf.agent.resource;

import com.zoho.waf.util.HashCodeUtil;
import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public abstract class AppResource {
   private AppResource.RESOURCE_TYPE type;
   protected String name;

   public AppResource(String name, AppResource.RESOURCE_TYPE type) {
      this.name = name;
      this.type = type;
   }

   public AppResource(DataFormat data) {
      this.name = data.getString("NAME");
      this.type = AppResource.RESOURCE_TYPE.valueOf(data.getString("TYPE"));
   }

   public String getName() {
      return this.name;
   }

   public AppResource.RESOURCE_TYPE getResourceType() {
      return this.type;
   }

   @Override
   public int hashCode() {
      return HashCodeUtil.hash(this.getResourceType().name());
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (obj == null) {
         return false;
      } else if (this.getClass() != obj.getClass()) {
         return false;
      } else {
         AppResource other = (AppResource)obj;
         return this.type == other.type;
      }
   }

   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = formatter.newInstance();
      data.put("NAME", this.getName());
      data.put("TYPE", this.getResourceType().name());
      return data;
   }

   public static <R extends AppResource> R getInstance(DataFormat data) {
      String typeStr = data.getString("TYPE");
      AppResource.RESOURCE_TYPE type = AppResource.RESOURCE_TYPE.valueOf(typeStr);
      switch (type) {
         case DB:
            return (R)(new DBResource(data));
         case FILE:
            return (R)(new DiskFileResource(data));
         case API:
            return AppAPIResource.getInstance(data);
         default:
            return null;
      }
   }

   public static enum RESOURCE_TYPE {
      DB,
      FILE,
      API;

      // $VF: synthetic method
      private static AppResource.RESOURCE_TYPE[] $values() {
         return new AppResource.RESOURCE_TYPE[]{DB, FILE, API};
      }
   }
}
