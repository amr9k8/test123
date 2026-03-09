package com.manageengine.adssp.server.configuration.mfa;

import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.mfa.util.RADIUSUtil;
import com.manageengine.adssp.server.util.CommonUtil;
import com.manageengine.adssp.server.util.UserUtil;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Properties;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.json.JSONArray;
import org.json.JSONObject;

public class RADIUSConfigHandler {
   public static final String RADIUS_TABLE_NAME = "SSPRadiusConfiguration";
   public static final String SUPPORTED_SERVER_PROTOCOL = "[\"PAP\",\"CHAP\",\"MSCHAP\",\"MSCHAP2\"]";
   public static final String SUPPORTED_AUTH_RETRIES = "[\"1\",\"2\",\"5\"]";
   public static final String SUPPORTED_TIME_OUT = "[\"5\",\"10\",\"15\",\"20\",\"30\",\"60\",\"90\",\"120\"]";
   public static final String SUPPORTED_RADIUS_USER_PREFIX_SUFIX = "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]";
   public static final String SUPPORTED_RADIUS_USER_PREFIX_SUFIX_LABEL = "[\"domain_dns_name\",\"domain_flat_name\",\"user_name\",\"DOMAIN_DNS_NAME\",\"DOMAIN_FLAT_NAME\",\"USER_NAME\",\"EMPTY\",\"userPrincipalName\"]";
   public static final String SUPPORTED_RADIUS_USER_INFIX = "[\"%\\\\%\",\"%@%\",\"%%\"]";
   public static final String SUPPORTED_RADIUS_USER_INFIX_LABEL = "[\"\\\\\",\"@\",\"EMPTY\"]";

   public static boolean setServerProps(Long authId, Long policyId, Long configId, JSONObject requestObject, HashMap<String, String> authBasedErrHandling) throws Exception {
      if (RADIUSUtil.isValidRadiusServer(requestObject, authBasedErrHandling)) {
         return MFAConfigurationHandler.setServerDetails(authId, policyId, configId, "SSPRadiusConfiguration", requestObject);
      } else {
         throw new Exception(
            authBasedErrHandling.get("adssp.admin.tfa.radius_server_invalid") != null
               ? authBasedErrHandling.get("adssp.admin.tfa.radius_server_invalid")
               : "adssp.admin.tfa.radius_server_invalid"
         );
      }
   }

   public static JSONObject getServerProps(Long policyId, Long authId) {
      JSONObject radiusProps = new JSONObject();

      try {
         radiusProps = MFAConfigurationHandler.getServerProps(authId, policyId, "SSPRadiusConfiguration");
         radiusProps.put("SUPPORTED_SERVER_PROTOCOL", new JSONArray("[\"PAP\",\"CHAP\",\"MSCHAP\",\"MSCHAP2\"]"));
         radiusProps.put("SUPPORTED_AUTH_RETRIES", new JSONArray("[\"1\",\"2\",\"5\"]"));
         radiusProps.put("SUPPORTED_TIME_OUT", new JSONArray("[\"5\",\"10\",\"15\",\"20\",\"30\",\"60\",\"90\",\"120\"]"));
         radiusProps.put(
            "SUPPORTED_RADIUS_USER_PREFIX_SUFIX",
            new JSONArray(
               "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]"
            )
         );
         radiusProps.put(
            "SUPPORTED_RADIUS_USER_PREFIX_SUFIX_LABEL",
            new JSONArray(
               "[\"domain_dns_name\",\"domain_flat_name\",\"user_name\",\"DOMAIN_DNS_NAME\",\"DOMAIN_FLAT_NAME\",\"USER_NAME\",\"EMPTY\",\"userPrincipalName\"]"
            )
         );
         radiusProps.put("SUPPORTED_RADIUS_USER_INFIX", new JSONArray("[\"%\\\\%\",\"%@%\",\"%%\"]"));
         radiusProps.put("SUPPORTED_RADIUS_USER_INFIX_LABEL", new JSONArray("[\"\\\\\",\"@\",\"EMPTY\"]"));
      } catch (Exception var4) {
         var4.printStackTrace();
      }

      return radiusProps;
   }

   public static String getRadiusUserName(String radiusUserName, JSONObject serverProps, String domainName, String loginName, JSONObject responseObject) throws Exception {
      try {
         String radiusUserPattern = serverProps.optString("RADIUS_USER_NAME", null);
         if (radiusUserPattern.toLowerCase().contains("domainDNSName%".toLowerCase())) {
            String domainDNSName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_DNS_NAME");
            radiusUserName = radiusUserPattern.contains("%domainDNSName%")
               ? radiusUserPattern.replace("%domainDNSName%", domainDNSName.toLowerCase())
               : radiusUserPattern.replace("%capsDomainDNSName%", domainDNSName.toUpperCase());
         } else if (radiusUserPattern.toLowerCase().contains("domainFlatName%".toLowerCase())) {
            String domainFlatName = DomainHandler.getDomainData("DOMAIN_NAME", domainName, "DOMAIN_FLAT_NAME");
            radiusUserName = radiusUserPattern.contains("%domainFlatName%")
               ? radiusUserPattern.replace("%domainFlatName%", domainFlatName.toLowerCase())
               : radiusUserPattern.replace("%capsDomainFlatName%", domainFlatName.toUpperCase());
         } else {
            radiusUserName = radiusUserPattern;
         }

         if (radiusUserName.toLowerCase().contains("userName%".toLowerCase())) {
            radiusUserName = radiusUserName.replace("%userName%", loginName.toLowerCase());
            radiusUserName = radiusUserName.replace("%capsUserName%", loginName.toUpperCase());
         }

         if (radiusUserName.toLowerCase().contains("userPrincipalName%".toLowerCase())) {
            Properties properties = DomainHandler.getUnAuthenticatedDomainDetails(domainName, "DOMAIN_NAME");
            ArrayList<String> attrList = new ArrayList<>();
            attrList.add("userPrincipalName");
            String userPrincipalName = "";
            Properties userDetails = UserUtil.getObjValList(loginName, properties, attrList);
            if (userDetails.get("userPrincipalName") != null) {
               userPrincipalName = (String)((ArrayList)userDetails.get("userPrincipalName")).get(0);
            }

            if ("".equals(userPrincipalName)) {
               throw new Exception("adssp.login.tfa.duoweb_username_error");
            }

            radiusUserName = radiusUserName.replace("%userPrincipalName%", userPrincipalName);
         }

         radiusUserName = radiusUserName.replace("%\\%", "\\");
         radiusUserName = radiusUserName.replace("%@%", "@");
         radiusUserName = radiusUserName.replace("%%", "");
         if ("".equals(radiusUserName) || "\\".equals(radiusUserName) || "@".equals(radiusUserName)) {
            throw new Exception("adssp.login.tfa.duoweb_username_error");
         }
      } catch (Exception var10) {
         if (!var10.getMessage().equalsIgnoreCase("adssp.login.tfa.duoweb_username_error")) {
            throw var10;
         }

         radiusUserName = "";
         responseObject.put("AUTH_ERROR_MESSAGE", "adssp.login.tfa.duoweb_username_error");
      }

      return radiusUserName;
   }

   public static JSONObject getConfiguration(Long authId, Long policyId) {
      JSONObject radiusProps = getServerProps(policyId, authId);
      if (radiusProps.has("RADIUS_USER_NAME")) {
         String radiusUserName = radiusProps.optString("RADIUS_USER_NAME");
         Pattern pattern = Pattern.compile("%(.*?)%");
         Matcher match = pattern.matcher(radiusUserName);
         String preFix = match.find() ? match.group(0) : "%domainFlatName%";
         String inFix = match.find() ? match.group(0) : "%\\%";
         String suFix = match.find() ? match.group(0) : "%userName%";
         radiusProps.put("RADIUS_PREFIX", preFix);
         radiusProps.put("RADIUS_INFIX", inFix);
         radiusProps.put("RADIUS_SUFIX", suFix);
         List radiusPrefixes = CommonUtil.jsonArrayToArrayList(
            new JSONArray(
               "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]"
            )
         );
         List radiusInfixes = CommonUtil.jsonArrayToArrayList(new JSONArray("[\"%\\\\%\",\"%@%\",\"%%\"]"));
         if (radiusPrefixes.contains(preFix)) {
            radiusProps.put(
               "RADIUS_PREFIX_DISPLAY_VALUE",
               new JSONArray(
                     "[\"domain_dns_name\",\"domain_flat_name\",\"user_name\",\"DOMAIN_DNS_NAME\",\"DOMAIN_FLAT_NAME\",\"USER_NAME\",\"EMPTY\",\"userPrincipalName\"]"
                  )
                  .optString(radiusPrefixes.indexOf(preFix))
            );
            if (radiusProps.optString("RADIUS_PREFIX_DISPLAY_VALUE").equalsIgnoreCase("EMPTY")) {
               radiusProps.put("RADIUS_PREFIX_DISPLAY_VALUE", "");
            }
         }

         if (radiusPrefixes.contains(suFix)) {
            radiusProps.put(
               "RADIUS_SUFFIX_DISPLAY_VALUE",
               new JSONArray(
                     "[\"domain_dns_name\",\"domain_flat_name\",\"user_name\",\"DOMAIN_DNS_NAME\",\"DOMAIN_FLAT_NAME\",\"USER_NAME\",\"EMPTY\",\"userPrincipalName\"]"
                  )
                  .optString(radiusPrefixes.indexOf(suFix))
            );
            if (radiusProps.optString("RADIUS_SUFFIX_DISPLAY_VALUE").equalsIgnoreCase("EMPTY")) {
               radiusProps.put("RADIUS_SUFFIX_DISPLAY_VALUE", "");
            }
         }

         if (radiusInfixes.contains(inFix)) {
            radiusProps.put("RADIUS_INFIX_DISPLAY_VALUE", new JSONArray("[\"\\\\\",\"@\",\"EMPTY\"]").optString(radiusInfixes.indexOf(inFix)));
            if (radiusProps.optString("RADIUS_INFIX_DISPLAY_VALUE").equalsIgnoreCase("EMPTY")) {
               radiusProps.put("RADIUS_INFIX_DISPLAY_VALUE", "");
            }
         }
      } else if (!radiusProps.has("SERVER_NAME")) {
         radiusProps.put("SERVER_PROTOCOL", new JSONArray("[\"PAP\",\"CHAP\",\"MSCHAP\",\"MSCHAP2\"]").get(0));
         radiusProps.put("TIME_OUT", new JSONArray("[\"5\",\"10\",\"15\",\"20\",\"30\",\"60\",\"90\",\"120\"]").get(0));
         radiusProps.put(
            "RADIUS_PREFIX",
            new JSONArray(
                  "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]"
               )
               .get(1)
         );
         radiusProps.put("RADIUS_INFIX", new JSONArray("[\"%\\\\%\",\"%@%\",\"%%\"]").get(0));
         radiusProps.put(
            "RADIUS_SUFIX",
            new JSONArray(
                  "[\"%domainDNSName%\",\"%domainFlatName%\",\"%userName%\",\"%capsDomainDNSName%\",\"%capsDomainFlatName%\",\"%capsUserName%\",\"%%\",\"%userPrincipalName%\"]"
               )
               .get(2)
         );
      }

      radiusProps.put("SERVER_SECRET", "");
      return radiusProps;
   }
}
