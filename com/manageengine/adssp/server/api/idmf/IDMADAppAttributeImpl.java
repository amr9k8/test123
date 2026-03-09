package com.manageengine.adssp.server.api.idmf;

import com.manageengine.idmf.fw.iamapps.server.impl.IDMAbstractAppAttributeImpl;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONException;
import org.json.JSONObject;

public class IDMADAppAttributeImpl extends IDMAbstractAppAttributeImpl {
   private static final Logger LOGGER = Logger.getLogger(IDMADAppAttributeImpl.class.getName());
   public static final String TAG_NAME = "ActiveDirectory";

   public String getDirectoryTagName() {
      return "ActiveDirectory";
   }

   public JSONObject getDefReqSAMLRespAttributes() {
      JSONObject defaultADAttributeList = new JSONObject();

      try {
         defaultADAttributeList.put("last_name", "sn");
         defaultADAttributeList.put("first_name", "givenName");
         defaultADAttributeList.put("mail", "mail");
      } catch (JSONException var3) {
         LOGGER.log(Level.INFO, "Exception :: ", (Throwable)var3);
      }

      return defaultADAttributeList;
   }
}
