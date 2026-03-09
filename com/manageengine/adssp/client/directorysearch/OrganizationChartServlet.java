package com.manageengine.adssp.client.directorysearch;

import com.manageengine.ads.fw.util.CommonUtil;
import com.manageengine.adssp.server.authorization.ADSSPRoleHandler;
import com.manageengine.adssp.server.configuration.technician.TechnicianUtil;
import com.manageengine.adssp.server.directorysearch.DirectorySearchHandler;
import com.manageengine.adssp.server.directorysearch.OrganizationChartHandler;
import com.manageengine.adssp.server.domain.DomainHandler;
import com.manageengine.adssp.server.exception.NativeException;
import com.manageengine.adssp.server.i18n.ADSSPResourceBundle;
import com.manageengine.adssp.server.i18n.ResourceBundleMgr;
import com.manageengine.adssp.server.license.LicenseManager;
import com.manageengine.adssp.server.license.LicenseUtil;
import com.manageengine.adssp.server.util.OUUtil;
import com.manageengine.adssp.server.util.StringUtil;
import com.manageengine.adssp.server.util.UserUtil;
import com.manageengine.adssp.server.util.file.FileUtil;
import java.io.File;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.Properties;
import java.util.logging.Logger;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.json.JSONArray;
import org.json.JSONObject;

public class OrganizationChartServlet {
   private static Logger logger = Logger.getLogger(OrganizationChartServlet.class.getName());
   private static volatile OrganizationChartServlet instance = null;

   public static OrganizationChartServlet getInstance() {
      if (instance == null) {
         synchronized (OrganizationChartServlet.class) {
            if (instance == null) {
               instance = new OrganizationChartServlet();
            }
         }
      }

      return instance;
   }

   public void getAllManagers(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject resultProps = new JSONObject();

      try {
         String userType = "UnAuth";
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         Long policyId = (Long)session.getAttribute("POLICY_ID");
         DirectorySearchHandler dirSearchInstance = DirectorySearchHandler.getInstance();
         Boolean isOrgChartEnabled = dirSearchInstance.isOrgChartEnabled(policyId, loginId) && (loginId == null || LicenseUtil.isUserLicensedForSSPR(loginId));
         resultProps.put("IS_ORG_CHART_ENABLED", isOrgChartEnabled);
         if (isOrgChartEnabled) {
            JSONObject searchProfile = dirSearchInstance.getSearchProfileDetails(1L);
            Long hideDisabledUsers = Long.parseLong((String)searchProfile.get("HIDE_DISABLED_USERS"));
            Long hideUnmanagedUsers = Long.parseLong((String)searchProfile.get("HIDE_UNMANAGED_USERS"));
            resultProps.put("HIDE_UNMANAGED_USERS", !hideUnmanagedUsers.equals(0L));
            if (loginId != null) {
               ArrayList adsspRoles = TechnicianUtil.getRolesForId(loginId);
               if (adsspRoles.contains("SelfService Portal")) {
                  userType = "DomainUser";
               } else {
                  userType = "AdminUser";
               }
            }

            resultProps.put("USER_TYPE", userType);
            String domainName = request.getParameter("DOMAIN_NAME");
            String userDN = request.getParameter("userDN");
            domainName = domainName != null && !"".equals(domainName) ? domainName : null;
            userDN = userDN != null && !"".equals(userDN) ? StringUtil.decodeURIComponent(request.getParameter("userDN")) : null;
            if ("UnAuth".equals(userType)) {
               String isUnAuthDSEnabled = DirectorySearchHandler.getInstance().getReqValues("SHOW_ON_LOGIN_PAGE", 1L);
               String isUnAuth = request.getParameter("IS_UNAUTH");
               if ("false".equals(isUnAuth)) {
                  String fwdToUrl = "0".equals(isUnAuthDSEnabled)
                     ? "/showLogin.cc"
                     : "/unAuth/OrganizationChart?DOMAIN_NAME=" + domainName + "&userDN=" + URLEncoder.encode(userDN, "UTF-8");
                  resultProps.put("FORWARD_TO_URL", fwdToUrl);
                  resultProps.put("FORWARD_TO_UNAUTH", true);
                  CommonUtil.setResponseJSON(response, resultProps.toString());
                  return;
               }
            }

            resultProps.put("FORWARD_TO_UNAUTH", false);
            boolean isModLicensed = LicenseManager.getInstance().isModuleLicensed("DirectoryUpdate");
            resultProps.put("LICENSE", isModLicensed);
            String photoAttrib = DirectorySearchHandler.getInstance().getPhotoAttrib(1L);
            Boolean removeOldPhotopath = false;
            if (photoAttrib != null) {
               ArrayList<String> attributeList = new ArrayList<>(Arrays.asList(OrganizationChartHandler.attrList));
               String removePhotoAttrib = "jpegPhoto".equalsIgnoreCase(photoAttrib) ? "thumbnailPhoto" : "jpegPhoto";
               if (!attributeList.contains(photoAttrib)) {
                  attributeList.add(photoAttrib);
               }

               if (attributeList.contains(removePhotoAttrib)) {
                  attributeList.remove(removePhotoAttrib);
                  removeOldPhotopath = true;
               }

               OrganizationChartHandler.photoAttrib = photoAttrib;
               OrganizationChartHandler.attrList = attributeList.toArray(new String[attributeList.size()]);
            }

            File path = new File(OrganizationChartHandler.photoPath);
            if (removeOldPhotopath) {
               FileUtil.deleteDirectory(OrganizationChartHandler.photoPath);
            }

            if (!path.exists()) {
               path.mkdirs();
            }

            String userDomain = DomainHandler.getDomainName(loginId);
            if (userDomain != null && !userDomain.contains("ADSelfService Plus Authentication") && domainName == null) {
               domainName = DomainHandler.getDomainName(loginId);
               userDN = UserUtil.getReqUserAttribute(loginId, "DN_STRING");
            }

            Long isPhotoDisabled = searchProfile.getLong("DISABLE_PHOTO");
            resultProps.put("DISABLE_PHOTO", isPhotoDisabled);
            JSONObject json = searchProfile.opt("DOMAIN_VS_OUS") != null ? searchProfile.getJSONObject("DOMAIN_VS_OUS") : new JSONObject();
            String defDomain = DomainHandler.getDefaultDomain();
            Iterator jsonKeys = json.keys();
            List<String> domainNames = new ArrayList<>();

            while (jsonKeys.hasNext()) {
               String key = (String)jsonKeys.next();
               domainNames.add(key);
            }

            if (domainNames.size() == 0) {
               resultProps.put("IS_ORG_CHART_ENABLED", false);
               CommonUtil.setResponseJSON(response, resultProps.toString());
               return;
            }

            if (domainName == null || domainName != null && !domainNames.contains(domainName)) {
               domainName = domainNames.contains(defDomain) ? defDomain : domainNames.get(0);
            }

            resultProps.put("DOMAIN_NAME", domainName);
            resultProps.put("DOMAIN_NAMES", domainNames);
            JSONObject managerVsCount = new JSONObject();
            ArrayList domainVsOus = (ArrayList)json.opt(domainName);
            domainVsOus = OUUtil.getParentOUs(domainVsOus);
            JSONObject urlProps = new JSONObject();
            urlProps.put("PROTOCOL", request.getScheme());
            urlProps.put("HOST", request.getServerName());
            urlProps.put("PORT", request.getServerPort());
            urlProps.put("CONTEXT", request.getContextPath());
            JSONObject managersJson = OrganizationChartHandler.getAllLevelManagers(
               domainName, domainVsOus, hideDisabledUsers, managerVsCount, urlProps, userDN, isPhotoDisabled
            );
            JSONArray allLevelManagers = managersJson.getJSONArray("ALL_LVL_MANAGERS");
            JSONArray highLevelManagers = allLevelManagers.length() > 0 ? allLevelManagers.getJSONArray(allLevelManagers.length() - 1) : new JSONArray();
            resultProps.put("MANAGERS", highLevelManagers);
            session.setAttribute("MANAGER_VS_COUNT", managerVsCount);
            JSONArray unManUsers = new JSONArray();
            if (hideUnmanagedUsers.equals(0L)) {
               unManUsers = OrganizationChartHandler.getUnManagedUsers(
                  domainName, OrganizationChartHandler.attrList, domainVsOus, hideDisabledUsers, urlProps, isPhotoDisabled
               );
            }

            resultProps.put("UNMANAGED_USERS", unManUsers);
            resultProps.put("SHOW_UNMANAGED_USERS", hideUnmanagedUsers.equals(0L));
            if (userDN == null
               || managersJson.getBoolean("IS_LOOPED_MANAGER")
               || (userDomain == null || !userDomain.equals(domainName)) && !"UnAuth".equals(userType) && !"AdminUser".equals(userType)) {
               resultProps.put("MANAGERS_VS_USERS", new JSONArray());
            } else {
               resultProps.put("IS_HIGH_LEVEL_MANAGER", false);
               OrganizationChartHandler.setNestedDirectReports(
                  userDN, domainName, resultProps, domainVsOus, hideDisabledUsers, urlProps, managerVsCount, isPhotoDisabled
               );
               resultProps.put("userDN", userDN);
            }
         }
      } catch (Exception var32) {
         resultProps.put("eSTATUS", "adssp.directory.organization_chart.problem_loading_orgchart");
         var32.printStackTrace();
      }

      CommonUtil.setResponseJSON(response, resultProps.toString());
   }

   public void getDirectReports(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();

      try {
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         DirectorySearchHandler dirSearchInstance = DirectorySearchHandler.getInstance();
         Long searchProfileId = dirSearchInstance.getPolicySearchProfileId((Long)session.getAttribute("POLICY_ID"));
         if (searchProfileId == null && ADSSPRoleHandler.isADSSPUser(loginId)) {
            searchProfileId = 1L;
         } else if (loginId == null && dirSearchInstance.isAnanomousESearchEnabled(1L)) {
            searchProfileId = 1L;
         }

         Boolean isDirectorySearchEnabled = searchProfileId == null
            ? false
            : dirSearchInstance.isSearchProfileEnabled(searchProfileId) && (loginId == null || LicenseUtil.isUserLicensedForSSPR(loginId));
         if (!isDirectorySearchEnabled) {
            responseObject.put("ERROR", "INVALID_ACCESS");
            throw new Exception("INVALID_ACCESS");
         }

         JSONObject searchProfile = DirectorySearchHandler.getInstance().getSearchProfileDetails(searchProfileId);
         String domainName = request.getParameter("DOMAIN_NAME");
         String mDN = request.getParameter("MANAGER_DN");
         JSONObject hash = searchProfile.getJSONObject("DOMAIN_VS_OUS");
         ArrayList domainVsOus = (ArrayList)hash.opt(domainName);
         domainVsOus = OUUtil.getParentOUs(domainVsOus);
         Long hideDisabledUsers = Long.parseLong((String)searchProfile.get("HIDE_DISABLED_USERS"));
         Long isPhotoDisabled = searchProfile.getLong("DISABLE_PHOTO");
         JSONArray result = new JSONArray();
         JSONObject urlProps = new JSONObject();
         urlProps.put("PROTOCOL", request.getScheme());
         urlProps.put("HOST", request.getServerName());
         urlProps.put("PORT", request.getServerPort());
         urlProps.put("CONTEXT", request.getContextPath());
         ArrayList forestDomainDetails = DomainHandler.getForestDomainNames(domainName);
         ArrayList res = new ArrayList();

         for (int i = 0; i < forestDomainDetails.size(); i++) {
            Properties p = (Properties)forestDomainDetails.get(i);
            String domain = (String)p.get("DOMAIN_NAME");
            ArrayList tempDomainVsOus;
            if (domain.equalsIgnoreCase(domainName)) {
               tempDomainVsOus = domainVsOus;
            } else {
               tempDomainVsOus = new ArrayList();
               tempDomainVsOus.add(p.get("DEFAULT_NAMING_CONTEXT"));
            }

            res.addAll(UserUtil.getDirectReports(domain, OrganizationChartHandler.attrList, mDN, tempDomainVsOus, hideDisabledUsers));
         }

         for (int j = 0; j < res.size(); j++) {
            Properties p = (Properties)res.get(j);
            JSONObject jsonObj = OrganizationChartHandler.getJSONObjectFromPropertiesOfArrayList(p);
            String cNameCheck = jsonObj.optJSONArray("manager").get(0).toString();
            String cName = cNameCheck.contains("CN=") ? StringUtil.getCNFromDN(cNameCheck) : "";
            if (!cName.equals("")) {
               List cnList = new ArrayList();
               cnList.add(cName);
               jsonObj.put("manager", cnList);
            }

            result.put(jsonObj);
         }

         responseObject.put("DATA", result);
         responseObject.put("DN", mDN);
         OrganizationChartHandler.setOtherProps(responseObject, (JSONObject)session.getAttribute("MANAGER_VS_COUNT"), urlProps, isPhotoDisabled);
      } catch (Exception var26) {
         if (var26 instanceof NativeException) {
            responseObject.put("eSTATUS", ((NativeException)var26).getExceptionMsg());
         } else {
            var26.printStackTrace();
         }
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }

   public void getUserProperties(HttpServletRequest request, HttpServletResponse response) throws Exception {
      JSONObject responseObject = new JSONObject();

      try {
         ADSSPResourceBundle rb = ResourceBundleMgr.getInstance().getBundle(request);
         HttpSession session = request.getSession();
         Long loginId = (Long)session.getAttribute("ADMP_SESSION_LOGIN_ID");
         DirectorySearchHandler dirSearchInstance = DirectorySearchHandler.getInstance();
         Long searchProfileId = dirSearchInstance.getPolicySearchProfileId((Long)session.getAttribute("POLICY_ID"));
         if (searchProfileId == null && ADSSPRoleHandler.isADSSPUser(loginId)) {
            searchProfileId = 1L;
         } else if (loginId == null && dirSearchInstance.isAnanomousESearchEnabled(1L)) {
            searchProfileId = 1L;
         }

         Boolean isDirectorySearchEnabled = searchProfileId == null
            ? false
            : dirSearchInstance.isSearchProfileEnabled(searchProfileId) && (loginId == null || LicenseUtil.isUserLicensedForSSPR(loginId));
         if (!isDirectorySearchEnabled) {
            responseObject.put("ERROR", "INVALID_ACCESS");
            throw new Exception("INVALID_ACCESS");
         }

         String dn = request.getParameter("DISTINGUISHED_NAME");
         StringBuilder domainNameBuilder = new StringBuilder();
         String[] distingNamesArr = StringUtil.ldapEscape(dn).split(",");
         int k = 0;

         for (String distingNames : distingNamesArr) {
            if (distingNames.contains("DC=")) {
               if (k != 0) {
                  domainNameBuilder.append(",");
               }

               domainNameBuilder.append(distingNames);
               k++;
            }
         }

         String domainName = DomainHandler.getDomainName(domainNameBuilder.toString());
         JSONObject searchProfile = dirSearchInstance.getSearchProfileDetails(searchProfileId);
         JSONObject domainVsOus = searchProfile.getJSONObject("DOMAIN_VS_OUS");
         if (domainVsOus.opt(domainName) == null) {
            responseObject.put("ERROR", "INVALID_ACCESS");
            throw new Exception("INVALID_ACCESS");
         }

         ArrayList displayColumns = OrganizationChartHandler.getDisplayColumns(1L, new String[]{"user"});
         JSONObject props = OrganizationChartHandler.getUserAttributeValues(domainName, dn, displayColumns, request);
         JSONArray userProps = new JSONArray();
         String email = "-";
         String mobile = "-";

         for (int i = 0; i < displayColumns.size(); i++) {
            JSONObject p = (JSONObject)displayColumns.get(i);
            String ldapName = (String)p.get("ATTRIB_LDAP_NAME");
            String disName = (String)p.get("ATTRIB_DISP_NAME");
            String colName = (String)p.get("ATTRIB_COLUMN_NAME");
            if (!ldapName.equals("mail") && !ldapName.equals("mobile")) {
               JSONObject userProp = new JSONObject();
               userProp.put("ATTRIB_DISP_NAME", rb.getString(disName));
               userProp.put("ATTRIB_LDAP_VALUE", rb.getString(props.optString(colName, null)));
               userProp.put("ATTRIB_LDAP_NAME", ldapName);
               userProps.put(userProp);
            } else if (ldapName.equals("mail")) {
               email = props.optString(colName, null);
            } else {
               mobile = props.optString(colName, null);
            }
         }

         String guid = props.optString("objectGUID", null);
         File path = new File(OrganizationChartHandler.photoPath + guid + OrganizationChartHandler.photoFormat);
         if (path.exists()) {
            responseObject.put("objectGUID", guid);
         }

         responseObject.put("EMAIL", email);
         responseObject.put("MOBILE", mobile);
         responseObject.put("USER_PROPS", userProps);
         String manager = props.optString("MANAGER").contains("CN=") ? StringUtil.getCNFromDN(props.optString("MANAGER")) : "";
         if (!manager.equals("")) {
            ((JSONObject)((JSONArray)responseObject.get("USER_PROPS")).get(4)).put("ATTRIB_LDAP_VALUE", manager);
         }
      } catch (Exception var28) {
         if (var28 instanceof NativeException) {
            responseObject.put("eSTATUS", ((NativeException)var28).getExceptionMsg());
         } else {
            var28.printStackTrace();
         }
      }

      CommonUtil.setResponseJSON(response, responseObject.toString());
   }
}
