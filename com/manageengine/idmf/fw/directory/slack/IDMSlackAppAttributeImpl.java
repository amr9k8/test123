package com.manageengine.idmf.fw.directory.slack;

import com.manageengine.idmf.fw.iamapps.server.impl.IDMAbstractAppAttributeImpl;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IDMSlackAppAttributeImpl extends IDMAbstractAppAttributeImpl {
   private static final Logger LOGGER = Logger.getLogger(IDMSlackAppAttributeImpl.class.getName());
   public static final String TAG_NAME = "Slack";

   @Override
   public String getDirectoryTagName() {
      return "Slack";
   }

   @Override
   public JSONObject getDefReqSAMLRespAttributes() {
      JSONObject defaultAttributeList = new JSONObject();

      try {
         defaultAttributeList.put("sn", "FIRST_NAME");
         defaultAttributeList.put("givenName", "LAST_NAME");
         defaultAttributeList.put("mail", "EMAIL");
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var3);
      }

      return defaultAttributeList;
   }
}
