package com.manageengine.idmf.fw.directory.azure;

import com.manageengine.idmf.fw.iamapps.server.impl.IDMAbstractAppAttributeImpl;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IDMAzureAppAttributeImpl extends IDMAbstractAppAttributeImpl {
   private static final Logger LOGGER = Logger.getLogger(IDMAzureAppAttributeImpl.class.getName());
   public static final String TAG_NAME = "AzureActiveDirectory";

   @Override
   public String getDirectoryTagName() {
      return "AzureActiveDirectory";
   }

   @Override
   public JSONObject getDefReqSAMLRespAttributes() {
      JSONObject defaultAttributeList = new JSONObject();

      try {
         defaultAttributeList.put("sn", "LAST_NAME");
         defaultAttributeList.put("givenName", "FIRST_NAME");
         defaultAttributeList.put("mail", "USER_PRINCIPAL_NAME");
      } catch (Exception var3) {
         LOGGER.log(Level.INFO, "Exception :: ", (Throwable)var3);
      }

      return defaultAttributeList;
   }
}
