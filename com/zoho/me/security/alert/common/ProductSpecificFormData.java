package com.zoho.me.security.alert.common;

import java.net.URLEncoder;
import java.util.Enumeration;
import java.util.Properties;
import org.json.JSONArray;
import org.json.JSONObject;

public class ProductSpecificFormData {
   private String installationID = null;
   private JSONObject records = null;

   public ProductSpecificFormData() {
      this.installationID = Config.getInstance().getInstallationID();
      this.records = new JSONObject();
   }

   public void addRecord(String formName, Properties row) {
      try {
         JSONObject record = new JSONObject();
         if (this.installationID != null) {
            record.put("installationid", this.installationID);
         }

         Enumeration en = row.propertyNames();

         while (en.hasMoreElements()) {
            String fieldName = (String)en.nextElement();
            record.put(fieldName, URLEncoder.encode(row.get(fieldName).toString(), "UTF-8"));
         }

         if (this.records.isNull(formName)) {
            this.records.put(formName, new JSONArray().put(record));
         } else {
            this.records.getJSONArray(formName).put(record);
         }
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public JSONObject getAllRecords() {
      return this.records;
   }

   public JSONArray getFormRecords(String formName) {
      return this.records.getJSONArray(formName);
   }
}
