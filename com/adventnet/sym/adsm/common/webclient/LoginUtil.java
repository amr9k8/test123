package com.adventnet.sym.adsm.common.webclient;

import com.adventnet.authentication.Credential;
import com.adventnet.authentication.util.AuthUtil;
import com.adventnet.sym.adsm.common.server.admin.SearchProfileHandler;
import com.adventnet.sym.adsm.common.server.configuration.APCModuleHandler;
import com.adventnet.sym.adsm.common.server.configuration.IdentityVerifyHandler;
import com.adventnet.sym.adsm.common.server.i18n.AdventNetResourceBundle;
import com.adventnet.sym.adsm.common.server.i18n.ResourceBundleMgr;
import com.adventnet.sym.adsm.common.server.util.TabCustomization;
import com.adventnet.sym.adsm.common.server.util.UserUtil;
import com.adventnet.sym.adsm.security.server.ADSMPersUtil;
import com.manageengine.ads.fw.api.JSONAPIUtil;
import com.manageengine.ads.fw.iprestriction.IPRestrictionHandler;
import com.manageengine.adssp.server.authentication.ADSSPUserHandler;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.mfa.MFAUtil;
import com.manageengine.adssp.server.configuration.policy.AdvancedPolicyHandler;
import com.manageengine.adssp.server.configuration.policy.PolicyHandler;
import com.manageengine.adssp.server.directorysearch.DirectorySearchHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.helpdesk.TechnicianHandler;
import com.manageengine.adssp.server.license.LicenseComponentUtil;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.mobile.MobileUtil;
import com.manageengine.adssp.server.selfservice.GroupSubscriptionHandler;
import com.manageengine.adssp.server.selfservice.enrollment.EnrollmentHandler;
import com.manageengine.adssp.server.util.ADSSPPersUtil;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Hashtable;
import java.util.Properties;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.servlet.RequestDispatcher;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class LoginUtil {
   private static Logger logger = Logger.getLogger(ADSSPRoleHandler.class.getName());

   public static ArrayList getSelfServiceTabs(HttpServletRequest request, String mode) {
      ArrayList list = new ArrayList();

      try {
         String urlColumn = mode.equals("admin") ? "TECHNICIAN_TAB_URL" : "DU_TAB_URL";
         AdventNetResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Long policyId = null;
         policyId = (Long)session.getAttribute("POLICY_ID");
         JSONObject permit = PolicyHandler.getUserPermissionsfromPId(policyId, loginId);
         Boolean selfUpdate = false;
         Boolean changePwd = false;
         String isDefault = "true";
         Boolean grpSubscribe = false;
         Boolean linkAccounts = false;
         if (permit != null) {
            policyId = permit.getLong("POLICY_ID");
            selfUpdate = permit.getBoolean("SELF_UPDATE");
            changePwd = permit.getBoolean("CHANGE_PASSWORD");
            grpSubscribe = permit.getBoolean("MY_GROUP");
            linkAccounts = permit.getBoolean("MAPPED_APP_ACCOUNTS");
         }

         ArrayList<String> priorityList = new ArrayList<>();
         JSONObject jsonProp = TabCustomization.getTabDetails(policyId, request);
         JSONObject json = new JSONObject();
         boolean isDefaultAvilable = false;
         boolean isTabReorderEnabled = jsonProp.length() > 0;
         if (!isTabReorderEnabled) {
            jsonProp = TabCustomization.getDUTabs();
         }

         Boolean isUserLicensed = LicenseUtil.isUserLicensedForSSPR(loginId);
         boolean isDUPurchased = LicenseManager.getInstance().isModuleLicensed("DirectoryUpdate");
         if (selfUpdate.equals("true") && isDUPurchased && isUserLicensed) {
            isDefaultAvilable = isDefaultAvilable || (Boolean)((JSONObject)jsonProp.get(Long.toString(TabCustomization.MYINFO_TAB_ID))).get("IS_DEFAULT");
            String priority = Long.toString((Long)((JSONObject)jsonProp.get(Long.toString(TabCustomization.MYINFO_TAB_ID))).get("PRIORITY"));
            json.put(priority, TabCustomization.MYINFO_TAB_ID);
            priorityList.add(priority);
         }

         if (changePwd.equals("true") && isDUPurchased & isUserLicensed) {
            isDefaultAvilable = isDefaultAvilable || (Boolean)((JSONObject)jsonProp.get(Long.toString(TabCustomization.CHANGE_PWD_TAB_ID))).get("IS_DEFAULT");
            String priority = Long.toString((Long)((JSONObject)jsonProp.get(Long.toString(TabCustomization.CHANGE_PWD_TAB_ID))).get("PRIORITY"));
            json.put(priority, TabCustomization.CHANGE_PWD_TAB_ID);
            priorityList.add(priority);
         }

         String isReg = EnrollmentHandler.isEnrolled(loginId, request);
         Boolean isQATab = false;
         if (LicenseUtil.isPSSModulePurchased() && EnrollmentHandler.isEnrollmentEnabled(policyId, loginId)) {
            JSONObject jobject = APCModuleHandler.getModuleFlagValues(policyId, "ENROLLMENT");
            Long permitQAR = new Long((String)jobject.get("PERMIT_QA_CONFIG"));
            if (permitQAR == 0L || !isReg.equals("true")) {
               isDefaultAvilable = isDefaultAvilable
                  || (Boolean)((JSONObject)jsonProp.get(Long.toString(TabCustomization.ENROLLMENT_TAB_ID))).get("IS_DEFAULT");
               String priority = Long.toString((Long)((JSONObject)jsonProp.get(Long.toString(TabCustomization.ENROLLMENT_TAB_ID))).get("PRIORITY"));
               json.put(priority, TabCustomization.ENROLLMENT_TAB_ID);
               priorityList.add(priority);
               isQATab = true;
            }
         }

         if (grpSubscribe && LicenseManager.getInstance().isModuleLicensed("DirectoryUpdate") && isUserLicensed) {
            isDefaultAvilable = isDefaultAvilable || (Boolean)((JSONObject)jsonProp.get(Long.toString(TabCustomization.MY_GROUP_TAB_ID))).get("IS_DEFAULT");
            String priority = Long.toString((Long)((JSONObject)jsonProp.get(Long.toString(TabCustomization.MY_GROUP_TAB_ID))).get("PRIORITY"));
            json.put(priority, TabCustomization.MY_GROUP_TAB_ID);
            priorityList.add(priority);
         }

         if (linkAccounts
            && !MobileUtil.isMobileAccess(request)
            && LicenseComponentUtil.getLicensedAppList(loginId, ADSSPUserHandler.getLogonUserDetails(loginId)).length() > 0) {
            isDefaultAvilable = isDefaultAvilable || (Boolean)((JSONObject)jsonProp.get(Long.toString(TabCustomization.LINK_ACCOUNT_TAB_ID))).get("IS_DEFAULT");
            String priority = Long.toString((Long)((JSONObject)jsonProp.get(Long.toString(TabCustomization.LINK_ACCOUNT_TAB_ID))).get("PRIORITY"));
            json.put(priority, TabCustomization.LINK_ACCOUNT_TAB_ID);
            priorityList.add(priority);
         }

         Collections.sort(priorityList);

         for (String key : priorityList) {
            String value = String.valueOf(json.getLong(key));
            JSONObject tabDetails = (JSONObject)jsonProp.get(value);
            Properties prop = new Properties();
            prop.put("id", tabDetails.optString("TAB_ID", null));
            prop.put("url", tabDetails.optString(urlColumn, null));
            prop.put("displayName", rb.getString(tabDetails.optString("TAB_DISPLAY_NAME", null)));
            prop.put("isDefault", isDefaultAvilable ? tabDetails.optString("IS_DEFAULT", null) : isDefault);
            prop.put("name", tabDetails.optString("TAB_NAME", null));
            list.add(prop);
            isDefault = "false";
         }

         Long hidePersonalize = new Long(AdvancedPolicyHandler.getRequiredPCValue(policyId, "HIDE_PERSONALIZE", "SSPPolicyGeneral"));
         String selectedService = request.getParameter("selectedService");
         if (hidePersonalize == 0L && selectedService != null) {
            Properties tabDetail = TabCustomization.getTabDetails(TabCustomization.PERSONALIZE_TAB_ID);
            Properties prop = new Properties();
            prop.put("id", String.valueOf((Long)tabDetail.get("id")));
            prop.put("url", tabDetail.get("technicianTabUrl"));
            prop.put("displayName", rb.getString((String)tabDetail.get("displayName")));
            prop.put("name", tabDetail.get("name"));
            prop.put("isDefault", list.size() != -1 ? "false" : "true");
            list.add(prop);
         }

         if (list.size() < 1) {
            Properties tabDetail = TabCustomization.getTabDetails(TabCustomization.UNAVAILABLE_TAB_ID);
            Properties prop = new Properties();
            prop.put("id", String.valueOf((Long)tabDetail.get("id")));
            prop.put("url", tabDetail.get("technicianTabUrl"));
            prop.put("displayName", rb.getString((String)tabDetail.get("displayName")));
            prop.put("name", tabDetail.get("name"));
            prop.put("isDefault", "true");
            list.add(prop);
         }

         request.setAttribute("policyId", policyId);
      } catch (Exception var29) {
         var29.printStackTrace();
      }

      return list;
   }

   public static Properties getDomainUserMethod(HttpServletRequest request, String mode) {
      Properties p = new Properties();

      try {
         ArrayList availableTabs = getSelfServiceTabs(request, mode);
         String selectedTab = request.getParameter("selectedTab");
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Long policyId = (Long)session.getAttribute("POLICY_ID");

         for (int i = 0; i < availableTabs.size(); i++) {
            Properties prop = (Properties)availableTabs.get(i);
            String isDefault = (String)prop.get("isDefault");
            String tabName = (String)prop.get("name");
            if (selectedTab != null && !"".equals(selectedTab) && selectedTab.equalsIgnoreCase(tabName)) {
               p = prop;
            }

            if (isDefault != null && isDefault.equals("true")) {
               p = prop;
            }
         }

         if (TabCustomization.ENROLLMENT_TAB_ID.equals(Long.valueOf((String)p.get("id")))) {
            p.put("url", p.get("url") + "&action=authorization");
         }

         request.setAttribute("policyId", policyId);
      } catch (Exception var12) {
         var12.printStackTrace();
      }

      return p;
   }

   public static String getAuthorizedUrl(HttpServletRequest request) {
      String url = null;
      HttpSession session = request.getSession();

      try {
         if (LicenseUtil.isFreeToolModule()) {
            url = request.getContextPath() + "/webclient/index.html";
         } else {
            Boolean isSSOLogin = false;
            String samlReqID = request.getParameter("SSO_REQ_ID") != null ? request.getParameter("SSO_REQ_ID") : null;
            String SSOModule = request.getParameter("SSO_MODULE") != null ? request.getParameter("SSO_MODULE") : null;
            if (SSOModule != null && samlReqID != null) {
               if (SSOModule.equals("SAML")) {
                  isSSOLogin = true;
                  url = request.getContextPath() + "/IDMSSOSAMLAuthenticator" + "?SSO_REQ_ID=" + samlReqID + "&SSO_MODULE=" + SSOModule;
               } else if (SSOModule.equals("OAUTH")) {
                  isSSOLogin = true;
                  url = request.getContextPath() + "/IDMOAuthSSOAuthenticator" + "?SSO_REQ_ID=" + samlReqID + "&SSO_MODULE=" + SSOModule;
               }
            } else if (request.getCookies() != null) {
               for (Cookie cookie : request.getCookies()) {
                  if (cookie.getName().equalsIgnoreCase("SAML_REQ_ID")) {
                     isSSOLogin = true;
                     url = request.getContextPath() + "/IDMSSOSAMLAuthenticator";
                     break;
                  }

                  if (cookie.getName().equalsIgnoreCase("OAUTH_REQUEST_ID")) {
                     isSSOLogin = true;
                     url = request.getContextPath() + "/IDMOAuthSSOAuthenticator";
                     break;
                  }
               }
            }

            Credential cred = AuthUtil.getUserCredential();
            if (cred == null) {
               return url;
            }

            ArrayList adsspRoles = (ArrayList)session.getAttribute("ROLES");
            boolean isTFASkippedUser = Boolean.valueOf(String.valueOf(request.getSession().getAttribute("IS_TFA_SKIPPED_USER")));
            if (isSSOLogin) {
               if (isTFASkippedUser) {
                  url = request.getContextPath() + "/webclient/index.html";
               }
            } else if (!adsspRoles.contains("SelfService Portal") && !isTFASkippedUser) {
               url = "dashBoard.do?selectedTab=dash";
               Hashtable aaaDetails = (Hashtable)request.getSession().getAttribute("ADMP_AAA_DETAILS");
               if (aaaDetails != null) {
                  JSONArray availableTabs = (JSONArray)aaaDetails.get("AVAILABLE_TABS");
                  url = availableTabs.optJSONObject(0).optString("TAB_URL", null);
               }
            } else {
               url = request.getContextPath() + "/webclient/index.html";
            }
         }
      } catch (Exception var11) {
         var11.printStackTrace();
      }

      return url;
   }

   public static String getMobileUserMethod(HttpServletRequest request) {
      String goToMethod = null;

      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         JSONObject permit = getUserPermissions(loginId, (String)session.getAttribute("USER_DN"), (ArrayList)session.getAttribute("userGroups"), true);
         Long policyId = (Long)permit.get("POLICY_ID");
         ArrayList ids = IdentityVerifyHandler.getMandatoryVerifyList(policyId, request);
         JSONObject tabPriority = TabCustomization.getPriorityList(TabCustomization.mobileMtdArray, policyId, request);
         JSONArray colNames = new JSONArray();
         colNames.put("BACKUP_VERIFICATION_CODE_ENABLED");
         JSONObject colValues = MFAUtil.getRequiredPCValues(policyId, colNames, "SSPSecurity");
         boolean isBackupVCEnabled = "1".equals(colValues.opt("BACKUP_VERIFICATION_CODE_ENABLED"));
         DirectorySearchHandler dirSearchInstance = DirectorySearchHandler.getInstance();
         Long searchProfileId = dirSearchInstance.getPolicySearchProfileId(policyId);
         if (!EnrollmentHandler.isEnrollmentEnabled(policyId, loginId)) {
            if (permit.getBoolean("CHANGE_PASSWORD")) {
               goToMethod = TabCustomization.mobileMtdArray[1];
            } else if (SearchProfileHandler.getInstance().isSearchProfileEnabled(1L) && searchProfileId != null) {
               goToMethod = TabCustomization.mobileMtdArray[2];
            } else {
               goToMethod = TabCustomization.mobileMtdArray[3];
            }
         } else {
            String isReg = EnrollmentHandler.isEnrolled(loginId);
            JSONObject json = APCModuleHandler.getModuleFlagValues(policyId, "ENROLLMENT");
            Long hideEnroll = new Long((String)json.get("PERMIT_QA_CONFIG"));
            Boolean isUserLicensed = LicenseUtil.isUserLicensedForSSPR(loginId);
            if (!ADSSPRoleHandler.isActionIdPresentForUser(request, TechnicianHandler.ENROLLMENT_ACTION)
               || !EnrollmentHandler.getForceEnrollStatus(loginId, request)
                  && tabPriority.getLong(TabCustomization.mobileMtdArray[0]) >= tabPriority.getLong(TabCustomization.mobileMtdArray[1])) {
               if (permit.getBoolean("CHANGE_PASSWORD") && isUserLicensed) {
                  goToMethod = TabCustomization.mobileMtdArray[1];
               } else if (SearchProfileHandler.getInstance().isSearchProfileEnabled(1L) && searchProfileId != null && isUserLicensed) {
                  goToMethod = TabCustomization.mobileMtdArray[2];
               } else if (isBackupVCEnabled && hideEnroll.equals(1L) && isReg.equals("true")) {
                  goToMethod = TabCustomization.mobileMtdArray[4];
               } else if (hideEnroll.equals(1L) && isReg.equals("true")) {
                  goToMethod = TabCustomization.mobileMtdArray[3];
               } else {
                  goToMethod = TabCustomization.mobileMtdArray[0];
               }
            } else {
               goToMethod = TabCustomization.mobileMtdArray[0];
            }
         }

         request.setAttribute("policyId", policyId);
      } catch (Exception var17) {
         var17.printStackTrace();
      }

      return goToMethod;
   }

   public static Properties getMobileUserLogonProperties(String method) {
      Properties p = new Properties();

      try {
         for (int i = 0; i < TabCustomization.mobileMtdArray.length; i++) {
            if (method.equalsIgnoreCase(TabCustomization.mobileMtdArray[i])) {
               p.put("DU_LOGIN_TAB", TabCustomization.mobileTabArray[i]);
               p.put("DU_LOGIN_URL", TabCustomization.mobileUrlArray[i]);
            }
         }
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      return p;
   }

   public static JSONObject getUserPermissions(Long loginId, String userDN, ArrayList userGroups) {
      return getUserPermissions(loginId, userDN, userGroups, false);
   }

   public static JSONObject getUserPermissions(Long loginId, String userDN, ArrayList userGroups, boolean isMobile) {
      JSONObject policyProps = new JSONObject();

      try {
         JSONObject userDetails = ADSSPUserHandler.getLogonUserDetails(loginId);
         String domainName = userDetails.optString("DOMAIN_NAME", null);
         String loginName = userDetails.optString("LOGON_NAME", null);
         JSONObject policyObj = PolicyHandler.checkUserPermission(domainName, userDN, userGroups);
         Long policyId = (Long)policyObj.get("policyId");
         policyProps = PolicyHandler.getPolicyConfigProps(policyId);
         if (!(Boolean)policyObj.get("status")) {
            policyProps.put("RESET_PASSWORD", false);
            policyProps.put("UNLOCK_ACCOUNT", false);
         }

         policyProps.put("MY_GROUP", GroupSubscriptionHandler.isGroupsAvailableForUser(domainName, loginName));
         policyProps.put("MAPPED_APP_ACCOUNTS", !isMobile && LicenseComponentUtil.getLicensedAppList(loginId, userDetails).length() > 0);
      } catch (Exception var10) {
         var10.printStackTrace();
      }

      return policyProps;
   }

   public static void directLogin(HttpServletResponse response, String action, String usr, String pwd, String dom) {
      try {
         String uri = "authorization.do";
         if (!"authorization".equalsIgnoreCase(action) && usr != null && pwd != null && dom != null && !"".equals(usr) && !"".equals(pwd) && !"".equals(dom)) {
            uri = response.encodeURL("j_security_check")
               + "?j_username="
               + usr
               + "&j_password="
               + pwd
               + "&domainName="
               + dom
               + "&action=authorization&AUTHRULE_NAME=ADAuthenticator";
         }

         response.sendRedirect(uri);
      } catch (Exception var6) {
         var6.printStackTrace();
      }
   }

   public static Boolean isUserAllowedToChangePwd(HttpServletRequest request) {
      Boolean isUserAllowed = false;

      try {
         String domainName = (String)request.getAttribute("DOMAIN_NAME");
         String loginName = (String)request.getAttribute("LOGIN_NAME");
         Properties userPro = UserUtil.getUserObjectDetails(
            loginName, domainName, new String[]{"distinguishedName", "objectGUID", "memberOf", "primaryGroupID", "objectSID"}, true
         );
         if (!userPro.isEmpty() && UserUtil.isUserPermitted(request, domainName, userPro)) {
            isUserAllowed = true;
         }
      } catch (Exception var5) {
         var5.printStackTrace();
      }

      return isUserAllowed;
   }

   private static boolean isIPinRange(InetAddress startIP, InetAddress endIP, InetAddress givenIP) {
      byte[] startIPBytes = startIP.getAddress();
      long startIPValue = 0L;

      for (byte ipBytes : startIPBytes) {
         startIPValue <<= 8;
         startIPValue |= ipBytes & 255;
      }

      byte[] endIPBytes = endIP.getAddress();
      long endIPValue = 0L;

      for (byte ipBytes : endIPBytes) {
         endIPValue <<= 8;
         endIPValue |= ipBytes & 255;
      }

      byte[] givenIPBytes = givenIP.getAddress();
      long givenIPValue = 0L;

      for (byte ipBytes : givenIPBytes) {
         givenIPValue <<= 8;
         givenIPValue |= ipBytes & 255;
      }

      return startIPValue <= givenIPValue && givenIPValue <= endIPValue;
   }

   private static boolean isIPMacroMatch(String ipMacro, String ipAddress) {
      String[] ipMacroDivs = ipMacro.split("\\.");
      String[] ipDivs = ipAddress.split("\\.");

      for (int i = 0; i < 4; i++) {
         if (!ipMacroDivs[i].equals("*") && !ipMacroDivs[i].equals(ipDivs[i])) {
            return false;
         }
      }

      return true;
   }

   public static Boolean isUserAllowedToAccessAdminPage(HttpServletRequest request, HttpSession session) {
      Boolean isUserAllowed = true;
      Boolean isIPMatched = false;

      try {
         if ("false".equals(ADSMPersUtil.getSyMParameter("hideAdminDiv"))) {
            return isUserAllowed;
         }

         JSONObject ipRestrictionDetail = IPRestrictionHandler.getSettings();
         String isIPRestrictEnabled = ADSSPPersUtil.getSyMParameter("IP_RESTRICT_CHECKED");
         if (isIPRestrictEnabled != null && isIPRestrictEnabled.equalsIgnoreCase("true") && ipRestrictionDetail.has("IP_ADDRESS")) {
            String addressStr = ipRestrictionDetail.optString("IP_ADDRESS", null);
            if (!"".equals(addressStr)) {
               Boolean isAllowIps = ipRestrictionDetail.getBoolean("IS_ALLOWED_IPS");
               JSONObject adminAddresses = new JSONObject(addressStr);
               JSONArray uniqueAddresses = adminAddresses.getJSONArray("uniqueAddress");
               JSONArray ipRanges = adminAddresses.getJSONArray("ipRange");
               String ip = request.getRemoteAddr();

               InetAddress addr;
               try {
                  if (ip.contains(",")) {
                     Pattern commaSeparatedValuesPattern = Pattern.compile("\\s*,\\s*");
                     String[] remoteIpHeaderValue = commaSeparatedValuesPattern.split(ip);
                     ip = remoteIpHeaderValue[0];
                  }

                  String ipv4Pattern = "((([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\.){3}([01]?\\d\\d?|2[0-4]\\d|25[0-5])):(\\d+)\\s*";
                  Pattern VALID_IPV4_PATTERN = null;
                  VALID_IPV4_PATTERN = Pattern.compile(ipv4Pattern, 2);
                  Matcher mp = VALID_IPV4_PATTERN.matcher(ip);
                  if (mp.matches()) {
                     ip = mp.group(1);
                  }

                  addr = InetAddress.getByName(ip);
               } catch (Exception var20) {
                  ip = request.getRemoteAddr();
                  addr = InetAddress.getByName(ip);
                  var20.printStackTrace();
               }

               if (!addr.isLoopbackAddress() && !InetAddress.getLocalHost().equals(addr)) {
                  boolean isLocalhost = addr.isLoopbackAddress();
                  if (!isLocalhost && addr instanceof Inet6Address) {
                     request.setAttribute("status", "adssp.login.admin_page.server_status.forbidden_dont_have_permission_details");
                     return false;
                  }

                  String host = addr.getHostName();
                  String netBios = host.contains(".") ? host.substring(0, host.indexOf(".")) : host;

                  for (int k = 0; k < uniqueAddresses.length(); k++) {
                     String address = uniqueAddresses.getString(k).trim();
                     if (address.indexOf("*") != -1 && addr instanceof Inet4Address && isIPMacroMatch(address, ip)) {
                        isIPMatched = true;
                     } else if (address.equals(ip) || address.equalsIgnoreCase(host) || address.equalsIgnoreCase(netBios)) {
                        isIPMatched = true;
                     }
                  }

                  for (int kx = 0; kx < ipRanges.length(); kx++) {
                     JSONObject range = ipRanges.getJSONObject(kx);
                     String fromIP = range.optString("fromIP", null);
                     String toIP = range.optString("toIP", null);
                     if (isIPinRange(InetAddress.getByName(fromIP), InetAddress.getByName(toIP), InetAddress.getByName(ip))) {
                        isIPMatched = true;
                     }
                  }

                  if (uniqueAddresses.length() == 0 && ipRanges.length() == 0) {
                     return isUserAllowed;
                  }

                  if ((!isIPMatched || !isAllowIps) && (isIPMatched || isAllowIps)) {
                     request.setAttribute("status", "adssp.login.admin_page.server_status.forbidden_dont_have_permission_details");
                     return !isUserAllowed;
                  }

                  return isUserAllowed;
               }

               return true;
            }
         }
      } catch (Exception var21) {
         var21.printStackTrace();
      }

      return isUserAllowed;
   }

   public static void setUnAuthorizedStatusForJSONApi(HttpServletResponse response) {
      response.setStatus(401);
      JSONObject responseJSONObject = new JSONObject();

      try {
         responseJSONObject.put("STATUS_CODE", "401");
      } catch (Exception var3) {
         var3.printStackTrace();
      }

      JSONAPIUtil.setResponseJSON(response, responseJSONObject);
   }

   public static boolean isJSONApiForwardedRequest(HttpServletRequest request) {
      String forwardedURL = (String)request.getAttribute("javax.servlet.forward.request_uri");
      if (forwardedURL != null) {
         forwardedURL = forwardedURL.replaceFirst(request.getContextPath(), "");
         return forwardedURL.startsWith("/api/json");
      } else {
         return false;
      }
   }

   public static void doRedirectLoginPageForEndUser(HttpServletRequest request, HttpServletResponse response, Boolean useCustomizedHTML) {
      try {
         if (useCustomizedHTML) {
            RequestDispatcher rqtDispatcher = request.getRequestDispatcher("/jsp/DomainLogin.jsp");
            rqtDispatcher.include(request, response);
         } else {
            RequestDispatcher rqtDispatcher = request.getRequestDispatcher("/jsp/login.jsp");
            rqtDispatcher.include(request, response);
         }
      } catch (Exception var4) {
         var4.printStackTrace();
      }
   }

   public static boolean getUserLoginType(HttpServletRequest request, String action, String type) {
      Boolean showDomainUserLogin = Boolean.FALSE;
      HttpSession session = request.getSession();
      String showDomainUserLoginVal = (String)session.getAttribute("showDomainUserLogin");
      if (showDomainUserLoginVal == null || type != null || action != null && action.equals("initialize")) {
         Boolean hideAdmin = Boolean.valueOf(ADSSPPersUtil.getSyMParameter("hideAdminDiv"));
         ArrayList<String> domainList = DomainHandler.getDomainList();
         if (hideAdmin && (type == null || !type.equals("adminLogin")) && !domainList.isEmpty()) {
            showDomainUserLogin = true;
         }

         session.setAttribute("showDomainUserLogin", showDomainUserLogin.toString());
      } else {
         showDomainUserLogin = Boolean.parseBoolean(showDomainUserLoginVal);
      }

      return showDomainUserLogin;
   }

   public static void call_j_security_check(HttpServletRequest request, HttpServletResponse response, String action) throws Exception {
      String uri = "";
      String usr = request.getParameter("username");
      String pwd = request.getParameter("password");
      String dom = request.getParameter("domainname");
      if (!"authorization".equalsIgnoreCase(action) && usr != null && pwd != null && dom != null && !"".equals(usr) && !"".equals(pwd) && !"".equals(dom)) {
         uri = response.encodeURL(
            "j_security_check?j_username=" + usr + "&j_password=" + pwd + "&domainName=" + dom + "&action=authorization&AUTHRULE_NAME=ADAuthenticator"
         );
         request.getSession().setAttribute("directLoginVal", Boolean.TRUE.toString());
      }

      response.sendRedirect(uri);
   }
}
