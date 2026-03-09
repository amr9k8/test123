package com.manageengine.idmf.fw.directory.zendesk;

import com.manageengine.idmf.fw.iamapps.server.impl.IDMAbstractAppAttributeImpl;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IDMZendeskAppAttributeImpl extends IDMAbstractAppAttributeImpl {
   private static final Logger LOGGER = Logger.getLogger(IDMZendeskAppAttributeImpl.class.getName());
   public static final String TAG_NAME = "Zendesk";

   @Override
   public String getDirectoryTagName() {
      return "Zendesk";
   }

   @Override
   public JSONObject getDefReqSAMLRespAttributes() {
      JSONObject defaultAttributeList = new JSONObject();

      try {
         defaultAttributeList.put("sn", "USER_NAME");
         defaultAttributeList.put("givenName", "USER_NAME");
         defaultAttributeList.put("mail", "EMAIL");
      } catch (Exception var3) {
         LOGGER.log(Level.INFO, "Exception :: ", (Throwable)var3);
      }

      return defaultAttributeList;
   }
}
