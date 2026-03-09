package com.manageengine.idmf.fw.directory.salesforce;

import com.manageengine.idmf.fw.iamapps.server.impl.IDMAbstractAppAttributeImpl;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IDMSalesforceAppAttributeImpl extends IDMAbstractAppAttributeImpl {
   private static final Logger LOGGER = Logger.getLogger(IDMSalesforceAppAttributeImpl.class.getName());
   public static final String TAG_NAME = "Salesforce";

   @Override
   public String getDirectoryTagName() {
      return "Salesforce";
   }

   @Override
   public JSONObject getDefReqSAMLRespAttributes() {
      JSONObject defaultAttributeList = new JSONObject();

      try {
         defaultAttributeList.put("sn", "LAST_NAME");
         defaultAttributeList.put("givenName", "FIRST_NAME");
         defaultAttributeList.put("mail", "USERNAME");
      } catch (Exception var3) {
         LOGGER.log(Level.INFO, "Exception :: ", (Throwable)var3);
      }

      return defaultAttributeList;
   }
}
