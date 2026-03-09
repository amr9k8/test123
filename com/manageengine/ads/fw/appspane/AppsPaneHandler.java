package com.manageengine.ads.fw.appspane;

import com.adventnet.persistence.DataObject;
import com.adventnet.persistence.Row;
import com.manageengine.ads.fw.common.db.util.DBUtilHandler;
import com.manageengine.ads.fw.common.util.StringUtil;
import com.manageengine.ads.fw.db.util.DBUtil;
import com.manageengine.ads.fw.sso.cookie.Ticket;
import com.manageengine.ads.fw.sso.cookie.TicketHandler;
import com.manageengine.ads.fw.util.CommonUtil;
import java.security.spec.AlgorithmParameterSpec;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import org.apache.commons.codec.binary.Base64;
import org.json.JSONObject;

public class AppsPaneHandler {
   private static Logger out = Logger.getLogger("ADSLogger");
   public static final String ADS_SECURITY_TOKEN = "ADS_SECURITY_TOKEN";

   public static String getParentApp() {
      return CommonUtil.getParentAppName();
   }

   public static boolean isSingleConsoleEnabled() {
      return CommonUtil.getProductName().equals(getParentApp()) ? true : "true".equalsIgnoreCase(CommonUtil.getCentralizedSettings("SINGLE_CONSOLE"));
   }

   public static boolean saveSingleConsole(String isSingleConsoleEnabled) {
      boolean status = false;

      try {
         status = CommonUtil.setCentralizedSettings("SINGLE_CONSOLE", isSingleConsoleEnabled);
      } catch (Exception var3) {
         out.log(Level.INFO, "Exception in AppsPaneHandler: saveSingleConsole " + var3.getMessage());
      }

      return status;
   }

   public static String getSecurityToken(HttpServletRequest request) {
      String result = null;

      try {
         JSONObject securityToken = new JSONObject();
         securityToken.put("CUSTOM_SSO_APP_NAME", CommonUtil.getCookie(request, "CUSTOM_SSO_APP_NAME"));
         securityToken.put("CUSTOM_SSO_TICKET", CommonUtil.getCookie(request, "CUSTOM_SSO_TICKET"));
         securityToken.put("CUSTOM_SSO_APP_TAG_NAME", CommonUtil.getCookie(request, "CUSTOM_SSO_APP_TAG_NAME"));
         if (securityToken.length() > 0) {
            result = encrypt(securityToken.toString());
         }
      } catch (Exception var3) {
         out.log(Level.INFO, " ", (Throwable)var3);
      }

      return result;
   }

   @Deprecated
   private static String encrypt(String plainText) throws Exception {
      Cipher encryptionCypher = Cipher.getInstance("AES/CBC/PKCS5Padding");
      String password = "adssecurity#6789";
      SecretKeySpec secretKey = new SecretKeySpec(password.getBytes(), "AES");
      AlgorithmParameterSpec paramSpec = new IvParameterSpec(password.getBytes());
      encryptionCypher.init(1, secretKey, paramSpec);
      byte[] encryptedData = encryptionCypher.doFinal(plainText.getBytes());
      return Base64.encodeBase64URLSafeString(encryptedData);
   }

   public static String validateSecurityToken(String securityToken) {
      String result = null;

      try {
         JSONObject params = new JSONObject(securityToken);
         if (params.has("CUSTOM_SSO_TICKET")) {
            TicketHandler ticketHandler = TicketHandler.init();
            Ticket ticketObj = ticketHandler.getTicketFrmCache(params.optString("CUSTOM_SSO_TICKET", null));
            if (ticketObj != null && ticketObj.isValidTicket) {
               result = "success";
            }
         }
      } catch (Exception var5) {
         out.log(Level.INFO, " ", (Throwable)var5);
      }

      return result;
   }

   public static ArrayList getAppsPanePriority() {
      ArrayList<Long> list = new ArrayList<>();

      try {
         DataObject dataObject = DBUtilHandler.sortRows(Arrays.asList("ADSAppspanePriority"), null, "ADSAppspanePriority", "PRIORITY_ID", true);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("ADSAppspanePriority");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               Long pid = (Long)row.get("PRODUCT_ID");
               list.add(pid);
            }
         }
      } catch (Exception var5) {
         out.log(Level.FINE, " ", var5.getMessage());
      }

      return list;
   }

   public static void updateAppsPanePriority(ArrayList products) {
      try {
         HashMap<Long, Integer> productPriority = new HashMap<>();
         int priority = 1;

         for (int i = 0; i < products.size(); i++) {
            productPriority.put(Long.parseLong((String)products.get(i)), priority++);
         }

         DataObject dataObject = DBUtilHandler.sortRows(Arrays.asList("ADSAppspanePriority"), null, "ADSAppspanePriority", "PRIORITY_ID", true);
         if (!dataObject.isEmpty()) {
            Iterator it = dataObject.getRows("ADSAppspanePriority");

            while (it.hasNext()) {
               Row row = (Row)it.next();
               Long productId = (Long)row.get("PRODUCT_ID");
               int newPriority = 0;
               if (productPriority.containsKey(productId)) {
                  newPriority = productPriority.get(productId);
               } else {
                  newPriority = priority++;
               }

               row.set("PRIORITY_ID", newPriority);
               dataObject.updateRow(row);
            }

            CommonUtil.getPersistence().update(dataObject);
         }
      } catch (Exception var8) {
         out.log(Level.FINE, " ", var8.getMessage());
      }
   }

   public static void addAppspanePriority(long productId) {
      try {
         DataObject dataObject = CommonUtil.getPersistence().constructDataObject();
         Long highestPriority = DBUtil.getMaxValue("ADSAppspanePriority", "PRIORITY_ID", null);
         Row row = new Row("ADSAppspanePriority");
         row.set("PRODUCT_ID", productId);
         row.set("PRIORITY_ID", highestPriority + 1L);
         dataObject.addRow(row);
         CommonUtil.getPersistence().update(dataObject);
      } catch (Exception var5) {
         out.log(Level.FINE, " ", var5.getMessage());
      }
   }

   public static String appendAppsPaneParams(String redirectUrl, HttpSession session) {
      String appsPaneProductName = (String)session.getAttribute("APPSPANE_PRODUCT_NAME");
      String reverseProxyTagName = (String)session.getAttribute("REVERSE_PROXY_TAG_NAME");
      if (!StringUtil.isNullOrEmpty(appsPaneProductName) && !CommonUtil.getProductName().equals(appsPaneProductName)) {
         redirectUrl = redirectUrl + (redirectUrl.contains("?") ? "&" : "?") + "APPSPANE_PRODUCT_NAME=" + appsPaneProductName;
         if (!StringUtil.isNullOrEmpty(reverseProxyTagName)) {
            redirectUrl = redirectUrl + "&REVERSE_PROXY_TAG_NAME=" + reverseProxyTagName;
         }
      }

      return redirectUrl;
   }
}
