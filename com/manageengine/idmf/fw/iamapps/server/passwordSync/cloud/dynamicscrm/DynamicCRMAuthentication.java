package com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.dynamicscrm;

import com.manageengine.idmf.fw.iamapps.server.interfaces.AuthenticationInterface;
import com.manageengine.idmf.fw.iamapps.server.passwordSync.cloud.office365.Office365Authentication;
import java.util.logging.Logger;
import org.json.JSONObject;

public class DynamicCRMAuthentication implements AuthenticationInterface {
   private static Logger logger = Logger.getLogger("IDMFLogger");
   public static String authMode = "OAuthVerification";

   @Override
   public boolean authenticate(JSONObject details) throws Exception {
      Office365Authentication office365Authentication = new Office365Authentication();
      return office365Authentication.authenticate(details);
   }
}
