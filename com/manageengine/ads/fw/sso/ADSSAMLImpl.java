package com.manageengine.ads.fw.sso;

import com.manageengine.ads.fw.common.util.FileUtil;
import com.manageengine.ads.fw.iamapps.handler.sso.idpauth.SAMLIDPAuthHandler;
import com.manageengine.ads.fw.iamapps.interfaces.SAMLInterface;
import com.manageengine.ads.fw.util.ADSObjectBuilder;
import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.ads.fw.util.StrUtil;
import java.io.File;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.ServletContext;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONObject;

public class ADSSAMLImpl implements SAMLInterface {
   protected static Logger logger = Logger.getLogger("ADSLogger");
   public static final Long LOGIN_AUTH_MODE_BIT = 1L;

   @Override
   public void logout(HttpServletRequest request, HttpServletResponse response) {
      try {
         HttpSession session = request.getSession(false);
         session.invalidate();
      } catch (Exception var4) {
         logger.log(Level.INFO, "Error in Invalidating Server  : " + var4.getMessage());
      }
   }

   @Override
   public void samlMFADispatch(HttpServletRequest request, HttpServletResponse response, ServletContext context) throws Exception {
   }

   @Override
   public void samlLoginDispatch(HttpServletRequest request, HttpServletResponse response) throws Exception {
      String authRuleName = SAMLIDPAuthHandler.getAuthParamValue("AUTH_RULE");
      String userName = (String)request.getSession().getAttribute("SAML_USER_NAME");
      request.setAttribute("j_username", userName);
      request.setAttribute("j_password", "******");
      request.setAttribute("AUTHRULE_NAME", authRuleName);
      request.setAttribute("IS_SAML_LOGIN", "true");
      request.getRequestDispatcher("/adsf/jsp/common/LoginFormSubmit.jsp").forward(request, response);
   }

   @Override
   public String getProductAccessUrl() {
      String accessUrl = "";

      try {
         if (CommonUtil.getProductParamValue("SAML_CUSTOM_URL") != null) {
            JSONObject customUrlProps = SAMLIDPAuthHandler.getCustomServerUrl();
            accessUrl = customUrlProps.optString("serverURL");
         } else {
            accessUrl = ADSObjectBuilder.getInstance().getProductDataProviderImpl().getProductAccessUrl(false);
         }
      } catch (Exception var3) {
         logger.log(Level.INFO, "Error in Getting ProductAccess Url : " + var3.getMessage());
      }

      return accessUrl;
   }

   public static String getSAMLLoginURL(HttpServletRequest request, Long authConfigId) {
      String samlRedirectUrl = null;

      try {
         String accessUrl = new ADSSAMLImpl().getProductAccessUrl();
         String relayState = accessUrl + SAMLIDPAuthHandler.getAuthParamValue("AUTH_LOGIN_URL");
         relayState = relayState + "/LOGIN_AUTH";
         JSONObject samlRequestProps = SAMLIDPAuthHandler.getIDPLoginUrl(LOGIN_AUTH_MODE_BIT, accessUrl, authConfigId, relayState);
         request.getSession().setAttribute(accessUrl, samlRequestProps.optString("IDP_SAML_REQUEST_ID", null));
         samlRedirectUrl = samlRequestProps.optString("SAML_REDIRECT_URL", null);
      } catch (Exception var6) {
         var6.printStackTrace();
      }

      return samlRedirectUrl;
   }

   @Override
   public boolean storeSAMLLogo(String fileName, File file) {
      boolean status = false;
      String path = CommonUtil.getProductParamValue("SAML_LOGO_LOCATION");
      if (path == null) {
         path = "webapps" + CommonUtil.getProductParamValue("PRODUCT_DEFAULT_DOCBASE_VALUE", File.separator + "ads");
      } else {
         path = path.replace("/", File.separator);
      }

      String dir = System.getProperty("server.home") + File.separator + path + File.separator + "images/saml_logos/";
      boolean isValidfileExtension = FileUtil.validateImageFileExtension(fileName, 5000L);
      if (!StrUtil.isEmpty(fileName) && isValidfileExtension) {
         try {
            com.manageengine.ads.fw.onpremise.util.FileUtil.storeFile(file, fileName, dir);
            status = true;
         } catch (Exception var8) {
            logger.log(Level.SEVERE, "Error in storeSAMLLogo : " + var8.getMessage());
         }
      }

      return status;
   }
}
