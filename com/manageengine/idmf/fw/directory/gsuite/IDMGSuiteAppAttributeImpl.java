package com.manageengine.idmf.fw.directory.gsuite;

import com.manageengine.idmf.fw.iamapps.server.impl.IDMAbstractAppAttributeImpl;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.json.JSONObject;

public class IDMGSuiteAppAttributeImpl extends IDMAbstractAppAttributeImpl {
   private static final Logger LOGGER = Logger.getLogger(IDMGSuiteAppAttributeImpl.class.getName());
   public static final String TAG_NAME = "GSuite";

   @Override
   public String getDirectoryTagName() {
      return "GSuite";
   }

   @Override
   public JSONObject getDefReqSAMLRespAttributes() {
      JSONObject defaultAttributeList = new JSONObject();

      try {
         defaultAttributeList.put("sn", "FAMILY_NAME");
         defaultAttributeList.put("givenName", "GIVEN_NAME");
         defaultAttributeList.put("mail", "PRIMARY_EMAIL");
      } catch (Exception var3) {
         LOGGER.log(Level.SEVERE, "Exception :: ", (Throwable)var3);
      }

      return defaultAttributeList;
   }
}
