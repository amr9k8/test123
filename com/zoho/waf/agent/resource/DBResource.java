package com.zoho.waf.agent.resource;

import com.zoho.waf.util.format.DataFormat;
import com.zoho.waf.util.format.FormatFactory;

public class DBResource extends AppResource {
   private String tableName;

   public DBResource(String tableName) {
      super(tableName, AppResource.RESOURCE_TYPE.DB);
      this.tableName = tableName;
   }

   public DBResource(DataFormat data) {
      super(data);
      this.tableName = data.getString("TABLE_NAME");
   }

   public String getTableName() {
      return this.tableName;
   }

   @Override
   public DataFormat getData(FormatFactory formatter) {
      DataFormat data = super.getData(formatter);
      data.put("TABLE_NAME", this.getTableName());
      return data;
   }
}
