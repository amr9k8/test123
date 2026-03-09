package com.manageengine.adssp.server.selfservice.securelink;

import com.adventnet.sym.adsm.common.server.admin.PolicyHandler;
import com.manageengine.ads.fw.mail.MailHandler;
import com.manageengine.adssp.server.admin.AccessURLHandler;
import com.manageengine.adssp.server.admin.SecondaryAttributesHandler;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.notifications.PolicyNotifications;
import com.manageengine.adssp.server.selfservice.pss.PasswordSelfServiceConstants;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Hashtable;
import java.util.Iterator;
import java.util.Properties;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import org.apache.commons.codec.binary.Base32;
import org.json.JSONArray;
import org.json.JSONObject;

public class SendSecureLink implements PasswordSelfServiceConstants {
   static final Logger LOGGER = Logger.getLogger(SendSecureLink.class.getName());
   private static final char[] HEX = new char[]{'0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'};

   public static boolean validateLink(HttpServletRequest request, JSONObject props) {
      try {
         String operation = props.optString("OPERATION");
         JSONObject jobj = SecureLinkHandler.getSecureLinkParams(request.getParameter("Token"), operation);
         Long expiryTime = Long.parseLong((String)jobj.get("EXPIRY_TIME"));
         return System.currentTimeMillis() <= expiryTime;
      } catch (Exception var5) {
         var5.printStackTrace();
         return false;
      }
   }

   public static String sendSecureLink(JSONObject details) {
      StringBuffer secureLink = null;
      String mailStatus = "error";
      ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle();

      try {
         if (!MailHandler.isMailConfigured()) {
            return mailStatus;
         }

         String userName = details.optString("DOMAIN_USER_NAME", null);
         String domainName = details.optString("DOMAIN_NAME", null);
         String operation = details.optString("OPERATION", null);
         Long loginId = ADSSPUserHandler.getLoginId(userName, domainName);
         String token = sha512Hex(String.valueOf(loginId), String.valueOf(System.currentTimeMillis()), SendSecureLink.Generator.RandomCode.generate());
         JSONObject data = new JSONObject();
         data.put("LOGIN_ID", loginId);
         data.put("KEY", token);
         data.put("OPERATION", operation);
         data.put("PARAMS", details);
         data.put("EXPIRY", 30);
         data.put("EXPIRY_TIME", (long)((float)System.currentTimeMillis() + getSecureLinkExpireTime() * 60.0F * 1000.0F));
         SecureLinkHandler.setSecureLinkParams(data);
         token = URLEncoder.encode(token);
         secureLink = new StringBuffer(AccessURLHandler.getAccessURL());
         secureLink.append("/accounts/secureLink?operation=" + operation + "&Token=" + token);
         ArrayList attrList = new ArrayList();
         ArrayList mailAttributes = SecondaryAttributesHandler.getAttributes(domainName, "MAIL");
         attrList.addAll(mailAttributes);
         attrList.add("name");
         attrList.add("objectGUID");
         ArrayList mailIds = new ArrayList();
         Properties mailDetails = new Properties();
         Properties userProp = UserUtil.getObjValList(userName, DomainHandler.getConfiguredValues(domainName, new Long(1L)), attrList);
         Boolean notifyAll = "true".equals(ADSSPPersUtil.getSyMParameter("NOTIFY_SECONDARY"));

         for (int i = 0; i < mailAttributes.size(); i++) {
            String mail = (String)mailAttributes.get(i);
            ArrayList mailList = (ArrayList)userProp.get(mail);
            if (mailList != null) {
               for (int j = 0; j < mailList.size(); j++) {
                  String email = (String)mailList.get(j);
                  if (StringUtil.isValidEmailID(email)) {
                     mailIds.add(email);
                     if (!notifyAll) {
                        break;
                     }
                  }
               }
            }
         }

         JSONArray secMailIds = UserUtil.getMailMobileData(loginId, "MAIL", false);

         for (int ix = 0; ix < secMailIds.length(); ix++) {
            JSONObject email = secMailIds.getJSONObject(ix);
            if (StringUtil.isValidEmailID(email.optString("REGISTERED_CONTACT_VALUE"))) {
               mailIds.add(email.optString("REGISTERED_CONTACT_VALUE"));
            }
         }

         mailDetails.put("mail", mailIds);
         mailDetails.put("secMail", secMailIds);
         mailDetails.put("notifySecondary", notifyAll);
         mailDetails.put("nId", "4");
         mailDetails.put("domainName", domainName);
         mailDetails.put("samAccountName", userName);
         mailDetails.put("sendVia", "MAIL");
         mailDetails.put("name", ((ArrayList)userProp.get("name")).get(0));
         mailDetails.put("objectGUID", ((ArrayList)userProp.get("objectGUID")).get(0));
         mailDetails.put("IS_CONTACT_EMPTY", String.valueOf(mailIds.isEmpty() && secMailIds.isEmpty()));
         mailDetails.put("IS_CC_ADDRESS_REQUIRED", false);
         if (operation.equalsIgnoreCase("reset")) {
            mailDetails.put("subject", rb.getString("adssp.workflow.text.reset_secure_link_subject"));
            mailDetails.put("mailText", MessageFormat.format(rb.getString("adssp.workflow.text.reset_secure_link"), userName, secureLink.toString()));
         } else {
            if (!operation.equalsIgnoreCase("unlock")) {
               return "false";
            }

            mailDetails.put("subject", rb.getString("adssp.workflow.text.unlock_secure_link_subject"));
            mailDetails.put("mailText", MessageFormat.format(rb.getString("adssp.workflow.text.unlock_secure_link"), userName, secureLink.toString()));
         }

         Hashtable policyHash = PolicyHandler.checkPermission(domainName, userName);
         Long policyId = (Long)policyHash.get("policyId");
         if (policyId != null) {
            mailDetails.put("policyId", policyId);
         }

         mailStatus = PolicyNotifications.sendVCMailNotification(mailDetails);
      } catch (Exception var21) {
         var21.printStackTrace();
      }

      return mailStatus;
   }

   public static String getSecureLink(JSONObject props) {
      StringBuffer secureLink = null;

      try {
         Long loginId = props.getLong("LOGIN_ID");
         String operation = props.optString("OPERATION", null);
         JSONObject param = new JSONObject();
         Iterator<String> i = props.keys();

         while (i.hasNext()) {
            String key = i.next();
            param.put(key, props.get(key));
         }

         String token = sha512Hex(String.valueOf(loginId), String.valueOf(System.currentTimeMillis()), SendSecureLink.Generator.RandomCode.generate());
         JSONObject data = new JSONObject();
         data.put("LOGIN_ID", loginId);
         data.put("KEY", token);
         data.put("OPERATION", operation);
         data.put("PARAMS", param);
         data.put("EXPIRY", 30);
         data.put("EXPIRY_TIME", (long)((float)System.currentTimeMillis() + getSecureLinkExpireTime() * 60.0F * 1000.0F));
         SecureLinkHandler.setSecureLinkParams(data);
         String var9 = URLEncoder.encode(token);
         secureLink = new StringBuffer(AccessURLHandler.getAccessURL());
         secureLink.append("/accounts/secureLink?operation=" + operation + "&Token=" + var9);
      } catch (Exception var7) {
         var7.printStackTrace();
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

   public static float getSecureLinkExpireTime() {
      return ADSSPPersUtil.getSyMParameter("SECURE_LINK_EXPIRY_TIME") != null
            && !(Float.valueOf(ADSSPPersUtil.getSyMParameter("SECURE_LINK_EXPIRY_TIME")) <= 0.0F)
         ? Float.valueOf(ADSSPPersUtil.getSyMParameter("SECURE_LINK_EXPIRY_TIME"))
         : 30.0F;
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
