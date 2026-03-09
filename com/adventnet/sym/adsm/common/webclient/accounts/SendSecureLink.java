package com.adventnet.sym.adsm.common.webclient.accounts;

import com.adventnet.persistence.Row;
import com.adventnet.sym.adsm.common.server.DomainHandler;
import com.adventnet.sym.adsm.common.server.admin.AdminHandler;
import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.adventnet.sym.adsm.common.server.admin.SecondaryAttributesHandler;
import com.adventnet.sym.adsm.common.server.admin.authentication.ADMPUserHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.mobile.MobileUtil;
import com.adventnet.sym.adsm.common.server.selfservice.SecureLinkHandler;
import com.adventnet.sym.adsm.common.server.util.APCUtil;
import com.adventnet.sym.adsm.common.server.util.ServerUtil;
import com.adventnet.sym.adsm.common.server.util.StrUtil;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.adventnet.sym.adsm.common.webclient.api.passwordselfservice.PSSConstants;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.codec.binary.Base32;
import org.apache.struts.validator.DynaValidatorForm;
import org.json.JSONObject;

public class SendSecureLink implements PSSConstants {
   static final Logger LOGGER = Logger.getLogger(SendSecureLink.class.getName());
   private static final char[] HEX = new char[]{'0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'};

   public static ArrayList validateLink(HttpServletRequest request, DynaValidatorForm bean) {
      ArrayList forwardList = (ArrayList)bean.get("FORWARDLIST");
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);

      try {
         String forward = "SessionExpire";
         Long loginId = (Long)bean.get("LOGIN_ID");
         Long policyId = (Long)bean.get("POLICY_ID");
         String operation = (String)bean.get("OPERATION");
         JSONObject userObj = new JSONObject();
         UserUtil.getUserDetailsFromLoginId(loginId, new String[]{"DOMAINNAME", "NAME"}, userObj);
         if (userObj.length() < 0 || !UserUtil.isUserExistInDomain(userObj.optString("NAME"), userObj.optString("DOMAINNAME"))) {
            LOGGER.log(Level.INFO, "User is not availble in the product or domain ");
            forwardList.clear();
            forwardList = ValidationUtil.getForwardPage("no", operation);
            request.setAttribute("statusMessage", "adssp.reset_unlock.accounts.username.error_invalid_not_enrolled");
            return forwardList;
         }

         JSONObject jobj = SecureLinkHandler.getSecureLinkParams(request);
         Long expiryTime = Long.parseLong((String)jobj.get("EXPIRY_TIME"));
         String ua = request.getHeader("User-Agent").toLowerCase();
         if (System.currentTimeMillis() > expiryTime) {
            forwardList.clear();
            if (MobileUtil.isUserAgentMobile(ua)) {
               forward = "mSessionExpiry";
            }

            forwardList.add(forward);
            request.setAttribute("TokenExpire", "true");
            request.setAttribute("Operation", operation);
            return forwardList;
         }

         ArrayList colNames = new ArrayList();
         colNames.add("SEND_AUTO_GEN_PWD");
         Hashtable colValues = APCUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
         String sendAutoGenPwd = (String)colValues.get("SEND_AUTO_GEN_PWD");
         if (operation.equalsIgnoreCase("reset") && sendAutoGenPwd.equals("1") && forwardList.get(0).equals("ResetPassword")) {
            String status = ValidationUtil.sendAutoGenPwd(request, bean);
            if (status.equalsIgnoreCase("success")) {
               forwardList.remove("ResetPassword");
               ValidationUtil.resetBean(bean, operation);
               SecureLinkHandler.clearSecureLink(bean);
            }
         }
      } catch (Exception var16) {
         var16.printStackTrace();
      }

      return forwardList;
   }

   public static String sendSecureLink(JSONObject details) {
      StringBuffer secureLink = null;
      String mailStatus = "error";
      AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();

      try {
         String mailServer = ServerUtil.getMailServerSettings().getProperty("MAIL_SERVER");
         if (mailServer == null || mailServer.equalsIgnoreCase("")) {
            return mailStatus;
         }

         String userName = details.optString("USERNAME", null);
         String domainName = details.optString("DOMAIN_NAME", null);
         String operation = details.optString("OPERATION", null);
         Long loginId = ADMPUserHandler.getLoginId(userName, domainName);
         details.put("LOGIN_ID", loginId);
         String token = sha512Hex(String.valueOf(loginId), String.valueOf(System.currentTimeMillis()), SendSecureLink.Generator.RandomCode.generate());
         Long policyId = 0L;
         Hashtable policyDetails = PolicyHandler.checkPermission(domainName, userName);
         if ((Boolean)policyDetails.get("status")) {
            policyId = (Long)policyDetails.get("policyId");
            Hashtable polDetails = PolicyHandler.getDefaultDomainPolicy(policyId);
            Row policyConfig = (Row)polDetails.get("policyConfig");
            Boolean isRPAllowed = Boolean.parseBoolean((String)policyConfig.get("RESET_PASSWORD"));
            Boolean isUAAllowed = Boolean.parseBoolean((String)policyConfig.get("UNLOCK_ACCOUNT"));
            if (operation.equalsIgnoreCase("reset") && !isRPAllowed) {
               return "adssp.reset_unlock.accounts.rp_ua.permission_denied_contact_admin";
            }

            if (operation.equalsIgnoreCase("unlock") && !isUAAllowed) {
               return "adssp.reset_unlock.accounts.rp_ua.permission_denied_contact_admin";
            }

            details.put("POLICY_ID", policyId);
            details.put("IS_RETRY_ENABLED", AdvancedPolicyHandler.getRequiredPCValue(policyId, "ENABLE_RETRY", "SSPSecurity"));
            ArrayList colNames = new ArrayList();
            colNames.add("HIDE_CAPTCHA_RU");
            colNames.add("SESSION_EXPIRY_TIME");
            Hashtable colValues = APCUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
            details.put("HIDE_CAPTCHA_RU", (String)colValues.get("HIDE_CAPTCHA_RU"));
            String sesExpTime = (String)colValues.get("SESSION_EXPIRY_TIME");
            details.put("SESSION_EXPIRY_TIME", sesExpTime);
         }

         JSONObject data = new JSONObject();
         data.put("LOGIN_ID", loginId);
         data.put("KEY", token);
         data.put("OPERATION", operation);
         data.put("PARAMS", details);
         data.put("EXPIRY", 30);
         data.put("EXPIRY_TIME", System.currentTimeMillis() + getSecureLinkExpireTime());
         SecureLinkHandler.setSecureLinkParams(data);
         token = URLEncoder.encode(token);
         secureLink = new StringBuffer(AdminHandler.getAccessURL());
         secureLink.append("/accounts/SecureLink?operation=" + operation + "&Token=" + token);
         ArrayList attrList = new ArrayList();
         ArrayList mailAttributes = SecondaryAttributesHandler.getAttributes(domainName, "MAIL");
         attrList.addAll(mailAttributes);
         attrList.add("name");
         attrList.add("objectGUID");
         ArrayList mailIds = new ArrayList();
         Properties mailDetails = new Properties();
         Properties userProp = UserUtil.getObjValList(userName, DomainHandler.getConfiguredValues(domainName, new Long(1L)), attrList);
         Boolean notifyAll = "true".equals(ADSMPersUtil.getSyMParameter("NOTIFY_SECONDARY"));

         for (int i = 0; i < mailAttributes.size(); i++) {
            String mail = (String)mailAttributes.get(i);
            ArrayList mailList = (ArrayList)userProp.get(mail);
            if (mailList != null) {
               for (int j = 0; j < mailList.size(); j++) {
                  String email = (String)mailList.get(j);
                  if (StrUtil.isValidEmailID(email)) {
                     mailIds.add(email);
                     if (!notifyAll) {
                        break;
                     }
                  }
               }
            }
         }

         ArrayList secMailIds = UserUtil.getUserSecondaryMailIds(userName, domainName);

         for (int ix = 0; ix < secMailIds.size(); ix++) {
            String email = (String)secMailIds.get(ix);
            if (StrUtil.isValidEmailID(email)) {
               mailIds.add(email);
            }
         }

         mailDetails.put("mail", mailIds);
         mailDetails.put("policyId", policyId);
         mailDetails.put("secMail", secMailIds);
         mailDetails.put("notifySecondary", notifyAll);
         mailDetails.put("nId", "4");
         mailDetails.put("domainName", domainName);
         mailDetails.put("samAccountName", userName);
         mailDetails.put("sendVia", "MAIL");
         mailDetails.put("name", ((ArrayList)userProp.get("name")).get(0));
         mailDetails.put("objectGUID", ((ArrayList)userProp.get("objectGUID")).get(0));
         mailDetails.put("subject", rb.getString("adssp.workflow.text." + operation.toLowerCase() + "_secure_link_subject"));
         mailDetails.put(
            "mailText", MessageFormat.format(rb.getString("adssp.workflow.text." + operation.toLowerCase() + "_secure_link"), userName, secureLink.toString())
         );
         mailDetails.put("IS_CC_ADDRESS_REQUIRED", false);
         mailStatus = PolicyNotifications.sendVCMailNotification(mailDetails);
      } catch (Exception var24) {
         var24.printStackTrace();
      }

      return mailStatus;
   }

   public static String getSecureLink(HttpServletRequest request, DynaValidatorForm bean) {
      StringBuffer secureLink = null;

      try {
         Long loginId = (Long)bean.get("LOGIN_ID");
         String operation = (String)bean.get("OPERATION");
         JSONObject param = new JSONObject();

         for (String key : bean.getMap().keySet()) {
            param.put(key, bean.get(key));
         }

         String token = sha512Hex(String.valueOf(loginId), String.valueOf(System.currentTimeMillis()), SendSecureLink.Generator.RandomCode.generate());
         JSONObject data = new JSONObject();
         data.put("LOGIN_ID", loginId);
         data.put("KEY", token);
         data.put("OPERATION", operation);
         data.put("PARAMS", param);
         data.put("EXPIRY", 30);
         data.put("EXPIRY_TIME", System.currentTimeMillis() + getSecureLinkExpireTime());
         SecureLinkHandler.setSecureLinkParams(data);
         token = URLEncoder.encode(token);
         secureLink = new StringBuffer(AdminHandler.getAccessURL());
         secureLink.append("/accounts/SecureLink?operation=" + operation + "&Token=" + token);
      } catch (Exception var9) {
         var9.printStackTrace();
      }

      return secureLink.toString();
   }

   public static synchronized String sha512Hex(String... inputs) throws Exception {
      MessageDigest md = MessageDigest.getInstance("SHA-512");

      for (String input : inputs) {
         md.update(input.getBytes("UTF-8"));
      }

      byte[] b = md.digest();
      return BASE16_ENCODE(b);
   }

   public static String BASE16_ENCODE(byte[] input) {
      char[] b16 = new char[input.length * 2];
      int i = 0;

      for (byte c : input) {
         int low = c & 15;
         int high = (c & 240) >> 4;
         b16[i++] = HEX[high];
         b16[i++] = HEX[low];
      }

      return new String(b16);
   }

   public static String BASE32_ENCODE(byte[] input) {
      Base32 base32 = new Base32();
      return base32.encodeAsString(input);
   }

   public static long getSecureLinkExpireTime() {
      int expiryTimeinMinutes = 30;
      if (ADSMPersUtil.getSyMParameter("SECURE_LINK_EXPIRY_TIME") != null && Integer.valueOf(ADSMPersUtil.getSyMParameter("SECURE_LINK_EXPIRY_TIME")) > 0) {
         expiryTimeinMinutes = Integer.valueOf(ADSMPersUtil.getSyMParameter("SECURE_LINK_EXPIRY_TIME")) * 60;
      }

      return convertMinutesToMillis(expiryTimeinMinutes);
   }

   private static long convertMinutesToMillis(int expiryTimeinMinutes) {
      return expiryTimeinMinutes * 60 * 1000;
   }

   public static enum Generator {
      RandomCode(22, "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789");

      private int length = 0;
      private String charset = null;

      private Generator(int len, String cset) {
         this.length = len;
         this.charset = cset;
      }

      public String generate() {
         int len = this.length;

         SecureRandom random;
         try {
            random = SecureRandom.getInstance("SHA1PRNG", "SUN");
         } catch (Exception var6) {
            SendSecureLink.LOGGER.log(Level.WARNING, "Exception at SecureRandom for Generator. So initializing with default provider ", (Throwable)var6);
            random = new SecureRandom();
         }

         if (this.charset == null) {
            int byteSize = len * 5 / 8;
            byte[] secretKeyInBytes = new byte[byteSize];
            random.nextBytes(secretKeyInBytes);
            return SendSecureLink.BASE32_ENCODE(secretKeyInBytes);
         } else {
            StringBuilder sb = new StringBuilder();

            for (int i = 0; i < len; i++) {
               int pos = random.nextInt(this.charset.length());
               sb.append(this.charset.charAt(pos));
            }

            return sb.toString();
         }
      }
   }
}
