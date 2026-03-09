package com.manageengine.ads.fw.common.credentials.handler;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.DBUtil;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONPropertyName;

public class CredentialType {
   private static final Logger LOGGER = Logger.getLogger(CredentialType.class.getName());
   String type;
   String handlerClass;
   String configTableName;

   @JSONPropertyName("AUTH_TYPE_NAME")
   public String getType() {
      return this.type;
   }

   @JSONPropertyName("HANDLER_CLASS")
   public String getHandlerClass() {
      return this.handlerClass;
   }

   @JSONPropertyName("CONFIG_TABLE_NAME")
   public String getConfigTableName() {
      return this.configTableName;
   }

   public CredentialType(String handlerClass, String configTableName, String type) {
      this.handlerClass = handlerClass;
      this.configTableName = configTableName;
      this.type = type;
   }

   public CredentialType(String type) {
      try {
         DataObject dataObject = DBUtil.getDataObject("ADSAuthCredentialTypes", "AUTH_TYPE_NAME", type);
         this.loadDBDetails(dataObject.getRow("ADSAuthCredentialTypes"));
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting credential handler instance", (Throwable)var3);
         throw new RuntimeException(var3.getMessage());
      }
   }

   public CredentialType(Long authTypeId) {
      try {
         DataObject dataObject = DBUtil.getDataObject("ADSAuthCredentialTypes", "AUTH_TYPE_ID", authTypeId);
         this.loadDBDetails(dataObject.getRow("ADSAuthCredentialTypes"));
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception occurred while getting credential handler instance", (Throwable)var3);
         throw new RuntimeException(var3.getMessage());
      }
   }

   public CredentialType(Row row) {
      this.loadDBDetails(row);
   }

   private void loadDBDetails(Row row) {
      this.handlerClass = (String)row.get("HANDLER_CLASS");
      this.configTableName = (String)row.get("CONFIG_TABLE_NAME");
      this.type = (String)row.get("AUTH_TYPE_NAME");
   }
}
